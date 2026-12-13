# Runbook

Needs `docker` only. `C` is `docker compose -f perimeter/compose.yaml`; `PSQL` is
`C exec db psql -U perimeter_owner -d perimeter -c`.

First: `C ps` (all services up and healthy), then
`C logs --since 10m backend-1 backend-2 | grep -E '"level":"(WARN|ERROR)"'`. Every log line is JSON with a
`requestId`, also in the `lb` access log and in the `X-Request-Id` response header. Metrics:
`C exec backend-1 wget -qO- http://127.0.0.1:8081/actuator/prometheus`. Totals: `GET /api/v1/stats`.

## Slow ingest

1. Each backend logs `ingest summary: N lines/s, R rejected lines, F failed batches` every 10 s. Compare the
   two instances; `lb` logs show `durationSec` and the `upstream` used.
2. One instance down? `C ps`: the other then takes all the traffic.
3. Database the limit? `PSQL "SELECT pid, wait_event_type, wait_event, now() - xact_start AS age, left(query, 80)
   FROM pg_stat_activity WHERE state <> 'idle' ORDER BY age DESC"`. Many rows waiting on `Lock`: see "A claim
   that hangs". Waiting on `IO` or `WALWrite`: the disk is the limit.
4. Pool exhausted? `hikaricp_connections_pending` stays above 0, or logs say `Connection is not available`.
5. Bloat? `PSQL "SELECT n_tup_upd, n_tup_hot_upd, n_dead_tup FROM pg_stat_user_tables WHERE relname =
   'asset_position'"`: `n_tup_hot_upd` should stay close to `n_tup_upd`.

## The console stops updating

1. Badge `Reconnecting` or `Offline`: the browser lost the stream. Check `C ps`; the console reconnects alone.
2. Badge `Live` but nothing moves: is anything arriving? `GET /api/v1/stats` twice; `accepted` must grow.
3. Stream path: `C logs --since 5m lb | grep /api/v1/stream` (one long request per console, status 200).
4. Change listener: each backend holds one `LISTEN` session and logs when it loses it:
   `PSQL "SELECT pid, state, query FROM pg_stat_activity WHERE query LIKE 'LISTEN%'"` must return two rows.
5. Still stuck on one instance: `C restart backend-2`. The other instance keeps serving.

## A claim that hangs

A claim locks one alert row for a few milliseconds. If it waits, something holds that lock.

1. Who waits on whom: `PSQL "SELECT a.pid, a.wait_event, now() - a.query_start AS waiting,
   pg_blocking_pids(a.pid) AS blocked_by, left(a.query, 80) FROM pg_stat_activity a
   WHERE a.wait_event_type = 'Lock'"`.
2. Look at the blocker: `PSQL "SELECT pid, state, now() - xact_start AS age, left(query, 120) FROM
   pg_stat_activity WHERE pid = <blocked_by>"`. `idle in transaction` for more than a few seconds is a stuck
   session (a manual `psql`, a migration step, a backend in trouble).
3. Cancel it: `PSQL "SELECT pg_cancel_backend(<pid>)"`, then `pg_terminate_backend(<pid>)`. Nothing is lost:
   the transaction rolls back and the alert and its audit trail stay consistent. A repeated claim by the owner
   answers 200 and changes nothing, so the operator can retry at any time.
