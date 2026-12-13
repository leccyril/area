# Runbook

Everything here runs inside the environment with `docker` only. `C` stands for
`docker compose -f perimeter/compose.yaml`; `PSQL` for `C exec db psql -U perimeter_owner -d perimeter -c`.

Where to look first: `C ps` (all of `lb`, `backend-1`, `backend-2`, `console`, `db` are up and healthy),
then `C logs --since 10m backend-1 backend-2 | grep -E '"level":"(WARN|ERROR)"'`. Every log line is JSON with
a `requestId`; the same id is in the `lb` access log and in the `X-Request-Id` response header.

Metrics without any external service: `C exec backend-1 wget -qO- http://127.0.0.1:8081/actuator/prometheus`
(`perimeter_ingest_lines_total{outcome=...}`, `perimeter_ingest_batch_seconds`, `perimeter_ingest_failures_total`,
`http_server_requests_seconds`, `hikaricp_connections_*`). Running totals: `GET /api/v1/stats`.

## Slow ingest

1. Rate and failures: each backend logs `ingest summary: N lines/s, R rejected lines, F failed batches` every
   10 s while lines arrive. Compare the two instances; `lb` logs show `durationSec` and the `upstream` used.
2. Is one instance carrying everything? `C ps`. If one backend is down the other takes all the traffic.
3. Is the database the limit? `PSQL "SELECT pid, state, wait_event_type, wait_event, now() - xact_start AS age,
   left(query, 80) FROM pg_stat_activity WHERE datname = 'perimeter' AND state <> 'idle' ORDER BY age DESC"`.
   Many rows waiting on `Lock`: see "A claim that hangs". Waiting on `IO` or `WALWrite`: the disk is the limit.
4. Pool exhausted? `hikaricp_connections_pending` above 0 for long, or log lines `Connection is not available`.
   Raise `DB_POOL_SIZE` (default 10 per instance; the database accepts 60 connections).
5. Bloat on the hot table? `PSQL "SELECT n_tup_upd, n_tup_hot_upd, n_dead_tup, last_autovacuum FROM
   pg_stat_user_tables WHERE relname = 'asset_position'"`. `n_tup_hot_upd` should stay close to `n_tup_upd`.
6. A flood of rejections is not slow ingest: `GET /api/v1/rejections` (supervisor) shows what was refused and why.

## The console stops updating

1. The badge in the console says `Reconnecting` or `Offline`: the browser lost the stream. Check `lb` and
   backends with `C ps`; the console reconnects and reloads its state by itself.
2. The badge says `Live` but nothing moves: is anything arriving? `GET /api/v1/stats` twice; `accepted` must grow.
3. Stream path: `C logs --since 5m lb | grep /api/v1/stream` (one long request per open console; status 200).
4. Change listener: each backend logs `Change listener connected` at start and
   `Change listener lost its database connection` when it drops; it reconnects every second and tells the
   consoles to reload. Each backend holds one `LISTEN` session:
   `PSQL "SELECT pid, state, query FROM pg_stat_activity WHERE query LIKE 'LISTEN%'"` must return two rows.
5. Still stuck on one instance: restart it, `C restart backend-2`. The other instance keeps serving.

## A claim that hangs

A claim takes a row lock on one alert for a few milliseconds. If it waits, something holds that lock.

1. Who waits on whom: `PSQL "SELECT a.pid, a.wait_event, now() - a.query_start AS waiting,
   pg_blocking_pids(a.pid) AS blocked_by, left(a.query, 80) FROM pg_stat_activity a
   WHERE a.wait_event_type = 'Lock'"`.
2. Look at the blocker: `PSQL "SELECT pid, state, now() - xact_start AS age, application_name, left(query, 120)
   FROM pg_stat_activity WHERE pid = <blocked_by>"`. `idle in transaction` for more than a few seconds is a
   stuck session (a manual `psql`, a migration step waiting, a backend in trouble).
3. If the blocker is a maintenance session, finish or cancel it: `PSQL "SELECT pg_cancel_backend(<pid>)"`,
   then `pg_terminate_backend(<pid>)` if it does not stop. Nothing is lost: the transaction rolls back and the
   alert and its audit trail stay consistent.
4. If the request never reached a backend: find its `X-Request-Id` in `C logs lb`; status `502`/`504` there
   points at the backend named in `upstream`.
5. The operator can retry at any time: a repeated claim by the owner answers 200 and changes nothing.
