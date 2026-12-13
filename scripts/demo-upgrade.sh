#!/usr/bin/env bash
# Rehearses CR-1 on a running v1.0.0: the six steps of docs/CR-1.md, one after the other.
# Run tools/probe.py in another terminal to count failed requests while it runs.
# "scripts/demo-upgrade.sh back" returns to v1.0.0 so the upgrade can be played again.
set -euo pipefail

COMPOSE=(docker compose -f "$(cd "$(dirname "$0")/.." && pwd)/deploy/compose.yaml")

step() {
    printf '\n== %s\n' "$1"
    shift
    "$@"
}

forward() {
    step "1. expand: nullable column and trigger (V4)" env VERSION=1.1.0 MIGRATE_TARGET=4 "${COMPOSE[@]}" run --rm migrate
    step "2. backend-1 to 1.1.0" env VERSION=1.1.0 "${COMPOSE[@]}" up -d --no-deps --wait backend-1
    step "3. backend-2 to 1.1.0" env VERSION=1.1.0 "${COMPOSE[@]}" up -d --no-deps --wait backend-2
    step "4. console to 1.1.0" env VERSION=1.1.0 "${COMPOSE[@]}" up -d --no-deps console
    step "5. backfill old rows" env VERSION=1.1.0 "${COMPOSE[@]}" run --rm migrate backfill
    step "6. contract: checks, validation, NOT NULL (V5 to V7)" env VERSION=1.1.0 "${COMPOSE[@]}" run --rm migrate
}

back() {
    for version in 7 6 5; do
        step "rollback V${version}" env VERSION=1.1.0 "${COMPOSE[@]}" run --rm migrate rollback "${version}"
    done
    step "backend-1 to 1.0.0" env VERSION=1.0.0 "${COMPOSE[@]}" up -d --no-deps --wait backend-1
    step "backend-2 to 1.0.0" env VERSION=1.0.0 "${COMPOSE[@]}" up -d --no-deps --wait backend-2
    step "console to 1.0.0" env VERSION=1.0.0 "${COMPOSE[@]}" up -d --no-deps console
    step "rollback V4" env VERSION=1.1.0 "${COMPOSE[@]}" run --rm migrate rollback 4
}

case "${1:-forward}" in
    forward) forward ;;
    back) back ;;
    *) echo "usage: $0 [forward|back]" >&2; exit 2 ;;
esac
