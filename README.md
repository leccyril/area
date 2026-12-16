# Area

A backend that ingests a live position feed and raises alerts when an asset enters a restricted zone, an
operator console with a live map, and an offline delivery that runs two backend instances behind a load
balancer.

- Installation of the offline bundle: [INSTALL.md](INSTALL.md)
- Change record for v1.1.0: [docs/CR-1.md](docs/CR-1.md)
- Runbook: [docs/RUNBOOK.md](docs/RUNBOOK.md)
- Contract: [schema.yaml](backend/src/main/resources/schema.yaml) (the `openapi.yaml` of the supplied pack, renamed;
  the response classes of the backend are generated from it at build time)

## Run

**Offline**, from the release files: follow [INSTALL.md](INSTALL.md).

**Online**, from a clean checkout (Docker with Compose; JDK 21, Maven and Node 24 only for the tests):

```sh
docker build --platform linux/amd64 -t area-backend:dev backend
docker build --platform linux/amd64 -t area-console:dev console
cp /path/to/users.json deploy/secrets/users.json
VERSION=dev docker compose -f deploy/compose.yaml up -d --wait
FEED_PASSWORD=... python3 tools/replay.py --speed max       # console on http://localhost:8080/
```

Tests: `cd backend && mvn test` (50 tests, needs Docker for PostgreSQL; report in
`backend/target/surefire-reports`) and `cd console && npm ci && npm test` (25 tests).
Bundle: `scripts/build-bundle.sh` builds both tags for linux/amd64 into `bundle/`.

## Architecture and data flow

![Topology](docs/diagrams/architecture.svg)

![Data flow](docs/diagrams/communication.svg)

The diagrams are editable: `docs/diagrams/*.excalidraw`.

The backend follows a ports-and-adapters layout: `core/entity` (domain classes mapped with Hibernate, alert state machine),
`core/usecase` (the use cases, transaction boundaries), `core/service` (parsing, zone catalogue), `core/port`,
`adapter/inbound` (REST, SSE),
`adapter/outbound` (adapters over Spring Data repositories, native queries for the rule statements, NOTIFY), `infrastructure` (security, configuration, migration commands).
The constants are grouped in `common/Constants`.

**A report, from request to browser.** `IngestController` reads the body and `NdjsonReader` judges each line
on its own, without the database. `IngestBatch` then runs one transaction per batch: insert the new
reports (`ON CONFLICT DO NOTHING`), lock the assets of the batch in id order, advance each current position
in delivery order, open alerts with their audit entry, store the rejected lines, add the counters, and
`pg_notify` the changed ids. After the commit PostgreSQL delivers the notification to the listener of both
instances; every 250 ms each instance reads the changed rows once and pushes them over SSE; the console keeps
positions in a plain map outside React and repaints the map source on a timer.

**A claim, from click to audit trail.** `POST /alerts/{id}/claim` reaches `AlertCommand`: `SELECT ...
FOR UPDATE` on the alert, `Alert.claim()` decides (new state, no change, or a refusal with its code), then
`UPDATE alert` and `INSERT alert_audit` in the same transaction, and a notification so every console sees
the new owner.

## Rules

| Rule | Mechanism | Test |
|---|---|---|
| R1 exactly once | `report.report_id` is the primary key; inserts use `ON CONFLICT DO NOTHING RETURNING`, and only returned rows go on to positions and alerts. A retry racing the original waits on the unique index, then sees a duplicate. | `ExactlyOnceIT` (same batch 12 times in parallel on two instances) |
| R2 event time | The batch takes a row lock per asset, then compares `(observedAt, reportId)` with the current position; the `UPDATE` repeats the comparison in SQL. Lines are applied in delivery order, never sorted, so a late line stays late. Ties on `observedAt` go to the greater `reportId`, so the result does not depend on arrival order. | `EventTimeOrderIT` (600 shuffled reports in 12 parallel batches) |
| R3 one active alert | Partial unique index on `(asset_id, zone_id) WHERE status IN ('OPEN','CLAIMED')`; alerts are inserted with `ON CONFLICT ... DO NOTHING`. | `OneActiveAlertIT` (16 parallel entries; direct SQL insert refused) |
| R4 one owner | `SELECT ... FOR UPDATE` on the alert, then the transition; a check constraint ties the owner columns to the status. | `OneOwnerIT` (20 operators claim at once on two instances: one 200, nineteen 409) |
| R5 audit trail | Audit insert in the same transaction as the change. `alert_audit` has a trigger that refuses update, delete and truncate, and the application role has no such grant. | `AuditTrailIT` (audit insert made to fail: the state change rolls back) |
| R6 bad input isolated | Each line is parsed alone into accepted or rejected; rejected lines go to `rejected_line` (code, detail, time, request id, first 2,000 characters) and are listed by `GET /api/v1/rejections`. | `BadInputIsolationIT`, `ReportLineParserTest` |

