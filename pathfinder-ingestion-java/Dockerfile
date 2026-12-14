# Immagine di esecuzione: jar già compilato sul PC (mvn package) + tool esterni.
FROM eclipse-temurin:21-jre-noble

RUN apt-get update && apt-get install -y --no-install-recommends \
    libimage-exiftool-perl \
    ffmpeg \
    imagemagick \
    libheif-plugin-libde265 \
    && rm -rf /var/lib/apt/lists/*

# Ubuntu fornisce ImageMagick 6 ("convert"), il codice invoca "magick" (IM7, come su Windows):
# l'alias serve solo se manca.
RUN command -v magick >/dev/null 2>&1 || ln -s /usr/bin/convert /usr/local/bin/magick

# Controllo: un HEIC (HEVC, come quelli degli iPhone) deve convertirsi, altrimenti la build fallisce.
# Il decoder HEVC di libheif e' il plugin libde265, solo "consigliato" e quindi escluso da --no-install-recommends.
COPY docker/smoke-test.heic /tmp/smoke-test.heic
RUN magick /tmp/smoke-test.heic /tmp/smoke-test.jpg && rm /tmp/smoke-test.heic /tmp/smoke-test.jpg

WORKDIR /app
COPY target/pathfinder-ingestion.jar /app/pathfinder-ingestion.jar
COPY docker-entrypoint.sh /app/docker-entrypoint.sh
# Toglie gli eventuali CR (checkout Windows precedente a .gitattributes): con CRLF la shebang non si avvia
RUN sed -i 's/\r$//' /app/docker-entrypoint.sh && chmod 755 /app/docker-entrypoint.sh

ENTRYPOINT ["/app/docker-entrypoint.sh"]
CMD ["--help"]
