"""
data-preparation.py — genera thumbnail/preview/original + manifest JSON per ogni
foto/video trovato in source_dir, senza toccare la rete: nessun upload qui, solo
lavoro locale (vedi data-ingestion.py per l'invio).

Uso:
    python data-preparation.py <source_dir> <output_dir>
    python data-preparation.py <source_dir> <output_dir> --file <path/al/file>
    python data-preparation.py <source_dir> <output_dir> --limit 200

NON ESEGUITO in questo ambiente (nessun accesso a rete/exiftool/ffmpeg qui):
trattalo come bozza da testare, non come codice verificato.
"""

import argparse
import json
import re
from datetime import datetime, timezone, timedelta
from pathlib import Path
from typing import Optional

from PIL import Image, ImageOps
from pillow_heif import register_heif_opener

from ingestion_common import PHOTO_EXT, VIDEO_EXT, ALL_EXT, PIPELINE_VERSION, \
    UPLOADED_CSV_NAME, ASSET_CLEANUP_CSV_NAME, CONTENT_TYPE_BY_EXT, read_uploaded_versions, \
    remove_uploaded_entry, append_cleanup_entries, run, sha256_of

register_heif_opener()

# 300 -> THUMB_SMALL, 600 -> THUMB_LARGE, 1200 -> PREVIEW.
# ORIGINAL non ha una size: non viene ridimensionato né ri-codificato, è una copia
# 1:1 del file sorgente (stessa estensione, stessi byte), per non perdere qualità
# né metadati rispetto al file caricato dall'utente.
# keep_as_video: se il sorgente è un video, l'asset generato resta un video (True)
# o diventa un singolo frame estratto come immagine (False, usato per i due THUMB).
# Per ORIGINAL questo flag non è usato: si copia il file così com'è, video o
# immagine che sia.
ASSET_SPECS = [
    ("THUMB_SMALL", 300, "thumb_small", False),
    ("THUMB_LARGE", 600, "thumb_large", False),
    ("PREVIEW", 1200, "preview", True),
    ("ORIGINAL", None, "original", True),
]

# Regex per cartelle che NON devono diventare tag Etichetta/Album — tipicamente
# cartelle usate dal tool di export/backup per organizzare i file per anno/mese,
# senza alcun significato di "album" per l'utente.
# Ogni nome di cartella (solo il singolo nome, non l'intero path) viene confrontato
# con re.fullmatch contro ognuno di questi pattern: basta un match per escluderla.
# Esempi già esclusi con i pattern di default: "2020", "2021", "2021-01",
# "2021-02", "20210000", "20220000".
# Per aggiungere altre cartelle da escludere, aggiungi qui altre entry re.compile(...).
EXCLUDED_ALBUM_FOLDER_PATTERNS: list[re.Pattern] = [
    re.compile(r"\d{4}"),         # anno secco: 2020, 2021, ...
    re.compile(r"\d{4}-\d{2}"),   # anno-mese: 2021-01, 2021-02, ...
    re.compile(r"\d{4}0000"),     # anno + 0000: 20210000, 20220000, ...
]

# Campi EXIF già "consumati" per popolare colonne dirette di Media, o comunque da
# NON trasformare in tag: non diventano tag.
# SourceFile non è un dato EXIF vero: è un campo che exiftool include SEMPRE nel suo
# output JSON (il path assoluto con cui è stato invocato, es. "/app/input/..."),
# indipendentemente dai tag richiesti in get_exif(). Il manifest ha già il proprio
# "sourceFile" corretto (relativo a source_dir, senza il prefisso /app/input) come
# campo di primo livello: qui va solo escluso, non rimappato.
EXIF_FIELDS_MAPPED_TO_MEDIA = {
    "DateTimeOriginal", "OffsetTimeOriginal", "CreateDate", "OffsetTime",
    "GPSLatitude", "GPSLongitude", "GPSAltitude", "SourceFile",
}

