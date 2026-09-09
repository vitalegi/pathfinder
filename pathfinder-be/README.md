# pathfinder-be

## Configuration

### Env variables

```properties
# DB
QUARKUS_DATASOURCE_USERNAME=pathfinder
QUARKUS_DATASOURCE_JDBC_URL=jdbc:postgresql://localhost:50100/pathfinder
QUARKUS_DATASOURCE_PASSWORD=pathfinder

# S3
QUARKUS_S3_AWS_CREDENTIALS_STATIC_PROVIDER_SECRET_ACCESS_KEY=test
QUARKUS_S3_AWS_CREDENTIALS_TYPE=static
QUARKUS_S3_AWS_CREDENTIALS_STATIC_PROVIDER_ACCESS_KEY_ID=test
QUARKUS_S3_ENDPOINT_OVERRIDE=http://localhost:50101
S3_BUCKET=media-storage

# CORS
CORS_ORIGINS=http://localhost:5173

# INGESTION API
INGEST_API_KEY=xxxx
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

```shell script
docker build -f src/main/docker/Dockerfile.jvm -t vitalegi/pathfinder-be .
```

Run the image with:

```shell script
docker run -i --rm -p 8080:8080 vitalegi/pathfinder-be
```

## Check for updates

```shell script
mvn versions:display-dependency-updates
```

## Check for updates

```shell script
mvn versions:use-latest-releases "-DgenerateBackupPoms=false"
```