The parallel tests run two application instances against one database. To check that they fail when the
rule is broken, I removed each mechanism in turn in a scratch copy: the matching test class failed every time
(R1 3 of 3 tests, R2 3 of 4, R3 3 of 4, R4 1 of 2, R5 2 of 4, R6 3 of 4).

Isolation level is READ COMMITTED. It is enough because no decision is taken on a value read before the lock
or outside a unique index.

## Five decisions

1. **The database enforces the rules.** Unique indexes, check constraints and row locks, in one transaction
   per batch. Rejected: an in-memory lock or cache (the other instance does not see it), a distributed lock
   (a new component and a new failure mode), SERIALIZABLE (only adds retries here), and a queue with a
   single ordered worker (the response must already say accepted or duplicate, alerts would be late, and a
   late report would still be late).
2. **SSE fed by LISTEN/NOTIFY for live updates.** A notification is delivered at commit to both instances, so
   there is no polling window to get wrong, and no extra component. Rejected: WebSocket and RSocket (the flow
   is one-way; RSocket's backpressure and resume are real advantages, but server-side coalescing solves the
   rate and a reconnect has to reload state anyway, and it adds a browser library to ship offline), and a
   broker (one more thing for the site to operate).
3. **Plain PostgreSQL, no PostGIS, no cache.** Twelve zones are tested in Java with a ray-casting test;
   the viewport query scans 3,000 current rows in 3 ms. `asset_position` has no secondary index on purpose:
   with `fillfactor 50` its updates stay HOT (99.97 % measured), so the table does not bloat.
4. **WebGL map with positions outside React.** One GeoJSON source for 3,000 points, repainted on a timer.
   Rejected: one DOM marker per asset, and React state per position (1,500 renders a second).
5. **CR-1 as expand, backfill, contract.** Rejected: a generated column and `ADD COLUMN ... NOT NULL` with a
   volatile default (both rewrite 500 million rows under an exclusive lock), and one migration for the
   contract step (the exclusive lock would be held during validation).

Given a free choice I would use Java 25 and Spring Boot 4, which I use daily; the brief asks for Java 17 or 21
and Spring Boot 3, so this is Java 21 and Spring Boot 3.5.

## Data findings

Feed: 225,748 lines; 215,965 accepted, 8,920 duplicates, 863 rejected, 3,000 assets, 6,109 late reports,
253 alerts.

| Finding | Count | Decision |
|---|---|---|
| Truncated JSON, `"heartbeat"` strings, noise | 281 | `MALFORMED_JSON` |
| Required field absent, null or empty | 220 | `MISSING_FIELD` |
| Coordinates as `true`, `{}`, `[]`, `"N/A"`, or out of range | 222 | `INVALID_COORDINATE`. A numeric string such as `"35.1"` is refused too: the contract says number. |
| `observedAt` as epoch milliseconds, without zone, `dd/mm/yyyy`, `yesterday`, month 13 | 110 | `INVALID_TIMESTAMP` |
| `observedAt` with a `+04:00` offset | 9 | Accepted: it is a valid ISO-8601 instant. Stored and returned in UTC. |
| `assetId` with lower case, spaces, SQL, HTML, a path, 200 characters | 30 | `INVALID_FIELD`. Values are bound parameters everywhere. |
| A `reportId` of 100,000 characters | 1 | `INVALID_FIELD`; the stored copy of a rejected line is cut at 2,000 characters. |
| Invalid lines mostly name assets `AST-03001` to `AST-03040` | - | Those assets never exist: an asset is created only by an accepted report. |
| Same `reportId`, different position | 5 | Duplicate. The first stored report wins (R1). |
| Same asset, same `observedAt`, two reports | 3 | Tie broken by `reportId`, so the current position is the same on every run. |
| `observedAt` in 2031 | 3 | Accepted: valid under the rules. Consequence: the asset is frozen, its later reports (106) are late. Shown below under limitations. |
| `observedAt` in 1970 | 3 | Accepted as late reports. |
| Position `0,0` | 5 | Accepted: valid coordinates. The asset jumps there and back. |
| Unknown fields `altM`, `meta` | 144 | Ignored. |
| Optional field of the wrong type, heading `360.0`, speed `-1.0` | few | Not a reason to reject: an unusable optional value is stored as null, the others as sent. |
| `source` absent, null or `XYZ-9` | 217 | `UNKNOWN` source type in v1.1.0. |
| A NUL character in a stored string | 0 here | Refused (`INVALID_FIELD`), because PostgreSQL cannot store it and would fail the whole batch. |

