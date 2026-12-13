# Installation

Target: Linux x86_64 with Docker Engine and the Compose plugin. Every command below uses only `docker`,
`tar`, `gzip`, `cat` and `sha256sum`. Nothing is built or pulled on the target machine.

Release files: `perimeter-bundle.tar.gz` and `SHA256SUMS`. Put both in one directory and run the commands
from that directory.

## The users file

The users file is the only secret the site supplies. It is a JSON array of
`{"username": "...", "role": "INGEST|OPERATOR|SUPERVISOR", "password": "..."}` and it goes to
`perimeter/secrets/users.json`. It must be readable by the container user (mode `644` is enough). It is
mounted read-only into the two backend instances and read at start-up; restart them after changing it.

The database passwords and the token signing key are generated on the first start and kept in the Docker
volume `perimeter_generated-secrets`. They are never in an image, in this bundle or in a log.

## (a) Start v1.1.0 on an empty database

```sh
sha256sum -c SHA256SUMS
tar -xzf perimeter-bundle.tar.gz
docker load -i perimeter/images.tar
cat /path/to/users.json > perimeter/secrets/users.json
docker compose -f perimeter/compose.yaml up -d --wait
```

- Console: `http://<host>:8080/`
- API: `http://<host>:8080/api/v1/...`, readiness on `http://<host>:8080/health`
- To publish another port, prefix the last command with `PUBLIC_PORT=9090`.

## (b) Start v1.0.0 on an empty database

Same as (a), with the version set on the last command:

```sh
VERSION=1.0.0 docker compose -f perimeter/compose.yaml up -d --wait
```

## (c) Upgrade a running v1.0.0 to v1.1.0

No downtime: one instance is replaced at a time, and the database is changed in steps that both versions
accept. `perimeter/CR-1.md` explains what each step locks, how to verify it and how to go back.

```sh
VERSION=1.1.0 MIGRATE_TARGET=4 docker compose -f perimeter/compose.yaml run --rm migrate
VERSION=1.1.0 docker compose -f perimeter/compose.yaml up -d --no-deps --wait backend-1
VERSION=1.1.0 docker compose -f perimeter/compose.yaml up -d --no-deps --wait backend-2
VERSION=1.1.0 docker compose -f perimeter/compose.yaml up -d --no-deps console
VERSION=1.1.0 docker compose -f perimeter/compose.yaml run --rm migrate backfill
VERSION=1.1.0 docker compose -f perimeter/compose.yaml run --rm migrate
```

Check after each step that `docker compose -f perimeter/compose.yaml ps` shows the replaced service healthy.
The backfill must print `"rowsStillNull":0` before the last command is run.

## Check, stop, remove

```sh
docker compose -f perimeter/compose.yaml ps
docker compose -f perimeter/compose.yaml logs --tail 50 backend-1 backend-2
docker compose -f perimeter/compose.yaml down        # stop, keep the data
docker compose -f perimeter/compose.yaml down -v     # stop and delete the database and the generated secrets
```

Give the same `VERSION` to `ps`, `logs` and `down` as the one the system was started with.

## What runs

| Service | Image | Role |
|---|---|---|
| `lb` | `nginxinc/nginx-unprivileged:1.29.8-alpine3.23` | Only published port (8080). Balances the two backends, forwards the console. |
| `backend-1`, `backend-2` | `perimeter-backend:<version>` | The API. |
| `console` | `perimeter-console:<version>` | Static files of the operator console. |
| `db` | `postgres:16.16-alpine3.24` | The database, on the volume `perimeter_db-data`. |
| `init`, `migrate` | `perimeter-backend:<version>` | One-shot: generate the secrets, apply the schema migrations. They exit with code 0. |

Sized for 2 CPU cores and 6 GB of memory: the backends are capped at 1 GB each and the database at 2 GB.
No container is privileged, uses the host network, adds a capability or mounts anything outside the
`perimeter` directory.
