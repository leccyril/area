# Change record CR-1: source type on every report (v1.1.0)

**Change.** `report.source_type` (`SATELLITE`, `GROUND`, `MOBILE`, `UNKNOWN`), derived from the prefix of
`source`, stored and mandatory for every row. Returned as `sourceType` by the track endpoint, with a filter.

**Assumptions.** `report` holds 500 million rows and is written all the time. Instances are upgraded one at a
time, so v1.0.0 and v1.1.0 write to the same table for a while. No downtime, no failed request, no long lock.

**Design.** Expand, backfill, contract. One SQL function, `report_source_type(source)`, is the only place the
rule is written: v1.1.0 calls it on insert, a trigger calls it for rows inserted by v1.0.0, the backfill
calls it for old rows, and reads fall back to it while a row is still null. v1.0.0 keeps working after
every step, including the last one, because the trigger runs before the NOT NULL check.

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

Every DDL migration sets `lock_timeout = 3s`. A DDL statement that waits behind a long transaction makes
every later writer wait behind it; with the timeout it gives up instead, nothing is applied, and the command
is run again. V5, V6 and V7 are separate migrations because a migration is one transaction: in a single one,
the exclusive lock of V5 would be held during the scan of V6.

No new index: the track is read through `(asset_id, observed_at, report_id)` and the filter is applied to the
rows of one asset.

## Verify and roll back

| After step | Verify | Roll back |
|---|---|---|
| 1 | `PSQL "SELECT version FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 1"` is `4`. `PSQL "SELECT count(*) FROM report WHERE received_at > now() - interval '1 minute' AND source_type IS NULL"` is `0`: v1.0.0 rows get the value from the trigger. | `VERSION=1.1.0 C run --rm migrate rollback 4` drops trigger, column and functions (catalogue only). |
| 2, 3 | `C ps`: the instance is `healthy` on `perimeter-backend:1.1.0`. `GET /health` is 200. Error lines: `C logs --since 2m backend-1 \| grep '"level":"ERROR"'` is empty. `GET /api/v1/assets/{id}/track` shows `sourceType`. | `VERSION=1.0.0 C up -d --no-deps --wait backend-1` (then `backend-2`). The schema stays: v1.0.0 runs on it. |
| 4 | The asset detail shows the source type. | `VERSION=1.0.0 C up -d --no-deps console` |
| 5 | The command prints `rowsStillNull: 0`. | Stop it at any time (Ctrl-C or `docker stop`): each batch is its own transaction, and a new run continues with the rows that are still null. Nothing to undo. |
| 6 | Schema version is `7`; `PSQL "\d report"` shows `source_type ... not null`. | In reverse order: `migrate rollback 7`, `rollback 6`, `rollback 5`. Each is a catalogue change. |

Full return to v1.0.0: roll back 7, 6, 5, put both instances and the console back on 1.0.0, then roll back 4.
The rollback command refuses a version that is not the latest applied one. It exists only for the migrations
of this change; the released baseline (V1 to V3) is never rolled back or edited.

## What must be true before the final step (6)

- The backfill printed `rowsStillNull: 0`, and `PSQL "SELECT count(*) FROM report WHERE source_type IS NULL"`
  agrees. If a row is still null, V6 fails, nothing changes, and writes are not affected.
- Both instances have run v1.1.0 without errors for an agreed period. This is a judgement about the release,
  not a technical requirement: the trigger keeps v1.0.0 writers correct after step 6 as well.
- No long transaction is open: `PSQL "SELECT pid, now() - xact_start FROM pg_stat_activity WHERE xact_start <
  now() - interval '1 minute'"` is empty. Otherwise V5 or V7 would time out and have to be retried.

## Backfill at 500 million rows

- Measured on the laptop: 216,645 rows in 8.6 s including start-up, about 25,000 rows per second with the
  default settings, on a small table that fits in memory.
- At 500 million rows the table does not fit in memory and each update writes a new row version and WAL. I
  would plan for 5,000 to 10,000 rows per second: **14 to 28 hours**. The first hour gives the real rate; the
  command logs progress every 100,000 rows.
- Space: every updated row leaves a dead version until vacuum reclaims it. Because the backfill is slow and
  batched, autovacuum reclaims space behind it; plan for 30 to 50 % temporary growth of the table and check
  free disk before starting.

## Keeping the backfill away from live traffic

- Small transactions: 5,000 rows per batch (`BACKFILL_BATCH_SIZE`), committed one by one. Row locks last
  one batch, and the rows are old reports that the application never updates, so no writer waits on them.
- Duty cycle of at most 50 %: after each batch the command sleeps at least as long as the batch took, and at
  least `BACKFILL_MIN_PAUSE_MS` (100 ms). When the database slows down, the backfill slows down with it.
- One session, walking the primary key once; it never holds a snapshot longer than one batch, so it does not
  hold back vacuum.
- Watch while it runs: ingest rate in the backend logs (`ingest summary`), replication lag if there is a
  replica, `n_dead_tup` of `report`. To pause, stop the command; to slow down, raise `BACKFILL_MIN_PAUSE_MS`.

## Result of the rehearsal

Steps 1 to 6 on a loaded v1.0.0 (216,000 reports) with a replay at 600 lines per second and a probe sending
reads and writes: 24,596 probe requests and 240 replay batches, no failed request. Each instance was replaced
in about 12 seconds; the DDL steps took under 3 seconds each including start-up. The way back (rollback 7, 6,
5, instances to v1.0.0, rollback 4) under the same probe: 13,103 requests, none failed.

The same steps from the offline bundle first gave twelve 502 responses in one second: the load balancer had
set the first instance aside for 3 seconds after a refused connection, and the second instance was stopped
inside that window. The first rehearsal had passed on timing alone. The load balancer no longer sets an
instance aside (`max_fails=0`); with that, both instances were replaced four times in a row under 1,200
replay batches with **no failed request**.

## Later, in another release

Drop the trigger `report_source_type_for_old_writers` once a return to v1.0.0 is ruled out. It is kept now
because it is what makes rolling back the application possible at every step.