Zones:

| Finding | Decision |
|---|---|
| Z-08 runs from 179.3 to -179.4: it crosses the antimeridian without being split. Read naively it is 358.7 degrees wide and raises 289 alerts instead of 4. | A ring wider than 180 degrees is shifted to 0..360 and points are tested there as well. The stored geometry stays as received. |
| Z-02 and Z-08 have clockwise outer rings (RFC 7946 asks for counter-clockwise). | The even-odd test does not depend on winding. |
| Z-03 has a hole, Z-06 has two parts, Z-04 and Z-05 overlap. | Handled as the brief states: hole excluded, any part counts, one alert per zone. |
| Z-11 is 3 km wide; fast assets fly over it between two reports. | No interpolation, as required. |
| No point of the feed lies exactly on a boundary. | Boundary points follow the ray-casting convention (lower and left edges inside). |

Geometry is planar in longitude and latitude, which matches how the zones are drawn.

## Evidence

Laptop: 16 cores, 30 GB, NVMe; the whole stack in Docker with the limits of the compose file.

**Ingest.** `python3 tools/replay.py --speed max` (4 connections, 250 lines per batch) on an empty database:
225,748 lines in 25.4 s, **8,886 lines per second** (median of three runs, 8,815 to 9,487; 7,550 right after
a cold start), no HTTP error, no retry. Totals after the run match an
independent count of the file made with a script: 215,965 / 8,920 / 863, 3,000 assets, 253 alerts. A second
replay of the same file: 0 accepted, 224,885 duplicates, positions and alerts unchanged. The bottleneck is
the per-batch transaction (index maintenance on `report` and the commit); the Java side is idle most of the
time.

**Viewport.** `python3 tools/measure_viewport.py` (8 connections, random viewports):

| Matching assets | Requests | p50 | p95 | p99 |
|---|---|---|---|---|
| 720 to 957 | 4,000 | 20.5 ms | **34.9 ms** | 41.4 ms |
| 1,000 (limit reached, `--width 12 --height 9`) | 2,000 | 20.7 ms | 37.1 ms | 44.4 ms |

```
Limit (actual time=1.871..2.069 rows=872)
  -> Sort  Sort Key: asset_id COLLATE "C"  Sort Method: quicksort  Memory: 149kB
       -> Seq Scan on asset_position (actual time=0.021..0.995 rows=872)
            Filter: lat BETWEEN 34 AND 39.5 AND lon BETWEEN 168 AND 175   Rows Removed by Filter: 2128
            Buffers: shared hit=110
Execution Time: 2.285 ms
```

A sequential scan is the right plan for 3,000 rows in 110 pages. After 204,594 position updates the table
is 880 kB and 204,593 of the updates were HOT. Most of the 35 ms is JSON serialisation of about 900 objects
and the proxy hop.

**Upgrade.** See the rehearsal in [docs/CR-1.md](docs/CR-1.md).

**Console.** Chrome on the same laptop, against the full stack installed from the bundle, with
`python3 tools/replay.py --speed 5` on an empty database (about 1,500 lines per second). The diagnostics
panel of the console counts main-thread tasks over 50 ms with `PerformanceObserver('longtask')` and shows
the update rate.

| Stream | Activity | Long tasks | Longest |
|---|---|---|---|
| 1,430 to 1,690 position updates/s, 3,000 assets | 40 s with zoom, pan and scrolling the alert list | 1 | **68 ms** |

One machine and one short run: a check, not a soak test.

