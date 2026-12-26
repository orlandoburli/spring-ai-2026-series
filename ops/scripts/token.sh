#!/usr/bin/env bash
# Prints an access token for the "cli" client; TOKEN_SCOPE picks other scopes. The secret reaches curl on stdin, so it
# does not appear in the process list.
set -euo pipefail
cd "$(dirname "$0")/../.."
secret=${CLI_CLIENT_SECRET:-$(sed -n 's/^CLI_CLIENT_SECRET=//p' .env 2>/dev/null)}
[ -n "$secret" ] || { echo "CLI_CLIENT_SECRET is not set; run make start." >&2; exit 1; }
response=$(printf 'user = "cli:%s"\n' "$secret" | curl -s -K - "${AUTH_URL:-http://localhost:9000}/oauth2/token" \
  -d grant_type=client_credentials --data-urlencode "scope=${TOKEN_SCOPE:-procurement.read procurement.ask}")
token=$(printf '%s' "$response" | sed -n 's/.*"access_token":"\([^"]*\)".*/\1/p')
[ -n "$token" ] || { echo "No token from the authorization server: $response" >&2; exit 1; }
printf '%s\n' "$token"
