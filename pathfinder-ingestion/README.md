# README

## Docker

### Build

```shell script
cd pathfinder-ingestion
docker build -t vitalegi/pathfinder-ingestion .



docker buildx create --name multiarch-builder --driver docker-container --use
docker buildx inspect --bootstrap
cd pathfinder-ingestion
docker buildx build --platform linux/amd64,linux/arm64 -t vitalegi/pathfinder-ingestion:latest --push .
```

### Run

Scans the entire folder, generates all media / json

```powershell
docker run  `
    --rm `
    -v "C:\a\projects\pathfinder\sample:/app/input" `
    -v "C:\a\projects\pathfinder\output:/app/output" `
    vitalegi/pathfinder-ingestion `
    data-preparation.py `
    "/app/input" `
    "/app/output"
```

Scans one exact file inside source dir

```powershell

docker run  `
    --rm `
    -v "C:\a\projects\pathfinder\sample:/app/input" `
    -v "C:\a\projects\pathfinder\output:/app/output" `
    vitalegi/pathfinder-ingestion `
    data-preparation.py `
    "/app/input" `
    "/app/output" `
    --file "/app/input/20260704-20260705 Valmalenco/IMG_1234.heic"
```

Uploads all files in output dir not already successfully uploaded

```powershell
docker run  `
    --rm `
    --env-file C:/a/projects/pathfinder/pathfinder-ingestion/.env.dockerized `
    -v "C:\a\projects\pathfinder\output:/app/output" `
    --network pathfinder-net `
    vitalegi/pathfinder-ingestion `
     data-ingestion.py `
     "/app/output"
```

Uploads one file. --file path is relative to the source file

```powershell
docker run  `
    --rm `
    --env-file C:/a/projects/pathfinder/pathfinder-ingestion/.env.dockerized `
    -v "C:\a\projects\pathfinder\sample:/app/input" `
    -v "C:\a\projects\pathfinder\output:/app/output" `
    --network pathfinder-net `
    vitalegi/pathfinder-ingestion `
     data-ingestion.py  `
     "/app/output" `
     --file "/app/input/20260704-20260705 Valmalenco/IMG_1234.heic"
```

## Windows

### Setup

```powershell
$env:PATH += ';C:\a\projects\pathfinder\exiftool-13.59_64'
$env:PATH += ';C:\a\projects\pathfinder\ffmpeg-2026-08-30-git-818cecc6e1-essentials_build\bin'

cd pathfinder-ingestion
python -m venv venv
venv\Scripts\activate          # Windows
pip install -r requirements.txt

copy .env.example .env
# set proper variables

```

#### Exiftool

```powershell
$env:PATH += ';C:\a\projects\pathfinder\exiftool-13.59_64'
exiftool.exe -ver
13.59
```

#### FFMpeg

```powershell
$env:PATH += ';C:\a\projects\pathfinder\ffmpeg-2026-08-30-git-818cecc6e1-essentials_build\bin'
ffmpeg -version
>> 
ffmpeg version 2026-08-30-git-818cecc6e1-essentials_build-www.gyan.dev Copyright (c) 2000-2026 the FFmpeg developers
built with gcc 16.1.0 (Rev2, Built by MSYS2 project)
configuration: --enable-gpl --enable-version3 --enable-static --disable-w32threads --disable-autodetect --enable-cairo --enable-fontconfig --enable-iconv --enable-gnutls --enable-libxml2 --enable-gmp --enable-bzlib --enable-lzma --enable-zlib --enable-libsrt --enable-libssh --enable-libzmq --enable-avisynth --enable-sdl2 --enable-libwebp --enable-libx264 --enable-libx265 --enable-libxvid --enable-libaom --enable-libopenjpeg --enable-libvpx --enable-mediafoundation --enable-libass --enable-libfreetype --enable-libfribidi --enable-libharfbuzz --enable-libvidstab --enable-libvmaf --enable-libzimg --enable-amf --enable-cuda-llvm --enable-cuvid --enable-dxva2 --enable-d3d11va --enable-d3d12va --enable-ffnvcodec --enable-libvpl --enable-nvdec --enable-nvenc --enable-vaapi --enable-openal --enable-libgme --enable-libopenmpt --enable-libopencore-amrwb --enable-libmp3lame --enable-libtheora --enable-libvo-amrwbenc --enable-libgsm --enable-libopencore-amrnb --enable-libopus --enable-libspeex --enable-libvorbis --enable-librubberband
libavutil      61.  6.100 / 61.  6.100
libavcodec     63.  8.101 / 63.  8.101
libavformat    63.  6.100 / 63.  6.100
libavdevice    63.  2.100 / 63.  2.100
libavfilter    12.  4.100 / 12.  4.100
libswscale     10.  2.100 / 10.  2.100
libswresample   7.  2.100 /  7.  2.100

Exiting with exit code 0
```

#### ImageMagick

```powershell
magick -version
Version: ImageMagick 7.1.2-30 Q16-HDRI x64 344e905:20260823 https://imagemagick.org
Copyright: (C) 1999 ImageMagick Studio LLC
License: https://imagemagick.org/license/
Features: Channel-masks(64-bit) Cipher DPC HDRI Modules OpenCL OpenMP(2.0)
Delegates (built-in): bzlib cairo freetype gslib heic jng jp2 jpeg jxl lcms lqr lzma openexr pangocairo png ps raqm raw rsvg tiff webp xml zip zlib
Compiler: Visual Studio 2026 (195136256)
```

#### Python

```powershell
python --version
#Python 3.14.4

# installazione pulita
pip install --upgrade pillow-heif

# installazione da requirements
python -m venv venv
venv\Scripts\activate
pip install -r requirements.txt
```

### Run

Scans the entire folder, generates all media / json

```powershell
python data-preparation.py "C:\a\projects\pathfinder\sample" "C:\a\projects\pathfinder\output"
```

Scans one exact file inside source dir

```powershell
python data-preparation.py "D:\Foto" "C:\a\projects\pathfinder\output" --file "C:\a\projects\pathfinder\sample\20260704-20260705 Valmalenco\IMG_1234.heic"
```

Uploads all files in output dir not already successfully uploaded

```powershell
python data-ingestion.py "C:\a\projects\pathfinder\output"
```

Uploads one file. --file path is relative to the source file

```powershell
python data-ingestion.py "C:\a\projects\pathfinder\output" --file "C:\a\projects\pathfinder\sample\20260704-20260705 Valmalenco\IMG_1234.heic"
```
