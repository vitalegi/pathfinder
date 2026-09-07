FROM python:3.14-trixie

RUN apt-get update && apt-get install -y --no-install-recommends \
    libimage-exiftool-perl \
    exiftool \
    ffmpeg \
    imagemagick \
    && rm -rf /var/lib/apt/lists/*

# Alcune build di ImageMagick forniscono solo "convert" (IM6), non "magick" (IM7):
# creiamo l'alias solo se serve, così funziona con entrambe senza doverlo sapere a priori.
RUN command -v magick >/dev/null 2>&1 || ln -s /usr/bin/convert /usr/local/bin/magick

WORKDIR /app
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY ingestion_common.py data-preparation.py data-ingestion.py ./

ENTRYPOINT ["sh", "-c", "echo '=== TOOL VERSIONS ===' && python --version && ffmpeg -version | head -n 1 && exiftool -ver | sed 's/^/exiftool version /' && magick -version | head -n 1 && echo '=====================' && exec python \"$@\"", "--"]
