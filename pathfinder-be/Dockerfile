# syntax=docker/dockerfile:1
#
# Immagine del backend, costruita in due stage:
#  - build: Maven (stessa versione del wrapper in .mvn/wrapper: aggiornarle insieme; il wrapper non va qui perche'
#    senza unzip scarica il tar.gz e ne fallisce il controllo SHA). Gira sulla piattaforma
#    nativa del runner (BUILDPLATFORM): il risultato e' un jar, indipendente dall'architettura, quindi anche per
#    un'immagine arm64 non serve emulare la compilazione;
#  - runtime: JRE minimale, utente non-root; l'healthcheck usa il wget di busybox (niente pacchetti da installare).
# I test non girano qui: sono nella CI (pathfinder-be-ci.yml), che la release richiede verde.

# --- STAGE 1: build ---
FROM --platform=$BUILDPLATFORM maven:3.9.16-eclipse-temurin-21 AS build

WORKDIR /build

# Niente dependency:go-offline: scarica molti piu' artefatti di quelli che servono a package e il suo layer non
# sopravvive comunque al cambio di versione del pom a ogni rilascio (ogni build riparte da un repository vuoto, e
# troppe richieste a Maven Central danno 429). La cache su /root/.m2 evita i download ripetuti nella stessa build.
# mvn-retry.sh ripete la build solo se il fallimento e' un download rifiutato (429); la cache su /root/.m2 tiene
# quanto gia' scaricato, quindi i tentativi successivi completano il lavoro.
COPY scripts/mvn-retry.sh /usr/local/bin/mvn-retry
COPY pom.xml ./
COPY src/ src/
RUN --mount=type=cache,target=/root/.m2 mvn-retry -q -B -ntp -DskipTests package

# --- STAGE 2: runtime ---
FROM eclipse-temurin:21-jre-alpine AS runtime

WORKDIR /deployments

RUN addgroup -S app && adduser -S app -G app && chown -R app:app /deployments

COPY --from=build --chown=app:app /build/target/quarkus-app/lib/ /deployments/lib/
COPY --from=build --chown=app:app /build/target/quarkus-app/*.jar /deployments/
COPY --from=build --chown=app:app /build/target/quarkus-app/app/ /deployments/app/
COPY --from=build --chown=app:app /build/target/quarkus-app/quarkus/ /deployments/quarkus/

EXPOSE 8080
USER app

ENV JAVA_TOOL_OPTIONS="-Dquarkus.http.host=0.0.0.0 -Djava.util.logging.manager=org.jboss.logmanager.LogManager"

HEALTHCHECK --interval=30s --timeout=3s --start-period=10s --retries=3 \
  CMD wget -q -O /dev/null http://localhost:8080/q/health/live || exit 1

ENTRYPOINT ["java", "-jar", "/deployments/quarkus-run.jar"]
