#!/usr/bin/env bash
# Downloads contracts published on PNCP into ./data/pncp/contratos (one NDJSON file per day).
#
# Usage:
#   ./scripts/download-contracts.sh                          # last 7 days up to yesterday
#   ./scripts/download-contracts.sh 2026-11-01 2026-11-07    # a date range (inclusive)
#   ./scripts/download-contracts.sh 2026-11-01 2026-11-07 <14-digit CNPJ>   # one agency only
#
# Days already downloaded are skipped, so you can rerun the same range after an interruption.
# Add --local to run with the Maven wrapper instead of Docker (requires Java 25).
set -euo pipefail
cd "$(dirname "$0")/.."

mode=docker
args=()
for a in "$@"; do
  if [ "$a" = "--local" ]; then mode=local; else args+=("$a"); fi
done

export PNCP_FROM="${args[0]:-}"
export PNCP_TO="${args[1]:-}"
export PNCP_CNPJ_ORGAO="${args[2]:-}"

mkdir -p data/pncp

if [ "$mode" = "local" ]; then
  export PNCP_OUTPUT_DIR="./data/pncp"
  exec ./mvnw -q spring-boot:run -Dspring-boot.run.profiles=worker
else
  export HOST_UID HOST_GID
  HOST_UID="$(id -u)"
  HOST_GID="$(id -g)"
  docker compose --profile worker run --rm --build worker
fi

echo "Files in data/pncp/contratos:"
ls -1 data/pncp/contratos | tail -n 10
