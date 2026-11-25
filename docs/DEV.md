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
