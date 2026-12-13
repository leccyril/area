#!/usr/bin/env bash
# Empties every table the feed fills, so a replay or a performance run starts from zero.
# The zones and the schema history stay. Run it between two runs; the backends can keep running.
# The console keeps the positions it already received: reload the page afterwards.
#   scripts/reset-data.sh          asks for confirmation
#   scripts/reset-data.sh --yes    no question, for scripted runs
set -euo pipefail

COMPOSE=(docker compose -f "$(cd "$(dirname "$0")/.." && pwd)/deploy/compose.yaml")
PSQL=("${COMPOSE[@]}" exec -T db psql -v ON_ERROR_STOP=1 -U area_owner -d area)

if [ "${1:-}" != "--yes" ]; then
    read -r -p "Delete every report, position, alert, audit entry, rejection and counter? [y/N] " answer
    [ "${answer}" = "y" ] || { echo "nothing deleted"; exit 0; }
fi

# The audit trail refuses TRUNCATE through a trigger; only this script and the tests switch it off.
"${PSQL[@]}" <<'SQL'
BEGIN;
ALTER TABLE alert_audit DISABLE TRIGGER alert_audit_append_only;
TRUNCATE alert_audit, alert, asset_position, asset, report, rejected_line, ingest_counter RESTART IDENTITY;
ALTER TABLE alert_audit ENABLE TRIGGER alert_audit_append_only;
COMMIT;
SELECT (SELECT count(*) FROM report) AS reports, (SELECT count(*) FROM asset) AS assets,
       (SELECT count(*) FROM alert) AS alerts, (SELECT count(*) FROM zone) AS zones;
SQL