# Elenco di regex configurabile per il fallback takenAt dal nome file.
# Ogni entry: (nome_descrittivo, pattern compilato con gruppi y,mo,d,h,mi,s e ms opzionale).
# Esempi coperti: 20220812_123832659_iOS.heic , 20260705_125107000_iOS.MOV
FILENAME_DATE_PATTERNS: list[tuple[str, re.Pattern]] = [
    ("iOS_export", re.compile(
        r"^(?P<y>\d{4})(?P<mo>\d{2})(?P<d>\d{2})_(?P<h>\d{2})(?P<mi>\d{2})(?P<s>\d{2})(?P<ms>\d{3})_iOS"
    )),
    ("generic_datetime", re.compile(
        r"(?P<y>20\d{2})(?P<mo>\d{2})(?P<d>\d{2})[_-]?(?P<h>\d{2})(?P<mi>\d{2})(?P<s>\d{2})"
    )),
    ("generic_date_only", re.compile(
        r"(?P<y>20\d{2})[_-]?(?P<mo>\d{2})[_-]?(?P<d>\d{2})"
    )),
]


def get_exif(path: Path) -> dict:
    cmd = [
        "exiftool", "-j", "-n",
        "-CreateDate", "-OffsetTime", "-DateTimeOriginal", "-OffsetTimeOriginal",
        "-api", "QuickTimeUTC=1",
        "-GPSLatitude", "-GPSLongitude", "-GPSAltitude", "-ImageSize",
        "-Orientation", "-Rotation", "-MIMEType", "-HDR", "-GainMapVersion", "-HdrHeadroom",
        "-Make", "-Model", "-LensModel", "-FocalLength", "-FNumber", "-ISO",
        str(path),
    ]
    result = run(cmd)
    try:
        data = json.loads(result.stdout)
        return data[0] if data else {}
    except (json.JSONDecodeError, IndexError):
        return {}


def get_duration_seconds(path: Path) -> Optional[float]:
    result = run(["ffprobe", "-v", "error", "-show_entries", "format=duration",
                  "-of", "default=noprint_wrappers=1:nokey=1", str(path)])
    try:
        return float(result.stdout.strip())
    except ValueError:
        return None


# Valori EXIF Orientation che implicano una rotazione di 90°/270°: larghezza e
# altezza "visualizzate" sono invertite rispetto a quelle dei pixel salvati.
SWAPPED_ORIENTATIONS = {5, 6, 7, 8}


def probe_dimensions(path: Path, is_video: bool) -> tuple[Optional[int], Optional[int]]:
    """Dimensioni come le vede l'utente, cioè già ruotate secondo l'EXIF
    Orientation (immagini) o il side data di rotazione (video)."""
    if not is_video:
        try:
            with Image.open(path) as img:
                orientation = img.getexif().get(0x0112)
                if orientation in SWAPPED_ORIENTATIONS:
                    return img.height, img.width
                return img.width, img.height
        except Exception:
            return None, None
    result = run(["ffprobe", "-v", "error", "-select_streams", "v:0",
                  "-show_entries", "stream=width,height:stream_side_data=rotation:stream_tags=rotate",
                  "-of", "json", str(path)])
    try:
        data = json.loads(result.stdout)
        stream = data["streams"][0]
        width, height = int(stream["width"]), int(stream["height"])
        rotation = stream.get("tags", {}).get("rotate")
        for side_data in stream.get("side_data_list", []):
            if "rotation" in side_data:
                rotation = side_data["rotation"]
        if rotation is not None and abs(int(float(rotation))) % 180 == 90:
            return height, width
        return width, height
    except (json.JSONDecodeError, KeyError, IndexError, ValueError, TypeError):
        return None, None


def parse_exif_datetime(date_str: Optional[str], offset_str: Optional[str]) -> Optional[str]:
    if not date_str:
        return None
    try:
        dt = datetime.strptime(date_str.strip(), "%Y:%m:%d %H:%M:%S")
    except ValueError:
        return None
    if offset_str:
        try:
            sign = 1 if offset_str.startswith("+") else -1
            hh, mm = offset_str.lstrip("+-").split(":")
            dt = dt.replace(tzinfo=timezone(sign * timedelta(hours=int(hh), minutes=int(mm))))
        except (ValueError, IndexError):
            dt = dt.replace(tzinfo=timezone.utc)
    else:
        dt = dt.replace(tzinfo=timezone.utc)
    return dt.isoformat()


