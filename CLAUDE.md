# CLAUDE.md

Instructions given to the AI agent for this repository. It is a sanitised copy of my personal rules file
(employer-specific names and stack notes removed) plus the rules specific to this project.

## What this is

A position-feed backend, an operator map console and an offline delivery. Two backend instances share one
PostgreSQL database behind a load balancer. `api/openapi.yaml` is the authority for request and response shapes.

## Commands

```bash
cd backend && mvn test                       # unit + integration tests (needs Docker and JDK 21)
cd console && npm ci && npm test && npm run build
cd deploy && VERSION=dev docker compose up -d # needs images perimeter-backend:dev and perimeter-console:dev
python3 tools/replay.py --speed max          # FEED_PASSWORD must be set
scripts/build-bundle.sh                      # offline bundle for v1.0.0 and v1.1.0
```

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
