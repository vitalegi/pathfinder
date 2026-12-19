# Immagine di esecuzione: jar già compilato sul PC (mvn package) + tool esterni.
# Ubuntu 26.04 (resolute): libheif 1.21 e ImageMagick 7. Con Ubuntu 24.04 (libheif 1.17) le foto iPhone in
# modalità ritratto con HDR (iOS 18+) non si aprivano: vedi smoke-test-depth-gainmap.heic qui sotto.
FROM eclipse-temurin:21-jre-resolute

RUN apt-get update && apt-get install -y --no-install-recommends \
    libimage-exiftool-perl \
    ffmpeg \
    imagemagick \
    libheif-plugin-libde265 \
    && rm -rf /var/lib/apt/lists/*

# Controllo: un HEIC (HEVC, come quelli degli iPhone) deve convertirsi, altrimenti la build fallisce.
# Il decoder HEVC di libheif e' il plugin libde265, solo "consigliato" e quindi escluso da --no-install-recommends.
# Secondo controllo: stessa struttura delle foto iPhone in modalità ritratto con HDR, cioè una mappa di profondità
# (auxC urn:mpeg:hevc:2015:auxid:2) collegata sia all'immagine principale sia alla gain map HDR (item "tmap").
# libheif 1.17 scarta il "tmap" e poi fallisce con "Non-existing depth image referenced (2.2000)".
# Il file è smoke-test.heic con queste aggiunte (stessi dati HEVC per tutte le immagini).
COPY docker/smoke-test.heic docker/smoke-test-depth-gainmap.heic /tmp/
RUN magick /tmp/smoke-test.heic /tmp/smoke-test.jpg \
    && magick /tmp/smoke-test-depth-gainmap.heic /tmp/smoke-test-depth-gainmap.jpg \
    && rm /tmp/smoke-test*

WORKDIR /app
COPY target/pathfinder-ingestion.jar /app/pathfinder-ingestion.jar
COPY docker-entrypoint.sh /app/docker-entrypoint.sh
# Toglie gli eventuali CR (checkout Windows precedente a .gitattributes): con CRLF la shebang non si avvia
RUN sed -i 's/\r$//' /app/docker-entrypoint.sh && chmod 755 /app/docker-entrypoint.sh

ENTRYPOINT ["/app/docker-entrypoint.sh"]
CMD ["--help"]