def parse_date_from_filename(filename: str) -> Optional[str]:
    for _, pattern in FILENAME_DATE_PATTERNS:
        m = pattern.search(filename)
        if not m:
            continue
        g = m.groupdict()
        try:
            return datetime(
                year=int(g["y"]), month=int(g["mo"]), day=int(g["d"]),
                hour=int(g.get("h") or 0), minute=int(g.get("mi") or 0), second=int(g.get("s") or 0),
                tzinfo=timezone.utc,
            ).isoformat()
        except ValueError:
            continue
    return None


def resolve_taken_at(exif_raw: dict, filename: str) -> tuple[Optional[str], Optional[str]]:
    taken_at = parse_exif_datetime(exif_raw.get("DateTimeOriginal"), exif_raw.get("OffsetTimeOriginal"))
    if taken_at:
        return taken_at, "exif"
    taken_at = parse_exif_datetime(exif_raw.get("CreateDate"), exif_raw.get("OffsetTime"))
    if taken_at:
        return taken_at, "exif"
    taken_at = parse_date_from_filename(filename)
    if taken_at:
        return taken_at, "filename"
    return None, None


def make_image_asset(path: Path, out_path: Path, size: int,
                     source_orientation: Optional[int]) -> tuple[bool, Optional[str]]:
    """Genera un JPEG ridimensionato con i pixel già nel verso corretto.

    L'asset viene salvato senza EXIF, quindi l'Orientation dell'originale va
    applicata ai pixel qui: altrimenti le foto scattate col telefono in
    verticale (Orientation 6/8) o capovolto (3) risultano girate."""
    try:
        with Image.open(path) as src:
            img = ImageOps.exif_transpose(src).convert("RGB")
        img.thumbnail((size, size))
        img.save(out_path, quality=90)
        if out_path.exists() and out_path.stat().st_size > 0:
            return True, None
    except Exception as e:
        last_error = f"Pillow: {e}"
    else:
        last_error = None

    result = run(["magick", str(path), "-auto-orient", "-strip", "-resize", f"{size}x{size}", str(out_path)])
    if out_path.exists() and out_path.stat().st_size > 0:
        return True, None
    if result.returncode != 0:
        last_error = f"ImageMagick: {result.stderr.strip()[:300]}"

    for tag in ("PreviewImage", "JpgFromRaw", "ThumbnailImage"):
        run(["exiftool", "-b", f"-{tag}", "-W", str(out_path), str(path)])
        if out_path.exists() and out_path.stat().st_size > 0:
            # Le anteprime embedded nei RAW di solito non portano l'Orientation:
            # si applica quella del file sorgente.
            try:
                with Image.open(out_path) as preview:
                    img = preview.convert("RGB")
                transpose = ORIENTATION_TRANSPOSE.get(source_orientation)
                if transpose is not None:
                    img = img.transpose(transpose)
                img.thumbnail((size, size))
                img.save(out_path, quality=90)
                return True, None
            except Exception as e:
                last_error = f"Pillow (anteprima embedded): {e}"

    return False, last_error or "nessun metodo di generazione ha prodotto un output valido"


# Trasformazione da applicare ai pixel per ciascun valore di EXIF Orientation
# (stessa tabella usata da ImageOps.exif_transpose).
ORIENTATION_TRANSPOSE = {
    2: Image.Transpose.FLIP_LEFT_RIGHT,
    3: Image.Transpose.ROTATE_180,
    4: Image.Transpose.FLIP_TOP_BOTTOM,
    5: Image.Transpose.TRANSPOSE,
    6: Image.Transpose.ROTATE_270,
    7: Image.Transpose.TRANSVERSE,
    8: Image.Transpose.ROTATE_90,
}


