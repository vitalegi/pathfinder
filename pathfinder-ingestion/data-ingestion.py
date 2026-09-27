"""
data-ingestion.py — per ogni manifest generato da data-preparation.py e non ancora
caricato con successo alla versione pipeline corrente: invia il manifest a
POST /internal/ingest, e se accettato carica i 4 asset via SFTP.

L'asset ORIGINAL non ha una copia locale in output_dir (vedi data-preparation.py):
i suoi byte vengono letti direttamente dal file sorgente, in source_dir. Per
questo motivo va passato anche source_dir, lo stesso già usato con
data-preparation.py.

Al termine, elimina dal server remoto gli asset orfani lasciati da eventuali
reprocess (vedi ASSET_CLEANUP_CSV_NAME in ingestion_common.py): lo storagePath
cambia ad ogni bump di PIPELINE_VERSION, quindi i vecchi path non sono più
referenziati da nessun manifest e vanno rimossi esplicitamente.

Richiede un file .env nella cartella corrente con:
    INGEST_API_URL=https://backend.example.com/internal/ingest
    INGEST_API_KEY=...
    SFTP_HOST=raspberrypi.local
    SFTP_PORT=22
    SFTP_USERNAME=pathfinder
    SFTP_KEY_PATH=/percorso/alla/chiave/privata (es. id_ed25519, senza .pub)
    SFTP_KEY_PASSPHRASE=... (opzionale, solo se la chiave è protetta da passphrase)
    SFTP_REMOTE_BASE_DIR=/opt/stacks/pathfinder/media
    (la chiave pubblica corrispondente deve già essere in
     ~/.ssh/authorized_keys dell'utente SFTP_USERNAME sul server remoto)

Uso:
    python data-ingestion.py <source_dir> <output_dir>
    python data-ingestion.py <source_dir> <output_dir> --file <path/al/file/sorgente/originale>
    python data-ingestion.py <source_dir> <output_dir> --limit 200

NON ESEGUITO in questo ambiente (nessun accesso a rete qui): verificare con un
singolo file reale (--file) prima di lanciarlo su un batch.
"""

import argparse
import json
from datetime import datetime, timezone
from pathlib import Path

import paramiko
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


def sftp_makedirs(sftp: paramiko.SFTPClient, remote_dir: str) -> None:
    """Equivalente di 'mkdir -p' lato SFTP: paramiko non lo fa da solo, crea
    prima ricorsivamente i genitori mancanti e poi la cartella richiesta."""
    if remote_dir in ("", "/", "."):
        return
    parent = remote_dir.rsplit("/", 1)[0]
    if parent and parent != remote_dir:
        sftp_makedirs(sftp, parent)
    try:
        sftp.stat(remote_dir)
    except FileNotFoundError:
        sftp.mkdir(remote_dir)


def upload_assets_via_sftp(manifest: dict, source_dir: Path, output_dir: Path,
                            sftp: paramiko.SFTPClient, remote_base_dir: str) -> tuple[bool, str]:
    remote_base_dir = remote_base_dir.rstrip("/")
    for asset in manifest["mediaAssets"]:
        # ORIGINAL non ha una copia in output_dir (vedi data-preparation.py):
        # va letto direttamente dal file sorgente.
        if asset["mediaAssetType"] == "ORIGINAL":
            local_path = source_dir / manifest["sourceFile"]
        else:
            local_path = output_dir / asset["storagePath"]

        if not local_path.exists():
            return False, f"asset mancante su disco: {local_path}"

        remote_path = f"{remote_base_dir}/{asset['storagePath']}"
        try:
            sftp_makedirs(sftp, remote_path.rsplit("/", 1)[0])
            sftp.put(str(local_path), remote_path)
        except Exception as e:
            return False, f"upload SFTP fallito per {asset['storagePath']}: {e}"
    return True, ""


def process_manifest(manifest_path: Path, source_dir: Path, output_dir: Path, api_url: str, api_key: str,
                      sftp: paramiko.SFTPClient, remote_base_dir: str, uploaded_csv: Path, failures_csv: Path) -> None:
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    sha256 = manifest["sha256"]
    filename = manifest["fileName"]
    timestamp = datetime.now(timezone.utc).isoformat()

    if not manifest.get("_readyForIngestion", True):
        print(f"[SKIP] {filename} ({sha256}) non pronto per l'ingestion (vedi _failures nel manifest)")
        return

    # Ordine: prima upload, poi ingest. Così il record nel DB viene creato/aggiornato
    # solo quando gli asset sono già effettivamente disponibili — niente finestra
    # in cui la galleria potrebbe mostrare un media con link rotti.
    # Se l'ingest fallisce DOPO un upload riuscito, gli asset restano sul remoto come
    # "orfani" fino al prossimo retry riuscito: sftp.put su un path già esistente
    # lo sovrascrive senza creare duplicati, quindi rilanciare lo script sullo stesso
    # file è comunque sicuro, semplicemente rifà l'upload (già presente, costo
    # di banda inutile ma nessun rischio di inconsistenza).
    upload_ok, upload_error = upload_assets_via_sftp(manifest, source_dir, output_dir, sftp, remote_base_dir)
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


