#!/usr/bin/env bash
# Fills the OAuth secrets that .env lacks with random values. Prints only their names.
set -euo pipefail
cd "$(dirname "$0")/../.."
for name in CLI_CLIENT_SECRET WATCHER_CLIENT_SECRET ASSISTANT_CLIENT_SECRET AUTH_USER_PASSWORD; do
  grep -q "^$name=." .env && continue
  value=$(openssl rand -hex 24)
  rest=$(grep -v "^$name=" .env || true)
  printf '%s\n%s=%s\n' "$rest" "$name" "$value" > .env
  echo "Generated $name in .env"
done
