# Perimeter

A backend that ingests a live position feed and raises alerts when an asset enters a restricted zone, an
operator console with a live map, and a delivery that runs two backend instances behind a load balancer.

This is release 1.0.0. The design notes, the evidence and the change record are in the README of release 1.1.0.

- Installation of the offline bundle: [INSTALL.md](INSTALL.md)
- Runbook: [docs/RUNBOOK.md](docs/RUNBOOK.md)
- Contract: [api/openapi.yaml](api/openapi.yaml)
- Diagrams: [docs/diagrams](docs/diagrams)

## Run from a checkout

Docker with Compose; JDK 21, Maven and Node 24 only for the tests.

```sh
docker build --platform linux/amd64 -t perimeter-backend:dev backend
docker build --platform linux/amd64 -t perimeter-console:dev console
cp /path/to/users.json deploy/secrets/users.json
VERSION=dev docker compose -f deploy/compose.yaml up -d --wait
FEED_PASSWORD=... python3 tools/replay.py --speed max
```

The console is on `http://localhost:8080/`.

## Tests

```sh
cd backend && mvn test                 # needs Docker for PostgreSQL
cd console && npm ci && npm test
```
