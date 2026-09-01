import argparse
import hashlib
import json
import subprocess
from pathlib import Path

from PIL import Image
from pillow_heif import register_heif_opener

register_heif_opener()

PHOTO_EXT = {".heic", ".jpg", ".jpeg", ".png", ".webp", ".tiff", ".dng", ".arw", ".cr2"}
VIDEO_EXT = {".mov", ".mp4", ".avi", ".mkv", ".m4v"}


def run(cmd):
    subprocess.run(cmd, capture_output=True, check=False)


def sha256_of(path: Path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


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
    result = subprocess.run(cmd, capture_output=True, text=True, check=False)
    try:
        data = json.loads(result.stdout)
        return data[0] if data else {}
    except (json.JSONDecodeError, IndexError):
        return {}


def get_duration(path: Path):
    cmd = [
        "ffprobe", "-v", "error", "-show_entries", "format=duration",
        "-of", "default=noprint_wrappers=1:nokey=1", str(path),
    ]
    result = subprocess.run(cmd, capture_output=True, text=True, check=False)
    try:
        return float(result.stdout.strip())
    except ValueError:
        return None


def make_image_preview(path: Path, preview_path: Path, size: int) -> bool:
    ext = path.suffix.lower()

    # Tentativo 1: Pillow / pillow-heif
    try:
        img = Image.open(path).convert("RGB")
        img.thumbnail((size, size))
        img.save(preview_path, quality=90)
        if preview_path.exists() and preview_path.stat().st_size > 0:
            print(f"Preview {size}px generata con Pillow{' (HEIC)' if ext == '.heic' else ''}")
            return True
    except Exception:
        pass

    # Tentativo 2: ImageMagick
    try:
        run(["magick", str(path), "-strip", "-resize", f"{size}x{size}", str(preview_path)])
        if preview_path.exists() and preview_path.stat().st_size > 0:
            print(f"Preview {size}px generata con ImageMagick")
            return True
    except Exception:
        pass

    # Tentativo 3: thumbnail embedded via exiftool
    for tag in ("PreviewImage", "JpgFromRaw", "ThumbnailImage"):
        try:
            run(["exiftool", "-b", f"-{tag}", "-W", str(preview_path), str(path)])
            if preview_path.exists() and preview_path.stat().st_size > 0:
                run(["magick", str(preview_path), "-resize", f"{size}x{size}", str(preview_path)])
                print(f"Preview {size}px generata con exiftool (tag {tag})")
                return True
        except Exception:
            pass

    return False


def make_video_preview(path: Path, preview_path: Path, duration, size: int) -> bool:
    seek = "00:00:05" if duration and duration >= 5.1 else "00:00:00"
    run(["ffmpeg", "-ss", seek, "-i", str(path), "-vf", f"scale={size}:{size}:force_original_aspect_ratio=decrease",
         "-frames:v", "1", str(preview_path), "-y"])
    if preview_path.exists() and preview_path.stat().st_size > 0:
        print(f"Preview {size}px generata con ffmpeg")
        return True
    return False


def main():
    parser = argparse.ArgumentParser(description="Genera JSON metadati e preview per foto/video")
    parser.add_argument("source_dir", type=Path, help="Cartella radice dei file multimediali")
    parser.add_argument("output_dir", type=Path, help="Cartella dove salvare JSON e preview")
    args = parser.parse_args()

    source_dir: Path = args.source_dir
    output_dir: Path = args.output_dir
    preview_sizes = [300, 600, 1920]

    output_dir.mkdir(parents=True, exist_ok=True)

    all_files = [
        f for f in source_dir.rglob("*")
        if f.is_file() and f.suffix.lower() in (PHOTO_EXT | VIDEO_EXT)
    ]
    total = len(all_files)

    for idx, file in enumerate(all_files, 1):
        ext = file.suffix.lower()
        is_image = ext in PHOTO_EXT
        is_video = ext in VIDEO_EXT

        print(f"[{idx}/{total}] Elaborazione file: {file}")

        file_hash = sha256_of(file)
        json_path = output_dir / f"{file_hash}.json"

        rel_path = file.relative_to(source_dir.parent)
        rel_segments = list(rel_path.parts)

        exif_obj = get_exif(file)
        exif_obj["RelativePath"] = rel_segments
        exif_obj["FileSize"] = file.stat().st_size
        exif_obj["FileName"] = file.name
        exif_obj["SHA256"] = file_hash

        duration = None
        if is_video:
            duration = get_duration(file)
            exif_obj["Duration"] = duration

        json_path.write_text(
            json.dumps(exif_obj, ensure_ascii=False, indent=2), encoding="utf-8"
        )

        for preview_size in preview_sizes:
            preview_path = output_dir / f"{file_hash}-{preview_size}-preview.jpg"
            if is_image:
                ok = make_image_preview(file, preview_path, preview_size)
                if not ok:
                    print(f"  ATTENZIONE: Impossibile generare la preview {preview_size}px per {file}")
            elif is_video:
                ok = make_video_preview(file, preview_path, duration, preview_size)
                if not ok:
                    print(f"  ATTENZIONE: Impossibile generare la preview {preview_size}px per {file}")

        print(f"Completato: {file_hash}")

    print("Elaborazione terminata con successo!")


if __name__ == "__main__":
    main()