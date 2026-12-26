#!/usr/bin/env bash
# One A2A task for the contract watcher: watch.sh AGENCY [FROM TO]. The token goes to
# curl on stdin, so it does not appear in the process list.
set -euo pipefail
cd "$(dirname "$0")/../.."
agency=$(printf '%s' "$1" | sed 's/\\/\\\\/g; s/"/\\"/g')
data="\"agency\":\"$agency\""
[ -z "${2:-}" ] || data="$data,\"from\":\"$2\""
[ -z "${3:-}" ] || data="$data,\"to\":\"$3\""
token=$(TOKEN_SCOPE=watcher.review ops/scripts/token.sh)
body="{\"jsonrpc\":\"2.0\",\"id\":\"1\",\"method\":\"SendMessage\",\"params\":{\"message\":{\"role\":\"ROLE_USER\",\"messageId\":\"$(date +%s)-$$\",\"parts\":[{\"data\":{$data}}]}}}"
printf 'header = "Authorization: Bearer %s"\n' "$token" |
  curl -s -K - "${WATCHER_URL:-http://localhost:8090}/" -H 'Content-Type: application/json' -H 'A2A-Version: 1.0' \
    --data "$body"
echo