def make_video_frame_asset(path: Path, out_path: Path, duration: Optional[float], size: int) -> tuple[bool, Optional[str]]:
    seek = "00:00:05" if duration and duration >= 5.1 else "00:00:00"
    result = run(["ffmpeg", "-ss", seek, "-i", str(path), "-vf",
                  f"scale={size}:{size}:force_original_aspect_ratio=decrease:force_divisible_by=2",
                  "-frames:v", "1", str(out_path), "-y"])
    
    if out_path.exists() and out_path.stat().st_size > 0:
        return True, None
    return False, f"ffmpeg: {result.stderr.strip()}"


def make_video_scaled_asset(path: Path, out_path: Path, size: int) -> tuple[bool, Optional[str]]:
    result = run(["ffmpeg", "-i", str(path), "-vf",
                  f"scale={size}:{size}:force_original_aspect_ratio=decrease:force_divisible_by=2", str(out_path), "-y"])
    if out_path.exists() and out_path.stat().st_size > 0:
        return True, None
    return False, f"ffmpeg: {result.stderr.strip()}"


def parse_image_size(size_str: Optional[str]) -> tuple[Optional[int], Optional[int]]:
    """Parsa l'output di 'exiftool -n -ImageSize' (es. '6000x4000'). Usato come
    fallback per i formati RAW (.dng/.arw/.cr2) che Pillow non sa aprire, quindi
    per cui probe_dimensions() sul file copiato non funziona."""
    if not size_str:
        return None, None
    m = re.match(r"^(\d+)x(\d+)$", str(size_str).strip())
    if not m:
        return None, None
    return int(m.group(1)), int(m.group(2))


def to_strict_camel_case(s: str) -> str:
    s = re.sub(r"^([A-Z]+)(?=[A-Z][a-z]|\d|$)", lambda m: m.group(1).lower(), s)
    return s[0].lower() + s[1:] if s else s


