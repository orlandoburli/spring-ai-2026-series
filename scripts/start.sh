#!/usr/bin/env bash
# Builds and starts the whole stack in Docker (Ollama, model download, app),
# then waits until the app accepts requests.
set -euo pipefail
cd "$(dirname "$0")/.."

[ -f .env ] || cp .env.example .env

echo "Starting Ollama, pulling the model and building the app (first run takes a few minutes)..."
docker compose up --build -d

echo -n "Waiting for the app on http://localhost:8080 "
for _ in $(seq 1 120); do
  if (exec 3<>/dev/tcp/localhost/8080) 2>/dev/null; then
    echo
    echo "Ready. Try: ./scripts/ask.sh \"What is a pregão eletrônico?\""
    exit 0
  fi
  echo -n "."
  sleep 5
done

echo
echo "The app did not start in time. Check the logs: docker compose logs app" >&2
exit 1
