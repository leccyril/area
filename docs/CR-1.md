# Change record CR-1: source type on every report (v1.1.0)

**Change.** `report.source_type` (`SATELLITE`, `GROUND`, `MOBILE`, `UNKNOWN`), derived from the prefix of
`source`, stored and mandatory for every row. Returned as `sourceType` by the track endpoint, with a filter.

**Assumptions.** `report` holds 500 million rows and is written all the time. Instances are upgraded one at a
time, so both versions write to the same table for a while. No downtime, no failed request, no long lock.

**Design.** Expand, backfill, contract. One SQL function, `report_source_type(source)`, holds the rule:
v1.1.0 calls it on insert, a trigger calls it for rows inserted by v1.0.0, the backfill calls it for old
rows, and reads fall back to it while a row is still null. v1.0.0 keeps working after every step, including
the last one, because the trigger runs before the NOT NULL check.

`C` is `docker compose -f perimeter/compose.yaml`; `PSQL` is `C exec db psql -U perimeter_owner -d perimeter -c`.

## Steps

| # | Command | What it does | Lock on `report` |
|---|---|---|---|
| 1 | `VERSION=1.1.0 MIGRATE_TARGET=4 C run --rm migrate` | V4: function, nullable column, trigger for old writers | ACCESS EXCLUSIVE for a catalogue change only: milliseconds, no rewrite, no scan |
| 2 | `VERSION=1.1.0 C up -d --no-deps --wait backend-1` | Replace the first instance | none |
| 3 | `VERSION=1.1.0 C up -d --no-deps --wait backend-2` | Replace the second instance | none |
| 4 | `VERSION=1.1.0 C up -d --no-deps console` | New console (shows the source type) | none |
| 5 | `VERSION=1.1.0 C run --rm migrate backfill` | Fill old rows in batches of 5,000 | row locks on the batch only, for the length of one batch (tens of ms) |
| 6 | `VERSION=1.1.0 C run --rm migrate` | V5: two checks added `NOT VALID` | ACCESS EXCLUSIVE, milliseconds, no scan |
|   | (same command) | V6: `VALIDATE CONSTRAINT` | SHARE UPDATE EXCLUSIVE for the whole scan: reads and writes continue, other DDL waits |
|   | (same command) | V7: `SET NOT NULL`, drop the redundant check | ACCESS EXCLUSIVE, milliseconds: PostgreSQL 12+ reuses the validated check instead of scanning |

V4, V5 and V7 set `lock_timeout = 3s`: a DDL statement waiting behind a long transaction would make
every later writer wait behind it; with the timeout it gives up, nothing is applied, and the command is run
again. V5, V6 and V7 are separate because a migration is one transaction: in a single one the exclusive
lock of V5 would be held during the scan of V6. No new index: the filter applies to the rows of one asset.

## Verify and roll back

| After step | Verify | Roll back |
|---|---|---|
| 1 | `PSQL "SELECT version FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 1"` is `4`. `PSQL "SELECT count(*) FROM report WHERE received_at > now() - interval '1 minute' AND source_type IS NULL"` is `0`: v1.0.0 rows get the value from the trigger. | `VERSION=1.1.0 C run --rm migrate rollback 4` drops trigger, column and functions (catalogue only). |
| 2, 3 | `C ps`: the instance is `healthy` on `perimeter-backend:1.1.0`. `GET /health` is 200. Error lines: `C logs --since 2m backend-1 \| grep '"level":"ERROR"'` is empty. `GET /api/v1/assets/{id}/track` shows `sourceType`. | `VERSION=1.0.0 C up -d --no-deps --wait backend-1` (then `backend-2`). The schema stays: v1.0.0 runs on it. |
| 4 | The asset detail shows the source type. | `VERSION=1.0.0 C up -d --no-deps console` |
| 5 | The command prints `rowsStillNull: 0`. | Stop it at any time (Ctrl-C or `docker stop`): each batch is its own transaction, and a new run continues with the rows that are still null. Nothing to undo. |
| 6 | Schema version is `7`; `PSQL "\d report"` shows `source_type ... not null`. | In reverse order: `migrate rollback 7`, `rollback 6`, `rollback 5`. Each is a catalogue change. |

Full return to v1.0.0: roll back 7, 6, 5, put both instances and the console back on 1.0.0, then roll back 4.
The rollback command refuses a version that is not the latest applied one and covers only this change.

## What must be true before the final step (6)

- The backfill printed `rowsStillNull: 0`. If a row is still null, V6 fails, nothing changes, and writes are
  not affected.
- Both instances have run v1.1.0 without errors for an agreed period (a release judgement: the trigger
  keeps v1.0.0 writers correct after step 6 as well).
- No transaction older than a minute in `pg_stat_activity`; otherwise V5 or V7 time out and are run again.

## Backfill at 500 million rows

- Measured on the laptop: 216,645 rows in 8.6 s, about 25,000 rows per second, on a table that fits in memory.
- At 500 million rows the table does not fit in memory and each update writes a row version and WAL: I would
  plan for 5,000 to 10,000 rows per second, **14 to 28 hours**. The first hour gives the real rate.
- Space: each updated row leaves a dead version until autovacuum reclaims it; plan for 30 to 50 % growth.

## Keeping the backfill away from live traffic

- 5,000 rows per transaction (`BACKFILL_BATCH_SIZE`), on old rows the application never updates: no writer
  waits on their locks, and no snapshot outlives a batch, so vacuum is not held back.
- After each batch the command sleeps at least as long as the batch took (at least `BACKFILL_MIN_PAUSE_MS`,
  100 ms): when the database slows down, the backfill slows down with it. To pause, stop the command.

**Rehearsal.** Steps 1 to 6, the way back and steps 1 to 6 again (`scripts/demo-upgrade.sh`) on 216,000
reports under a replay of 600 lines per second: 1,440 batches, **no failed request**. A v1.0.0 instance also
ran on the final schema. The trigger is dropped in a later release.
