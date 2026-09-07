# DEV

## Setup network

```shell script
docker network create pathfinder-net
```

## Start local postgres

```shell script
docker run -d `
  --name pathfinder-pg `
  -e POSTGRES_DB=pathfinder `
  -e POSTGRES_USER=pathfinder `
  -e POSTGRES_PASSWORD=pathfinder `
  -p 50100:5432 `
  -v pathfinder_pgdata:/var/lib/postgresql `
  --restart unless-stopped `
  postgres:18.6
```

## Start local s3

```shell script
docker run -d `
  --name pathfinder-s3 `
  --network pathfinder-net `
  --publish 50101:4566 `
  --env-file .env `
  -e SERVICES=s3 `
  -e START_WEB=0 `
  -e PERSISTENCE=1 `
  -v pathfinder_s3data:/var/lib/localstack `
  --restart unless-stopped `
  localstack/localstack:stable
```

## Setup local s3

```shell script
docker exec -it pathfinder-s3 awslocal s3 mb s3://media-storage --region eu-north-1

# oppure con comandi separati
docker exec -it pathfinder-s3 bash
awslocal s3 mb s3://media-storage --region eu-north-1
awslocal s3 ls
awslocal s3 ls s3://media-storage
```
