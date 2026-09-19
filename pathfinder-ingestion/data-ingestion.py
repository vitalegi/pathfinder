"""
data-ingestion.py — per ogni manifest generato da data-preparation.py e non ancora
caricato con successo alla versione pipeline corrente: invia il manifest a
POST /internal/ingest, e se accettato carica i 4 asset (mai il file sorgente
originale) su S3.

Al termine, elimina da S3 gli asset orfani lasciati da eventuali reprocess
(vedi ASSET_CLEANUP_CSV_NAME in ingestion_common.py): lo storagePath cambia
ad ogni bump di PIPELINE_VERSION, quindi i vecchi path non sono più
referenziati da nessun manifest e vanno rimossi esplicitamente.

Richiede un file .env nella cartella corrente con:
    INGEST_API_URL=https://backend.example.com/internal/ingest
    INGEST_API_KEY=...
    S3_BUCKET=media-storage
    S3_REGION=eu-north-1
    (credenziali S3 tramite le variabili standard AWS: AWS_ACCESS_KEY_ID /
     AWS_SECRET_ACCESS_KEY, o un profilo boto3 già configurato — NON le mettiamo
     nel .env di questo script per evitare di duplicare la gestione dei segreti)

Uso:
    python data-ingestion.py <output_dir>
    python data-ingestion.py <output_dir> --file <path/al/file/sorgente/originale>

NON ESEGUITO in questo ambiente (nessun accesso a rete qui): verificare con un
singolo file reale prima di lanciarlo su un batch.
"""

import argparse
import json
from datetime import datetime, timezone
from pathlib import Path

import boto3
import requests
from dotenv import load_dotenv
import os

from ingestion_common import PIPELINE_VERSION, UPLOADED_CSV_NAME, UPLOAD_FAILURES_CSV_NAME, \
    ASSET_CLEANUP_CSV_NAME, read_uploaded_versions, append_csv_row, sha256_of, \
    read_cleanup_entries, remove_cleanup_entries

# Campi di servizio aggiunti da data-preparation.py, da NON inviare al backend
INTERNAL_FIELDS_PREFIX = "_"


def strip_internal_fields(manifest: dict) -> dict:
    return {k: v for k, v in manifest.items() if not k.startswith(INTERNAL_FIELDS_PREFIX)}


def call_ingest_api(manifest: dict, api_url: str, api_key: str) -> tuple[bool, str]:
    payload = strip_internal_fields(manifest)
    try:
        response = requests.post(
            api_url,
            json=payload,
            headers={
                "Authorization": f"Bearer {api_key}",
                "Content-Type": "application/json"
            },
            timeout=30,
        )
    except requests.RequestException as e:
        return False, f"errore di rete: {e}"

    if 200 <= response.status_code < 300:
        return True, ""
    return False, f"HTTP {response.status_code}: {response.text[:300]}"


def upload_assets_to_s3(manifest: dict, output_dir: Path, s3_client, bucket: str) -> tuple[bool, str]:
    for asset in manifest["mediaAssets"]:
        local_path = output_dir / asset["storagePath"]
        if not local_path.exists():
            return False, f"asset mancante su disco: {local_path}"
        try:
            s3_client.upload_file(
                str(local_path), bucket, asset["storagePath"],
                ExtraArgs={"ContentType": asset["contentType"]},
            )
        except Exception as e:
            return False, f"upload S3 fallito per {asset['storagePath']}: {e}"
    return True, ""


def process_manifest(manifest_path: Path, output_dir: Path, api_url: str, api_key: str,
                      s3_client, bucket: str, uploaded_csv: Path, failures_csv: Path) -> None:
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    sha256 = manifest["sha256"]
    filename = manifest["fileName"]
    timestamp = datetime.now(timezone.utc).isoformat()

    if not manifest.get("_readyForIngestion", True):
        print(f"[SKIP] {filename} ({sha256}) non pronto per l'ingestion (vedi _failures nel manifest)")
        return

    # Ordine: prima S3, poi ingest. Così il record nel DB viene creato/aggiornato
    # solo quando gli asset sono già effettivamente disponibili — niente finestra
    # in cui la galleria potrebbe mostrare un media con presigned URL rotti.
    # Se l'ingest fallisce DOPO un upload S3 riuscito, gli asset restano su S3 come
    # "orfani" fino al prossimo retry riuscito: upload_file su una key già esistente
    # sovrascrive senza creare duplicati, quindi rilanciare lo script sullo stesso
    # file è comunque sicuro, semplicemente rifà l'upload (già presente, costo
    # di banda inutile ma nessun rischio di inconsistenza).
    upload_ok, upload_error = upload_assets_to_s3(manifest, output_dir, s3_client, bucket)
    if not upload_ok:
        print(f"[KO] {filename} ({sha256}): {upload_error}")
        append_csv_row(failures_csv, sha256, filename, timestamp, "KO")
        return

    ingest_ok, ingest_error = call_ingest_api(manifest, api_url, api_key)
    if not ingest_ok:
        print(f"[KO] {filename} ({sha256}): {ingest_error}")
        append_csv_row(failures_csv, sha256, filename, timestamp, "KO")
        return

    print(f"[OK] {filename} ({sha256})")
    append_csv_row(uploaded_csv, sha256, filename, timestamp, "OK")


