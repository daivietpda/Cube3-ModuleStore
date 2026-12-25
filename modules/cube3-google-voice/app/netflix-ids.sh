#!/usr/bin/env bash
# Fetches app/assets/netflix.csv, the IMDb and Netflix numbers of films in Wikidata (CC0).
# Run it before a release. Wikidata allows few requests: when it refuses, wait as long as it says.
set -euo pipefail
cd "$(dirname "$0")"
QUERY='SELECT ?i ?n WHERE { ?w wdt:P1874 ?n; wdt:P345 ?i. FILTER(STRSTARTS(?i,"tt")) }'
NEW=$(mktemp); trap 'rm -f "$NEW"' EXIT
curl -fsS --compressed --max-time 60 -G https://query.wikidata.org/sparql -H 'Accept: text/csv' \
  -H 'User-Agent: VoiceSearchRow/1.0 (Android TV)' --data-urlencode "query=$QUERY" | tr -d '\r' > "$NEW"
N=$(grep -cE '^tt[0-9]+,[0-9]+$' "$NEW" || true)
[ "$N" -gt 5000 ] || { echo "Only $N films, keeping the old table" >&2; exit 1; }
mkdir -p assets
grep -E '^tt[0-9]+,[0-9]+$' "$NEW" | sort -u > assets/netflix.csv
echo "$N films"
