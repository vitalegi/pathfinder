#!/bin/sh
# Uso: docker run ... vitalegi/pathfinder-ingestion-java preparation|ingestion <source_dir> <output_dir> [opzioni]
set -e

case "$1" in
  preparation) main=it.vitalegi.pathfinder.ingestion.PreparationMain ;;
  ingestion) main=it.vitalegi.pathfinder.ingestion.IngestionMain ;;
  *)
    echo "Uso: preparation|ingestion <source_dir> <output_dir> [opzioni]"
    echo "     preparation --help / ingestion --help per le opzioni"
    exit 2
    ;;
esac
shift

echo "=== TOOL VERSIONS ==="
java -version 2>&1 | head -n 1
ffmpeg -version | head -n 1
echo "exiftool $(exiftool -ver)"
magick -version | head -n 1
echo "====================="

exec java -cp /app/pathfinder-ingestion.jar "$main" "$@"
