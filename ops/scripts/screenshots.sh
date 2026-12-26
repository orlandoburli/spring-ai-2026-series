#!/usr/bin/env bash
# Dashboard screenshots with a headless Chrome and an empty profile: 1600 wide, dark, kiosk; cost and trace are taller.
# Usage: ops/scripts/screenshots.sh [from] [to] [name ...]     (times as Grafana takes them)
set -euo pipefail
cd "$(dirname "$0")/../.."
chrome=${CHROME:-"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"}
grafana=${GRAFANA_URL:-http://localhost:3000}
from=${1:-now-30m} to=${2:-now}
shift $(($# > 2 ? 2 : $#))
out=docs/images/part-10
profile=$(mktemp -d)
trap 'rm -rf "$profile"' EXIT
mkdir -p "$out"

shot() {   # name, url, size
  "$chrome" --headless=new --disable-gpu --hide-scrollbars --user-data-dir="$profile" \
    --window-size="$3" --virtual-time-budget=30000 --screenshot="$out/$1.png" "$2" 2>/dev/null
  echo "$out/$1.png"
}

# The trace of TRACE_ID, or of the latest question that the watcher helped with.
trace() {
  docker compose exec -T postgres psql -U procurement -d procurement -Atc \
    "select trace_id from question_cost where trace_id is not null and not degraded and watcher_list_cost_usd > 0
     order by at desc limit 1"
}

for name in ${@:-cost trace}; do
  if [ "$name" = trace ]; then
    shot trace "$grafana/d/procurement-trace?theme=dark&kiosk&var-trace=${TRACE_ID:-$(trace)}" 1600,5300
    # The whole waterfall is very tall; keep the part with the hop to the watcher (macOS).
    sips --cropOffset 2160 1 -c 2600 1599 "$out/trace.png" >/dev/null
  else
    height=900
    [ "$name" = cost ] && height=1800
    shot "$name" "$grafana/d/procurement-$name?theme=dark&kiosk&from=$from&to=$to" "1600,$height"
  fi
done
