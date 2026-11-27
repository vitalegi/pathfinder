"""
Costanti e utility condivise tra data-preparation.py e data-ingestion.py.

PIPELINE_VERSION è UNICA e condivisa tra i due script (non due costanti separate):
va incrementata ogni volta che cambia qualcosa che invalida un file già processato/
caricato — es. cambia la dimensione di una thumbnail, cambia la struttura del JSON
verso il backend, cambia la logica di estrazione tag. Incrementarla forza
data-preparation.py a rigenerare (e data-ingestion.py a ricaricare) tutti i file
già processati con una versione precedente.
"""

import csv
import hashlib
import subprocess
from pathlib import Path

PIPELINE_VERSION = 4

PHOTO_EXT = {".heic", ".jpg", ".jpeg", ".png", ".webp", ".tiff", ".dng", ".arw", ".cr2"}
VIDEO_EXT = {".mov", ".mp4", ".avi", ".mkv", ".m4v"}
ALL_EXT = PHOTO_EXT | VIDEO_EXT

# Content-Type per estensione. Serve all'asset ORIGINAL: essendo ora una copia 1:1
# del file sorgente (non più una versione ridimensionata sempre jpg/mp4), il
# contentType va dedotto dall'estensione originale.
CONTENT_TYPE_BY_EXT = {
    ".heic": "image/heic",
    ".jpg": "image/jpeg",
    ".jpeg": "image/jpeg",
    ".png": "image/png",
    ".webp": "image/webp",
    ".tiff": "image/tiff",
    ".dng": "image/x-adobe-dng",
    ".arw": "image/x-sony-arw",
    ".cr2": "image/x-canon-cr2",
    ".mov": "video/quicktime",
    ".mp4": "video/mp4",
    ".avi": "video/x-msvideo",
    ".mkv": "video/x-matroska",
    ".m4v": "video/x-m4v",
}

UPLOADED_CSV_NAME = "uploaded.csv"
UPLOAD_FAILURES_CSV_NAME = "upload-failures.csv"
CSV_HEADER = ["sha256", "filename", "timestamp", "version", "status"]

# Elenco di storagePath diventati orfani sul remoto per via di un bump di PIPELINE_VERSION
# (il nuovo path include la versione, quindi il vecchio non viene più referenziato
# da nessun manifest e va eliminato esplicitamente dal remoto, altrimenti resta lì
# per sempre). Scritto da data-preparation.py al momento del reprocess, consumato
# e ripulito da data-ingestion.py dopo l'eliminazione effettiva sul remoto.
ASSET_CLEANUP_CSV_NAME = "asset-cleanup.csv"
CLEANUP_CSV_HEADER = ["sha256", "storagePath", "fromVersion", "timestamp"]


def run(cmd: list[str]) -> subprocess.CompletedProcess:
    return subprocess.run(cmd, capture_output=True, text=True, check=False)


def sha256_of(path: Path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def read_uploaded_versions(csv_path: Path) -> dict[str, int]:
    """Ritorna {sha256: version} solo per le righe con status OK. File assente = dict vuoto."""
    if not csv_path.exists():
        return {}
    result = {}
    with open(csv_path, "r", newline="", encoding="utf-8") as f:
        reader = csv.DictReader(f, fieldnames=CSV_HEADER)
        for row in reader:
            if row["status"] == "OK":
                try:
                    result[row["sha256"]] = int(row["version"])
                except (ValueError, TypeError):
                    continue
    return result


def remove_uploaded_entry(csv_path: Path, sha256: str) -> None:
    """Rimuove tutte le righe per quell'hash (in teoria ce n'è al più una)."""
    if not csv_path.exists():
        return
    with open(csv_path, "r", newline="", encoding="utf-8") as f:
        rows = list(csv.DictReader(f, fieldnames=CSV_HEADER))
    remaining = [r for r in rows if r["sha256"] != sha256]
    with open(csv_path, "w", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(f, fieldnames=CSV_HEADER)
        for r in remaining:
            writer.writerow(r)


def append_csv_row(csv_path: Path, sha256: str, filename: str, timestamp: str, status: str) -> None:
    is_new = not csv_path.exists()
    with open(csv_path, "a", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(f, fieldnames=CSV_HEADER)
        if is_new:
            pass  # niente header: manteniamo il file in formato puramente posizionale, più semplice da fare il parsing altrove
        writer.writerow({
            "sha256": sha256,
            "filename": filename,
            "timestamp": timestamp,
            "version": PIPELINE_VERSION,
            "status": status,
        })


def append_cleanup_entries(csv_path: Path, sha256: str, storage_paths: list[str],
                            from_version: int, timestamp: str) -> None:
    """Accoda una riga per ogni storagePath diventato orfano dopo un reprocess."""
    if not storage_paths:
        return
    is_new = not csv_path.exists()
    with open(csv_path, "a", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(f, fieldnames=CLEANUP_CSV_HEADER)
        if is_new:
            pass  # stesso formato posizionale degli altri CSV, niente header
        for storage_path in storage_paths:
            writer.writerow({
                "sha256": sha256,
                "storagePath": storage_path,
                "fromVersion": from_version,
                "timestamp": timestamp,
            })


def read_cleanup_entries(csv_path: Path) -> list[dict]:
    """Ritorna tutte le righe del CSV di cleanup, file assente = lista vuota."""
    if not csv_path.exists():
        return []
    with open(csv_path, "r", newline="", encoding="utf-8") as f:
        return list(csv.DictReader(f, fieldnames=CLEANUP_CSV_HEADER))


def remove_cleanup_entries(csv_path: Path, deleted_storage_paths: set[str]) -> None:
    """Rimuove dal CSV le righe i cui storagePath sono stati eliminati con successo dal remoto."""
    if not csv_path.exists() or not deleted_storage_paths:
        return
    with open(csv_path, "r", newline="", encoding="utf-8") as f:
        rows = list(csv.DictReader(f, fieldnames=CLEANUP_CSV_HEADER))
    remaining = [r for r in rows if r["storagePath"] not in deleted_storage_paths]
    with open(csv_path, "w", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(f, fieldnames=CLEANUP_CSV_HEADER)
        for r in remaining:
            writer.writerow(r)