Accessibility: every control is a native button, input, select or dialog with a visible focus ring; action
buttons carry full names ("Claim alert 5, asset AST-00879 in Golf Sector"); status and zone class are text,
not colour alone; errors use `role="alert"` and the connection badge `role="status"`; new alerts are
announced in batches so a burst does not flood a screen reader; the zones table gives the same information
as the map (zone, class, assets inside). Checked by tabbing through the alert list and by reading the
accessibility tree. Contrast was computed from the colour tokens: text is at least 5.7:1 on every surface;
the boundary of buttons and fields was 1.3:1 and is now 3.7:1 or more. Not done: a full keyboard-only
session, a screen reader run, a contrast check of the map layers.

## Building inside the air gap

The bundle is built outside. To build inside, the environment needs what the build fetches today:

- **A registry** (Harbor or the plain `registry` image) holding the pinned base images: Maven with JDK 21,
  the JRE, Node, nginx, PostgreSQL. Dockerfiles then use `FROM registry.internal/...` through a build
  argument; images are referenced by digest.
- **An artifact repository** (Nexus or Artifactory) with a Maven proxy and an npm proxy, filled outside and
  carried in. The list comes from the lock files: `package-lock.json` for npm, and for Maven the dependency
  tree of the build, plugins included (`mvn dependency:go-offline` misses some plugin dependencies, which I
  hit in this project). `settings.xml` with a mirror of `*`, `.npmrc` with the internal registry.
- **Import with verification**: checksums compared on both sides, a scan (Trivy with an offline database)
  and an SBOM per image before anything enters the repository.
- **Tests** need the PostgreSQL image for Testcontainers, taken from the internal registry
  (`TESTCONTAINERS_HUB_IMAGE_NAME_PREFIX`), and the reaper image or `TESTCONTAINERS_RYUK_DISABLED`.
- **Reproducibility**: `npm ci`, pinned versions everywhere, build timestamps fixed, so a build inside gives
  the image that was reviewed outside.

## MariaDB

What depends on PostgreSQL, and what I would do on MariaDB or MySQL:

- **Partial unique index (R3).** Not available. A generated column `active_key`, equal to
  `CONCAT(asset_id, '|', zone_id)` while the alert is open or claimed and NULL once resolved, with a unique
  index: NULLs do not collide, so the guarantee is the same.
- **`ON CONFLICT DO NOTHING RETURNING` (R1, R3).** `INSERT IGNORE` hides other errors, so I would use
  `INSERT ... ON DUPLICATE KEY UPDATE report_id = report_id` and read the row count per statement, or insert
  row by row inside the transaction. MariaDB has `RETURNING` on insert; MySQL does not.
- **`unnest` of arrays for batch statements.** Multi-row `VALUES` or JDBC batching instead.
- **LISTEN/NOTIFY.** No equivalent. Each instance would poll a `change_log` table written in the same
  transaction, by auto-increment id with a short overlap window, because ids can commit out of order.
- **Transactional DDL and online schema change (CR-1).** DDL commits implicitly, so each step is its own
  statement anyway; `ADD COLUMN` with `ALGORITHM=INSTANT`, the same trigger and backfill, then
  `MODIFY ... NOT NULL` with `ALGORITHM=INPLACE, LOCK=NONE` or gh-ost/pt-online-schema-change, since there is
  no `NOT VALID` / `VALIDATE`.
- **Locking.** InnoDB defaults to REPEATABLE READ with gap locks. I would set READ COMMITTED for these
  transactions and keep the same lock order (reports by id, assets by id) to stay free of deadlocks.
- **Types and details.** `timestamptz` becomes `DATETIME(3)` in UTC with the session time zone fixed;
  `text[]` for `inside_zones` becomes a child table or JSON; `COLLATE "C"` becomes a binary collation;
  the append-only trigger becomes `SIGNAL` in `BEFORE UPDATE/DELETE` triggers plus the same grants;
  `fillfactor` and HOT have no equivalent, InnoDB updates rows in place.

## Limitations and incomplete areas

- **A report from the future freezes its asset.** The three 2031 reports are valid under the rules, so they
  become the current position and everything after them is late. I kept the literal rule because rejecting
  them needs a rejection code the contract does not have and changes the counts. In production I would
  reject or quarantine a report more than a few minutes ahead of the server clock.
- **Which entries raise an alert depends on arrival order**, by definition of the alert rule: an entry
  delivered after a newer report is a late report and raises nothing.
- **Alert paging under concurrent inserts.** The cursor is the alert id. An alert whose transaction commits
  after a page was read, with a lower id than the cursor, would be skipped by that walk. The console is not
  affected (it also receives alerts on the stream).
