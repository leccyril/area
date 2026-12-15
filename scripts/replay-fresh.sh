#!/usr/bin/env bash
# Empties the feed data, then replays the feed file, asking for the replay settings first.
# Enter keeps the value shown in brackets. The password is read from FEED_PASSWORD when it is set,
# and is never passed on the command line.
#   scripts/replay-fresh.sh          asks before deleting
#   scripts/replay-fresh.sh --yes    deletes without the question
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"

ask() {
    local label="$1" fallback="$2" answer
    read -r -p "${label} [${fallback}]: " answer
    echo "${answer:-${fallback}}"
}

is_positive_integer() {
    [[ "$1" =~ ^[1-9][0-9]*$ ]]
}

speed="$(ask "Speed (1 = real time, 5, 10 ... or max)" "max")"
connections="$(ask "Connections" "4")"
batch_size="$(ask "Lines per request (1 to 1000)" "250")"
max_lines="$(ask "Lines to send (0 = whole file)" "0")"
base_url="$(ask "Base URL" "http://localhost:8080")"
feed_file="$(ask "Feed file" "${ROOT}/tools/feed.ndjson.gz")"

[ "${speed}" = "max" ] || is_positive_integer "${speed}" || { echo "speed must be a number or max" >&2; exit 1; }
is_positive_integer "${connections}" || { echo "connections must be a positive number" >&2; exit 1; }
is_positive_integer "${batch_size}" || { echo "lines per request must be a positive number" >&2; exit 1; }
[[ "${max_lines}" =~ ^[0-9]+$ ]] || { echo "lines to send must be a number" >&2; exit 1; }
[ -f "${feed_file}" ] || { echo "feed file not found: ${feed_file}" >&2; exit 1; }

if [ -z "${FEED_PASSWORD:-}" ]; then
    read -r -s -p "Feed password: " FEED_PASSWORD
    echo
fi
[ -n "${FEED_PASSWORD}" ] || { echo "the feed password is empty" >&2; exit 1; }
export FEED_PASSWORD

if [ "${1:-}" != "--yes" ]; then
    read -r -p "Delete every report, position, alert, audit entry, rejection and counter? [y/N] " answer
    [ "${answer}" = "y" ] || { echo "nothing deleted, nothing replayed"; exit 0; }
fi
"${ROOT}/scripts/reset-data.sh" --yes

echo
echo "Data deleted. Refresh the console (${base_url}/): the map and the alert list must be empty."
if [ "${1:-}" != "--yes" ]; then
    read -r -p "Press Enter to start the replay " _
fi

python3 "${ROOT}/tools/replay.py" \
    --base-url "${base_url}" \
    --file "${feed_file}" \
    --speed "${speed}" \
    --connections "${connections}" \
    --batch-size "${batch_size}" \
    --max-lines "${max_lines}"
