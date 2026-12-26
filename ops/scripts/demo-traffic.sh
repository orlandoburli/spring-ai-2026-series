#!/usr/bin/env bash
# Asks the questions of the evaluation set over and over, to give the dashboards something to show.
# Usage: ops/scripts/demo-traffic.sh [minutes] [base url]
set -euo pipefail
cd "$(dirname "$0")/../.."
end=$((SECONDS + ${1:-5} * 60))
url=${2:-http://localhost:8080}

questions() {
  sed -n "s/^  question: '\(.*\)'$/\1/p; s/^  question: \"\(.*\)\"$/\1/p" src/test/resources/eval/cases.yaml | sed "s/''/'/g"
}

while ((SECONDS < end)); do
  while read -r question; do
    ((SECONDS < end)) || break
    curl -s -o /dev/null -H "Authorization: Bearer $(ops/scripts/token.sh)" -w "%{http_code} %{time_total}s  $question\n" --max-time 600 -G "$url/answer" \
      -H 'API-Version: 2' --data-urlencode "q=$question" || true
  done < <(questions)
done