def cleanup_orphaned_assets(output_dir: Path, sftp: paramiko.SFTPClient, remote_base_dir: str) -> None:
    """
    Elimina dal remoto gli asset delle versioni precedenti, lasciati orfani da un
    bump di PIPELINE_VERSION (il nuovo storagePath è diverso da quello vecchio,
    quindi il vecchio va rimosso esplicitamente).

    Eseguita DOPO il ciclo di ingestion: così, se l'upload/ingest della nuova
    versione fallisce per un file, l'asset vecchio resta disponibile invece di
    lasciare temporaneamente il media senza nessun asset valido.
    """
    remote_base_dir = remote_base_dir.rstrip("/")
    cleanup_csv = output_dir / ASSET_CLEANUP_CSV_NAME
    entries = read_cleanup_entries(cleanup_csv)
    if not entries:
        return

    print(f"\nCleanup asset orfani: {len(entries)} da valutare")
    deleted = set()
    for entry in entries:
        storage_path = entry["storagePath"]
        remote_path = f"{remote_base_dir}/{storage_path}"
        try:
            sftp.remove(remote_path)
            deleted.add(storage_path)
            print(f"  [DELETED] {storage_path} (sha256 {entry['sha256']}, da v{entry['fromVersion']})")
        except FileNotFoundError:
            # Già assente sul remoto (es. rimosso in un run precedente ma non
            # ancora ripulito dal CSV): trattalo comunque come fatto.
            deleted.add(storage_path)
            print(f"  [SKIP] {storage_path} già assente sul remoto")
        except Exception as e:
            # Lascio la riga nel CSV: verrà ritentata al prossimo run.
            print(f"  [KO] {storage_path}: {e}")

    remove_cleanup_entries(cleanup_csv, deleted)
    print(f"Cleanup completato: {len(deleted)}/{len(entries)} eliminati.")


def connect_sftp(host: str, port: int, username: str, key_path: str, key_passphrase: str | None) -> tuple[paramiko.SSHClient, paramiko.SFTPClient]:
    ssh_client = paramiko.SSHClient()
    ssh_client.load_system_host_keys()
    # NOTA sicurezza: AutoAddPolicy accetta e fida ciecamente qualunque host key
    # non ancora nota (nessuna verifica anti-MITM). Va bene per un Raspberry Pi
    # sulla propria rete domestica; se il server è raggiungibile da internet,
    # meglio aggiungere prima la sua host key a ~/.ssh/known_hosts manualmente
    # (ssh-keyscan) e usare RejectPolicy al posto di AutoAddPolicy.
    ssh_client.set_missing_host_key_policy(paramiko.AutoAddPolicy())
    ssh_client.connect(
        hostname=host,
        port=port,
        username=username,
        key_filename=key_path,
        passphrase=key_passphrase,
    )
    return ssh_client, ssh_client.open_sftp()


def main():
    print("xxx")
    load_dotenv()

    parser = argparse.ArgumentParser(description="Invia manifest al backend e asset via SFTP")
    parser.add_argument("source_dir", type=Path,
                         help="Stessa cartella sorgente passata a data-preparation.py: serve per leggere i byte dell'asset ORIGINAL")
    parser.add_argument("output_dir", type=Path)
    parser.add_argument("--file", type=Path, default=None,
                         help="Percorso del file SORGENTE originale: verrà ri-hashato per trovare il manifest corrispondente")
    parser.add_argument("--limit", type=int, default=None,
                         help="Elabora al massimo N manifest per invocazione, utile per procedere a lotti")
    args = parser.parse_args()

    source_dir: Path = args.source_dir.resolve()
    output_dir: Path = args.output_dir
    api_url = os.environ.get("INGEST_API_URL")
    api_key = os.environ.get("INGEST_API_KEY")
    sftp_host = os.environ.get("SFTP_HOST")
    sftp_port = int(os.environ.get("SFTP_PORT", "22"))
    sftp_username = os.environ.get("SFTP_USERNAME")
    sftp_key_path = os.environ.get("SFTP_KEY_PATH")
    sftp_key_passphrase = os.environ.get("SFTP_KEY_PASSPHRASE") or None
    remote_base_dir = os.environ.get("SFTP_REMOTE_BASE_DIR")

    if not all([api_url, api_key, sftp_host, sftp_username, sftp_key_path, remote_base_dir]):
        raise SystemExit(
            "Config mancante: verifica INGEST_API_URL, INGEST_API_KEY, SFTP_HOST, "
            "SFTP_USERNAME, SFTP_KEY_PATH, SFTP_REMOTE_BASE_DIR nel .env"
        )

    ssh_client, sftp = connect_sftp(sftp_host, sftp_port, sftp_username, sftp_key_path, sftp_key_passphrase)

    try:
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
        done = 0
        for idx, manifest_path in enumerate(manifest_files, 1):
            sha256 = manifest_path.stem
            recorded_version = uploaded_versions.get(sha256)
            if recorded_version is not None and recorded_version >= PIPELINE_VERSION:
                continue  # già caricato con successo alla versione corrente

            if args.limit is not None and done >= args.limit:
                print(f"\nLimite di {args.limit} manifest raggiunto per questa esecuzione, "
                      f"mi fermo qui (rilancia lo script per continuare con i restanti).")
                break

            print(f"[{idx}/{total}] {manifest_path.name}")
            process_manifest(manifest_path, source_dir, output_dir, api_url, api_key,
                              sftp, remote_base_dir, uploaded_csv, failures_csv)
            done += 1

        cleanup_orphaned_assets(output_dir, sftp, remote_base_dir)
    finally:
        sftp.close()
        ssh_client.close()


if __name__ == "__main__":
    main()