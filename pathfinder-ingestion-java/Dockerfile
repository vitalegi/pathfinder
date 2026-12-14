# Immagine di esecuzione: jar già compilato sul PC (mvn package) + tool esterni.
FROM eclipse-temurin:21-jre-noble

RUN apt-get update && apt-get install -y --no-install-recommends \
    libimage-exiftool-perl \
    ffmpeg \
    imagemagick \
    && rm -rf /var/lib/apt/lists/*

# Ubuntu fornisce ImageMagick 6 ("convert"), il codice invoca "magick" (IM7, come su Windows):
# l'alias serve solo se manca.
RUN command -v magick >/dev/null 2>&1 || ln -s /usr/bin/convert /usr/local/bin/magick

WORKDIR /app
COPY target/pathfinder-ingestion.jar /app/pathfinder-ingestion.jar
COPY docker-entrypoint.sh /app/docker-entrypoint.sh
# Toglie gli eventuali CR (checkout Windows precedente a .gitattributes): con CRLF la shebang non si avvia
RUN sed -i 's/\r$//' /app/docker-entrypoint.sh && chmod 755 /app/docker-entrypoint.sh

ENTRYPOINT ["/app/docker-entrypoint.sh"]
CMD ["--help"]