def generate_asset(source_file: Path, sha256: str, output_dir: Path, asset_type: str, size: Optional[int],
                    subdir: str, keep_as_video: bool, is_image: bool, is_video: bool,
                    duration: Optional[float], exif_raw: dict) -> tuple[Optional[dict], Optional[str]]:
    if size is None:
        # ORIGINAL: nessuna copia locale. Il sorgente arriva da una cartella
        # OneDrive in modalità "Files On-Demand": scriverne qui una copia
        # raddoppierebbe temporaneamente lo spazio occupato per ogni file, che
        # con centinaia di GB di libreria non è sostenibile. L'asset viene
        # quindi solo descritto nel manifest (dimensioni, contentType,
        # storagePath): i byte restano quelli del file sorgente, e sarà
        # data-ingestion.py a leggerli direttamente da lì al momento
        # dell'upload SFTP (vedi source_dir in quello script).
        ext = source_file.suffix.lower()
        result_is_video = is_video
        content_type = CONTENT_TYPE_BY_EXT.get(ext, "application/octet-stream")
        width, height = probe_dimensions(source_file, result_is_video)
        if not result_is_video and (width is None or height is None):
            # Formati RAW (.dng/.arw/.cr2): Pillow non li apre, ripiego
            # sull'ImageSize già estratto da exiftool per lo stesso file.
            width, height = parse_image_size(exif_raw.get("ImageSize"))
            if exif_raw.get("Orientation") in SWAPPED_ORIENTATIONS:
                width, height = height, width
        return {
            "mediaAssetType": asset_type,
            "assetKind": "VIDEO" if result_is_video else "IMAGE",
            "width": width,
            "height": height,
            "sizeBytes": source_file.stat().st_size,
            "contentType": content_type,
            # storagePath SENZA il prefisso "output/", relativo alla root della cartella
            # remota (SFTP_REMOTE_BASE_DIR in data-ingestion.py). Include PIPELINE_VERSION:
            # cambiare i parametri di generazione e bumpare la versione produce un
            # path nuovo, evitando che client con l'asset già scaricato/cachato
            # mostrino il contenuto vecchio finché non ricaricano esplicitamente.
            "storagePath": f"v{PIPELINE_VERSION}/{subdir}/{sha256}{ext}",
        }, None

    subdir_path = output_dir / f"v{PIPELINE_VERSION}" / subdir
    subdir_path.mkdir(parents=True, exist_ok=True)

    if is_image:
        out_path = subdir_path / f"{sha256}.jpg"
        ok, error = make_image_asset(source_file, out_path, size, exif_raw.get("Orientation"))
        if not ok:
            return None, error
        result_is_video, content_type = False, "image/jpeg"
        width, height = probe_dimensions(out_path, result_is_video)
    elif is_video and keep_as_video:
        out_path = subdir_path / f"{sha256}.mp4"
        ok, error = make_video_scaled_asset(source_file, out_path, size)
        if not ok:
            return None, error
        result_is_video, content_type = True, "video/mp4"
        width, height = probe_dimensions(out_path, result_is_video)
    elif is_video:
        out_path = subdir_path / f"{sha256}.jpg"
        ok, error = make_video_frame_asset(source_file, out_path, duration, size)
        if not ok:
            return None, error
        result_is_video, content_type = False, "image/jpeg"
        width, height = probe_dimensions(out_path, result_is_video)
    else:
        return None, "tipo file non riconosciuto"

    return {
        "mediaAssetType": asset_type,
        "assetKind": "VIDEO" if result_is_video else "IMAGE",
        "width": width,
        "height": height,
        "sizeBytes": out_path.stat().st_size,
        "contentType": content_type,
        # storagePath SENZA il prefisso "output/", relativo alla root della cartella
        # remota (SFTP_REMOTE_BASE_DIR in data-ingestion.py). Include PIPELINE_VERSION:
        # cambiare i parametri di generazione (es. la dimensione di una thumbnail)
        # e bumpare la versione produce un path nuovo, evitando che client con
        # l'asset già scaricato/cachato mostrino il contenuto vecchio finché non
        # ricaricano esplicitamente.
        "storagePath": f"v{PIPELINE_VERSION}/{subdir}/{out_path.name}",
    }, None

def is_excluded_album_folder(folder_name: str) -> bool:
    """True se folder_name non deve diventare un tag Etichetta/Album
    (vedi EXCLUDED_ALBUM_FOLDER_PATTERNS)."""
    return any(pattern.fullmatch(folder_name) for pattern in EXCLUDED_ALBUM_FOLDER_PATTERNS)


def build_fs_tags(rel_path: Path) -> list[dict]:
    """
    Ogni cartella del path relativo (esclusa la fname) diventa un valore del tag
    namespace=Etichetta, name=Album (stesso tagId per tutte le cartelle: se restasse
    un tag/namespace diverso per ognuna, selezionare due cartelle nel filtro le
    metterebbe in AND invece che in OR, dando sempre lista vuota).
    Le cartelle che matchano EXCLUDED_ALBUM_FOLDER_PATTERNS vengono saltate.
    """
    tags = []
    for folder_name in rel_path.parent.parts:
        if is_excluded_album_folder(folder_name):
            continue
        tags.append({"source": "FOLDER_PATH", "namespace": "Etichetta", "name": "Album", "value": folder_name})
    return tags


def build_exif_tags(exif_raw: dict) -> list[dict]:
    """Tutti i campi EXIF senza un corrispettivo diretto in Media diventano tag."""
    tags = []
    for key, value in exif_raw.items():
        if key in EXIF_FIELDS_MAPPED_TO_MEDIA or value in (None, ""):
            continue
        tags.append({"source": "FILE_METADATA", "namespace": "EXIF", "name": to_strict_camel_case(key), "value": str(value)})
    return tags


