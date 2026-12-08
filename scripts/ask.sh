#!/usr/bin/env bash
# Asks the assistant a question and streams the answer.
# Usage: ./scripts/ask.sh "What is a pregão eletrônico?"
#        ./scripts/ask.sh --json "Which law governs public procurement in Brazil?"
set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:8080}"

if [ "${1:-}" = "--json" ]; then
  shift
  endpoint="answer"
else
  endpoint="chat"
fi

question="${*:?Usage: ./scripts/ask.sh [--json] \"your question\"}"

if [ "$endpoint" = "chat" ]; then
  curl -sN -G "$BASE_URL/chat" --data-urlencode "q=$question" | sed -u 's/^data://' | tr -d '\n'
  echo
else
  curl -s -G "$BASE_URL/answer" --data-urlencode "q=$question"
  echo
fi