- **Users are read at start-up** from the mounted file and kept in memory with bcrypt hashes. Changing a user
  needs a restart of both instances. There is no login throttling.
- **Tokens** are signed with one shared key and cannot be revoked before they expire (8 hours).
- **nginx has no active health check** in the open-source version. A request sent to a stopped instance is
  refused at once and retried on the other one; an instance that accepts connections but does not answer
  costs each request sent to it the read timeout.
- **One database** is a single point of failure; replication is out of scope.
- `report` is one table. At 500 million rows I would partition it by time.
- **Console checks done by test only**: the `resync` event and the 25-second silence watchdog are covered by
  `connection.test.ts`, not provoked in a browser. Sign-in, claim, resolve, a lost claim race, release by a
  supervisor and reconnection were exercised in a browser.
- **Tag v1.0.0 carries the first load balancer file**, which could answer 502 for a second during a rolling
  restart. The bundle ships the v1.1.0 deployment files for both versions, so an installed v1.0.0 has the fix.
- The map has no basemap: the environment has no tile source, so zones and assets are drawn on a plain
  background with a coordinate readout.
- Not done: Kubernetes manifests, CI pipeline, clustering of assets at low zoom.

## Effort

Leclerc cyril: around 10 hours (3 saturdays, 4 sundays, 2 wednesday), More on redesign and testing.

## AI-assisted development

**Tool.** Claude Code (Anthropic, model Claude Fable 5.2) in a terminal, with the rules file
[CLAUDE.md](CLAUDE.md), which is a sanitised copy of my personal one. Commits written with the agent carry a
`Co-Authored-By` trailer.

**How.** I gave the agent the brief and the pack and had it analyse the feed and the zones with scripts
before any code. I set the constraints (ports-and-adapters layout, PostgreSQL, Docker, rules enforced in the
database, one instance replaced at a time with a rollback script per step) and challenged the design: I asked
for RSocket, Java 25 and Spring Boot 4, and for a queue with an ordered worker, and kept the simpler options
after comparing them (see the decisions above). The agent wrote most of the code, tests and documents; I
reviewed them, ran the system and the measurements, and I own every line.

**Cases where the output was wrong or not good enough.**

1. *Missing grant, rule R2 broken at run time.* The generated grants gave the application role `SELECT` and
   `INSERT` on `asset`, but the ingestion locks asset rows with `SELECT ... FOR UPDATE`, which needs `UPDATE`.
   Every batch failed with a 500. Noticed on the first end-to-end test; the grant was added.
2. *A green build that ran no integration test.* The integration tests were named `*IT`, which `mvn test`
   does not run by default: the build passed without running them. Noticed when reading the test report;
   Surefire now includes `*IT`.
3. *Errors outside the contract.* With Spring's problem-details support switched on, an unknown route was
   answered by the framework without the `code` member. Noticed by the contract test; the support is switched
   off and a fallback error controller was added.
4. *An offline build that could not work.* The generated Dockerfile ran `mvn dependency:go-offline` and then
   `mvn -o package`. The offline step failed: `go-offline` does not fetch everything the plugins need.
   Noticed on the first image build; the `-o` was removed, and the point is in the air-gap note above.
5. *A test that could not fail.* To check the R5 test I broke the code by swallowing the audit error; the
   test still passed, because PostgreSQL aborts the transaction after any error. The check was redone by
   removing the audit write, which the test catches.
6. *A measurement artefact reported as a failure.* The first upgrade rehearsal counted one failed request: a
   404 from the probe reading an asset before writing it. The probe was fixed rather than the number ignored.
7. *A rolling upgrade that passed by luck.* The generated load balancer configuration set an instance aside
   for 3 seconds after one refused connection. The first rehearsal showed no failed request. The same steps
   from the offline bundle returned twelve 502 responses: the second instance was stopped while the first,
   already healthy, was still set aside. Noticed because the replay tool reported HTTP errors; fixed with
   `max_fails=0` and checked by replacing both instances four times in a row under traffic.
8. *A test set-up that silently used the wrong database password.* The second application instance of the
   parallel tests was configured through `SpringApplicationBuilder.properties()`, which has the lowest
   precedence, so the value of the application configuration file won and the instance could not connect. Noticed because the
   two-instance tests failed at start-up; the values are now passed as command-line arguments.