def process_file(source_file: Path, source_dir: Path, output_dir: Path) -> dict:
    ext = source_file.suffix.lower()
    is_image = ext in PHOTO_EXT
    is_video = ext in VIDEO_EXT
    rel_path = source_file.relative_to(source_dir)

    file_hash = sha256_of(source_file)
    failures: list[dict] = []

    exif_raw = get_exif(source_file)
    if not exif_raw:
        failures.append({"stage": "exif", "reason": "exiftool non ha restituito metadati"})

    duration_seconds = get_duration_seconds(source_file) if is_video else None
    if is_video and duration_seconds is None:
        failures.append({"stage": "duration", "reason": "ffprobe non è riuscito a determinare la durata"})

    taken_at, taken_at_source = resolve_taken_at(exif_raw, source_file.name)
    if not taken_at:
        failures.append({"stage": "takenAt", "reason": "nessuna data trovata in EXIF né nel nome del file"})

    assets = []
    asset_by_type = {}
    for asset_type, size, subdir, keep_as_video in ASSET_SPECS:
        asset_info, error = generate_asset(
            source_file, file_hash, output_dir, asset_type, size, subdir, keep_as_video,
            is_image, is_video, duration_seconds, exif_raw,
        )
        if asset_info:
            assets.append(asset_info)
            asset_by_type[asset_type] = asset_info
            if asset_info["width"] is None or asset_info["height"] is None:
                failures.append({"stage": f"dimensions:{asset_type}",
                                  "reason": "asset generato correttamente ma ffprobe/Pillow non hanno determinato width/height"})
        else:
            failures.append({"stage": f"asset:{asset_type}", "reason": error or "generazione fallita"})

    tags = build_fs_tags(rel_path) + build_exif_tags(exif_raw)

    original_asset = asset_by_type.get("ORIGINAL")

    manifest = {
        "sha256": file_hash,
        "sourceFile": str(rel_path).replace("\\", "/"),
        "fileName": source_file.name,
        "mediaType": "IMAGE" if is_image else ("VIDEO" if is_video else None),
        "gpsLatitude": exif_raw.get("GPSLatitude"),
        "gpsLongitude": exif_raw.get("GPSLongitude"),
        "gpsAltitude": exif_raw.get("GPSAltitude"),
        "width": original_asset["width"] if original_asset else None,
        "height": original_asset["height"] if original_asset else None,
        "fileSize": original_asset["sizeBytes"] if original_asset else None,
        "durationMilliseconds": round(duration_seconds * 1000) if duration_seconds else None,
        "contentType": original_asset["contentType"] if original_asset else None,
        "takenAt": taken_at,
        "mediaAssets": assets,
        "tags": tags,
        "pipelineVersion": PIPELINE_VERSION,
        # Campi di servizio SOLO per lo script, il backend non li deve ricevere
        # (data-ingestion.py li rimuove prima di inviare il payload):
        "_takenAtSource": taken_at_source,
        "_failures": failures,
        "_readyForIngestion": taken_at is not None and original_asset is not None
        and len([f for f in failures if f["stage"].startswith("asset:")]) == 0,
    }
    return manifest


def log_event(log_file, event: dict) -> None:
    print(f"  [{event.get('stage', 'info')}] {event.get('reason', event.get('message', ''))}")
    log_file.write(json.dumps(event, ensure_ascii=False) + "\n")
    log_file.flush()