def cleanup_orphaned_assets(output_dir: Path, s3_client, bucket: str) -> None:
    """
    Elimina da S3 gli asset delle versioni precedenti, lasciati orfani da un
    bump di PIPELINE_VERSION (il nuovo storagePath è diverso da quello vecchio,
    quindi il vecchio va rimosso esplicitamente).

    Eseguita DOPO il ciclo di ingestion: così, se l'upload/ingest della nuova
    versione fallisce per un file, l'asset vecchio resta disponibile invece di
    lasciare temporaneamente il media senza nessun asset valido.
    """
    cleanup_csv = output_dir / ASSET_CLEANUP_CSV_NAME
    entries = read_cleanup_entries(cleanup_csv)
    if not entries:
        return

    print(f"\nCleanup asset orfani: {len(entries)} da valutare")
    deleted = set()
    for entry in entries:
        storage_path = entry["storagePath"]
        try:
            s3_client.delete_object(Bucket=bucket, Key=storage_path)
            deleted.add(storage_path)
            print(f"  [DELETED] {storage_path} (sha256 {entry['sha256']}, da v{entry['fromVersion']})")
        except Exception as e:
            # Lascio la riga nel CSV: verrà ritentata al prossimo run.
            print(f"  [KO] {storage_path}: {e}")

    remove_cleanup_entries(cleanup_csv, deleted)
    print(f"Cleanup completato: {len(deleted)}/{len(entries)} eliminati.")


def main():
    load_dotenv()

    parser = argparse.ArgumentParser(description="Invia manifest e asset al backend/S3")
    parser.add_argument("output_dir", type=Path)
    parser.add_argument("--file", type=Path, default=None,
                         help="Percorso del file SORGENTE originale: verrà ri-hashato per trovare il manifest corrispondente")
    args = parser.parse_args()

    output_dir: Path = args.output_dir
    api_url = os.environ.get("INGEST_API_URL")
    api_key = os.environ.get("INGEST_API_KEY")
    bucket = os.environ.get("S3_BUCKET")
    region = os.environ.get("S3_REGION")
    endpoint_url = os.environ.get("S3_ENDPOINT_URL") or None  # vuoto/assente = AWS reale

    if not all([api_url, api_key, bucket, region]):
        raise SystemExit("Config mancante: verifica INGEST_API_URL, INGEST_API_KEY, S3_BUCKET, S3_REGION nel .env")

    s3_client = boto3.client(
        "s3",
        region_name=region,
        endpoint_url=endpoint_url,
        # LocalStack richiede path-style addressing (bucket nel path, non come subdomain)
        config=boto3.session.Config(s3={"addressing_style": "path"}) if endpoint_url else None,
    )

    uploaded_csv = output_dir / UPLOADED_CSV_NAME
    failures_csv = output_dir / UPLOAD_FAILURES_CSV_NAME
    uploaded_versions = read_uploaded_versions(uploaded_csv)

    metadata_dir = output_dir / "metadata"

    if args.file:
        file_hash = sha256_of(args.file.resolve())
        manifest_files = [metadata_dir / f"{file_hash}.json"]
        if not manifest_files[0].exists():
            raise SystemExit(f"Nessun manifest trovato per {args.file} (hash {file_hash}) — esegui prima data-preparation.py")
    else:
        manifest_files = sorted(metadata_dir.glob("*.json"))

    total = len(manifest_files)
    for idx, manifest_path in enumerate(manifest_files, 1):
        sha256 = manifest_path.stem
        recorded_version = uploaded_versions.get(sha256)
        if recorded_version is not None and recorded_version >= PIPELINE_VERSION:
            continue  # già caricato con successo alla versione corrente

        print(f"[{idx}/{total}] {manifest_path.name}")
        process_manifest(manifest_path, output_dir, api_url, api_key, s3_client, bucket, uploaded_csv, failures_csv)

    cleanup_orphaned_assets(output_dir, s3_client, bucket)


if __name__ == "__main__":
    main()
