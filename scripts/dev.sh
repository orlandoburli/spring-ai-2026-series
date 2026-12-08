#!/usr/bin/env bash
# Local development: runs Ollama in Docker and the app on your machine with the
# Maven wrapper, so code changes only need a restart, not an image rebuild.
# Requires Java 25.
set -euo pipefail
cd "$(dirname "$0")/.."

[ -f .env ] || cp .env.example .env
# shellcheck disable=SC1091
set -a; . ./.env; set +a

echo "Starting Ollama and pulling ${OLLAMA_MODEL}..."
docker compose up -d ollama ollama-pull
docker compose wait ollama-pull >/dev/null

echo "Starting the app with the Maven wrapper..."
exec ./mvnw spring-boot:run
