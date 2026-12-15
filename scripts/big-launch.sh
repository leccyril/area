#!/usr/bin/env bash
# Volume run: builds a large feed from the supplied one, empties the feed data, then sends the large feed
# with several replay processes in parallel, each on its own file. Asks for the settings first; Enter keeps
# the value shown in brackets. The password is read from FEED_PASSWORD when it is set, and is never passed
# on the command line. The generated files go to a temporary directory that is removed at the end.
#   scripts/big-launch.sh          asks before deleting
#   scripts/big-launch.sh --yes    deletes without the question
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"

ask() {
    local label="$1" fallback="$2" answer
    read -r -p "${label} [${fallback}]: " answer
    echo "${answer:-${fallback}}"
}

require_positive_integer() {
    [[ "$2" =~ ^[1-9][0-9]*$ ]] || { echo "$1 must be a positive number" >&2; exit 1; }
}

lines="$(ask "Lines to send in total" "5000000")"
processes="$(ask "Replay processes in parallel" "4")"
connections="$(ask "Connections per process" "8")"
batch_size="$(ask "Lines per request (1 to 1000)" "250")"
base_url="$(ask "Base URL" "http://localhost:8080")"

require_positive_integer "lines" "${lines}"
require_positive_integer "processes" "${processes}"
require_positive_integer "connections" "${connections}"
require_positive_integer "lines per request" "${batch_size}"

if [ -z "${FEED_PASSWORD:-}" ]; then
    read -r -s -p "Feed password: " FEED_PASSWORD
    echo
fi
[ -n "${FEED_PASSWORD}" ] || { echo "the feed password is empty" >&2; exit 1; }
export FEED_PASSWORD

if [ "${1:-}" != "--yes" ]; then
    read -r -p "Delete every report, position, alert, audit entry, rejection and counter? [y/N] " answer
    [ "${answer}" = "y" ] || { echo "nothing deleted, nothing sent"; exit 0; }
fi

work_dir="$(mktemp -d "${TMPDIR:-/tmp}/area-big-launch.XXXXXX")"
stop_and_clean() {
    # shellcheck disable=SC2046
    kill $(jobs -p) 2>/dev/null || true
    rm -rf "${work_dir}"
}
trap stop_and_clean EXIT

python3 "${ROOT}/tools/generate_feed.py" --lines "${lines}" --parts "${processes}" --out "${work_dir}/feed"

"${ROOT}/scripts/reset-data.sh" --yes

echo
echo "Data deleted. Refresh the console (${base_url}/): the map and the alert list must be empty."
if [ "${1:-}" != "--yes" ]; then
    read -r -p "Press Enter to start sending " _
fi

started="$(date +%s)"
pids=()
for part in $(seq 1 "${processes}"); do
    python3 -u "${ROOT}/tools/replay.py" \
        --base-url "${base_url}" \
        --file "${work_dir}/feed-${part}.ndjson.gz" \
        --speed max \
        --connections "${connections}" \
        --batch-size "${batch_size}" > >(sed -u "s/^/[${part}] /") 2>&1 &
    pids+=("$!")
done

failed=0
for pid in "${pids[@]}"; do
    wait "${pid}" || failed=$((failed + 1))
done

elapsed=$(( $(date +%s) - started ))
[ "${elapsed}" -gt 0 ] || elapsed=1
echo
echo "${lines} lines in ${elapsed} s, about $(( lines / elapsed )) lines per second over ${processes} processes"
if [ "${failed}" -gt 0 ]; then
    echo "${failed} replay process(es) ended with an error: read the lines above" >&2
    exit 1
fi