def main():
    parser = argparse.ArgumentParser(description="Genera asset e manifest per foto/video")
    parser.add_argument("source_dir", type=Path)
    parser.add_argument("output_dir", type=Path)
    parser.add_argument("--file", type=Path, default=None,
                         help="Elabora solo questo file (path assoluto o relativo a source_dir)")
    parser.add_argument("--limit", type=int, default=None,
                         help="Elabora al massimo N file non ancora aggiornati per invocazione "
                              "(utile con sorgente OneDrive Files On-Demand e poco spazio libero: "
                              "si può rilanciare lo script più volte, un lotto alla volta, senza "
                              "dover scaricare/idratare tutta la libreria in un colpo solo)")
    args = parser.parse_args()

    source_dir: Path = args.source_dir.resolve()
    output_dir: Path = args.output_dir
    output_dir.mkdir(parents=True, exist_ok=True)
    metadata_dir = output_dir / "metadata"
    metadata_dir.mkdir(parents=True, exist_ok=True)

    uploaded_csv = output_dir / UPLOADED_CSV_NAME
    cleanup_csv = output_dir / ASSET_CLEANUP_CSV_NAME
    log_path = output_dir / "preparation.log.jsonl"
    log_file = open(log_path, "a", encoding="utf-8")
    
    log_skipped_path = output_dir / "preparation-skipped.log.jsonl"
    log_skipped_file = open(log_skipped_path, "a", encoding="utf-8")

    if args.file:
        target = args.file.resolve()
        try:
            target.relative_to(source_dir)
        except ValueError:
            parser.error(f"--file {target} non è dentro source_dir {source_dir}")
        all_files = [target]
    else:
        all_files = [f for f in source_dir.rglob("*") if f.is_file() and f.suffix.lower() in ALL_EXT]

    total = len(all_files)
    uploaded_versions = read_uploaded_versions(uploaded_csv)

    processed = skipped = failed = 0

    for idx, file in enumerate(all_files, 1):
        file_hash = sha256_of(file)

        recorded_version = uploaded_versions.get(file_hash)
        if recorded_version is not None:
            if recorded_version >= PIPELINE_VERSION:
                log_event(log_skipped_file, {"stage": "skip", "hash": file_hash, "file": str(file),
                                      "reason": f"già caricato con versione {recorded_version} >= {PIPELINE_VERSION}"})
                skipped += 1
                continue
            else:
                log_event(log_file, {"stage": "reprocess", "hash": file_hash, "file": str(file),
                                      "reason": f"versione pipeline aggiornata ({recorded_version} -> {PIPELINE_VERSION}), rielaboro"})
                remove_uploaded_entry(uploaded_csv, file_hash)

                # Il manifest della versione precedente sta per essere sovrascritto:
                # prima di perderlo, salvo gli storagePath che referenziava, così
                # data-ingestion.py potrà eliminare i corrispondenti asset orfani sul
                # remoto (il path della nuova versione è diverso, quindi i vecchi non
                # verrebbero mai più referenziati né sovrascritti).
                old_manifest_path = metadata_dir / f"{file_hash}.json"
                if old_manifest_path.exists():
                    try:
                        old_manifest = json.loads(old_manifest_path.read_text(encoding="utf-8"))
                        old_storage_paths = [a["storagePath"] for a in old_manifest.get("mediaAssets", [])]
                        append_cleanup_entries(
                            cleanup_csv, file_hash, old_storage_paths,
                            recorded_version, datetime.now(timezone.utc).isoformat(),
                        )
                    except (json.JSONDecodeError, KeyError) as e:
                        log_event(log_file, {"stage": "cleanup-scan", "hash": file_hash, "file": str(file),
                                              "reason": f"impossibile leggere il manifest precedente per il cleanup remoto: {e}"})

        if args.limit is not None and processed >= args.limit:
            print(f"\nLimite di {args.limit} file raggiunto per questa esecuzione, mi fermo qui "
                  f"(rilancia lo script per continuare con i restanti).")
            break

        print(f"[{idx}/{total}] {file}")
        try:
            manifest = process_file(file, source_dir, output_dir)
        except Exception as e:
            log_event(log_file, {"stage": "unexpected", "file": str(file), "reason": str(e)})
            failed += 1
            continue

        manifest_path = metadata_dir / f"{manifest['sha256']}.json"
        manifest_path.write_text(json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8")

        for f in manifest["_failures"]:
            log_event(log_file, {**f, "hash": manifest["sha256"], "file": str(file)})
        if manifest["_failures"]:
            failed += 1
        processed += 1

    log_file.close()
    print(f"\nCompletato. Processati: {processed}, saltati: {skipped}, con problemi: {failed}.")
    if failed:
        print(f"Dettagli in: {log_path}")


if __name__ == "__main__":
    main()