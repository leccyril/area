# CLAUDE.md

Instructions given to the AI agent for this repository. It is a sanitised copy of my personal rules file
(employer-specific names and stack notes removed) plus the rules specific to this project.

## What this is

A position-feed backend, an operator map console and an offline delivery. Two backend instances share one
PostgreSQL database behind a load balancer. `schema.yaml` is the authority for request and response shapes.

## Commands

```bash
cd backend && mvn test                       # unit + integration tests (needs Docker and JDK 21)
cd console && npm ci && npm test && npm run build
cd deploy && VERSION=dev docker compose up -d # needs images perimeter-backend:dev and perimeter-console:dev
python3 tools/replay.py --speed max          # FEED_PASSWORD must be set
scripts/build-bundle.sh                      # offline bundle for v1.0.0 and v1.1.0
```

## Rules that must always hold

They hold with two instances on one database, and with a feed delivered at least once, in parallel and out of
order. Build for the rules, not for the supplied feed file. The README rule table names the mechanism and the
test for each one; keep it in step with the code.

- R1 exactly once: delivering a report again, at any time and on any connection, changes nothing. No second
  track point, no new alert, no move of the current position.
- R2 event-time order: the current position of an asset is its accepted report with the newest `observedAt`.
  A late report goes to the track only; it never moves the position and never raises an alert.
- R3 one active alert: for one asset and one zone, at most one alert is `OPEN` or `CLAIMED`.
- R4 one owner: an alert has at most one owner. Of several simultaneous claims, exactly one succeeds.
- R5 audit trail: every alert state change is written to the append-only audit trail in the same transaction.
  Both happen or neither. A repeated command that changes nothing adds no entry.
- R6 bad input is isolated: a bad line never blocks, delays or corrupts a good one, even in the same request.
  Every rejected line is counted and stays inspectable: what it was, why and when.

Report handling:

- Every delivered line ends as exactly one of accepted, duplicate or rejected. A rejection names the line and
  a code from the contract.
- Recorded timestamps are in the past and are never rewritten. An asset exists from its first accepted report.

Alert rule:

- An alert is raised when the current position moves from outside a `RESTRICTED` zone, or from no position,
  to inside it. Staying inside raises nothing. `ADVISORY` zones never raise alerts.
- Inside means within the outer boundary and not in a hole. Zones can have several parts and can overlap;
  each zone raises its own alert. Only reported positions count; no interpolation.
- Lifecycle: claim (`OPEN` to `CLAIMED`), release (back to `OPEN`, owner or supervisor), resolve (`CLAIMED` to
  `RESOLVED` with a note of 1 to 500 characters, owner or supervisor). Refusals use the contract codes.

## Delivery constraints

- The fixed endpoints of the contract are never changed; new endpoints may be added.
- The delivery is the offline bundle: every image for v1.0.0 and v1.1.0, built for `linux/amd64`, nothing
  built or pulled on the target. The target has Docker with Compose, `tar`, `gzip`, `cat` and `sha256sum` only.
- One command starts the database, two backend instances, the load balancer and the console; the API is on
  port 8080. No privileged container, host network, added capability, Docker socket or mount outside the
  bundle directory.
- v1.0.0 and v1.1.0 run together during an upgrade: every schema change is safe for both, takes no long
  table lock and can be rolled back after each step. `INSTALL.md` and `docs/CR-1.md` must stay in agreement.
- An extra component (cache, broker) needs a justification in the README and a place in the bundle.

## Architecture

```
backend/src/main/java/dev/perimeter/
  core/entity      domain records and the alert state machine (no framework types)
  core/usecase     application services; transaction boundaries live here
  core/port        interfaces the use cases depend on
  adapter/inbound  REST controllers, SSE stream, database change listener
  adapter/outbound JDBC stores, NOTIFY publisher
  infrastructure   configuration, security, migrate/backfill commands
```

- Controllers do no data access. Use cases own the transaction. No network call inside a transaction.
- Plain SQL through `JdbcTemplate`; no ORM. Schema changes only as new Flyway migrations
  (`backend/src/main/resources/db/migration`); an applied migration is never edited.
- A rule that can be a database constraint is a database constraint. Never protect a rule with an in-memory
  lock or cache: the other instance does not see it.
- Console: positions live outside React; React state is for alerts, selection, session and connection.

## Conventions

- English everywhere. No comments on methods; a comment only where the reason is not visible in the code.
- camelCase; constants in SCREAMING_SNAKE_CASE; no magic numbers or strings.
- Methods short (about 20 lines), at most 4 parameters, at most 2 levels of nesting, early returns.
- Errors are `application/problem+json` with a code from the contract. No stack trace, SQL or internal name in
  a response.
- UTC everywhere; ISO-8601 with milliseconds and `Z` in the API; `timestamptz` in the database.
- Every list endpoint is bounded and paged.
- Pinned dependency and image versions. No `latest`, no snapshot.
- TypeScript strict; no `any` without a written reason; no request to another host at runtime.
- Secrets and environment-specific values come from the environment or mounted files, never from the
  repository, an image or a log line.

## Tests

- Test method names: `should_<expected>_when_<condition>` (snake_case only there).
- Structure: given / when / then, separated by blank lines.
- Every rule R1 to R6 has a test that sends requests in parallel and fails when the rule is broken.
- Every controller has integration tests; every use case is covered.

## Git

- Small commits, `type(scope): what changed`, with the reason in the body. Never squash; never amend a
  pushed commit. Releases are tagged `v1.0.0` and `v1.1.0`.
- Do not push and do not create tags or releases without being asked.

## After changing Java code

Check before continuing: no secret or injection risk, layers respected, conventions above, no duplication.
Report any issue found instead of silently moving on.
