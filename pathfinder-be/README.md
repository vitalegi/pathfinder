# pathfinder-be

## Configuration

### Env variables

```properties
# DB
QUARKUS_DATASOURCE_USERNAME=pathfinder
QUARKUS_DATASOURCE_JDBC_URL=jdbc:postgresql://localhost:50100/pathfinder
QUARKUS_DATASOURCE_PASSWORD=pathfinder

# CORS
QUARKUS_HTTP_CORS_ORIGINS=http://localhost:5173

# ACCESS TOKENS: pool (issuer), client id and public keys served by the auth service (the last one is not used in dev)
QUARKUS_OIDC_AUTH_SERVER_URL=xxxx
QUARKUS_OIDC_CLIENT_ID=xxxx
QUARKUS_OIDC_JWKS_PATH=http://auth:8080/internal/jwks/pathfinder

# INGESTION API (required outside dev and test: without it the application does not start)
INGEST_API_KEY=xxxx

# MEDIA LINKS: secrets that sign them (required as above; the first one is the same of the media server)
MEDIA_SECURE_LINK_SECRET=xxxx
MEDIA_DOWNLOAD_LINK_SECRET=xxxx

# MEDIA: public URL of the media server and folder of the files (required as above)
MEDIA_SECURE_LINK_BASEURL=xxxx
MEDIA_LOCAL_DIR=xxxx
```

## Running the application in dev mode

You can run your application in dev mode that enables live coding using:

```shell script
./mvnw quarkus:dev
```

> **_NOTE:_**  Quarkus now ships with a Dev UI, which is available in dev mode only at <http://localhost:8080/q/dev/>.

## Packaging and running the application

The application can be packaged using:

```shell script
./mvnw package
```

It produces the `quarkus-run.jar` file in the `target/quarkus-app/` directory.

The application is now runnable using `java -jar target/quarkus-app/quarkus-run.jar`.

If you want to build an _über-jar_, execute the following command:

```shell script
./mvnw package -Dquarkus.package.jar.type=uber-jar
```

The application, packaged as an _über-jar_, is now runnable using `java -jar target/*-runner.jar`.

## Creating an image

The `Dockerfile` in this folder compiles the application (Maven stage) and builds the runtime image. The release
images are built by the GitHub Actions workflow on the version tags, see the main README.

```shell script
docker build -t pathfinder-be .
```

Run the image with:

```shell script
docker run -i --rm -p 8080:8080 pathfinder-be
```

## Check for updates

```shell script
mvn versions:display-dependency-updates
```

## Check for updates

```shell script
mvn versions:use-latest-releases "-DgenerateBackupPoms=false"
```
