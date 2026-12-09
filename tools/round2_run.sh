#!/usr/bin/env bash
# Round 2 evidence run: the same fixed seeds, coordinates, maps and benchmark for every batch.
# usage: tools/round2_run.sh <batch-dir-name> [seeds] [extra centers]
#   writes docs/round2/<batch>/<seed>/ (report, maps, renders) and docs/round2/<batch>/run.log
set -uo pipefail
cd "$(dirname "$0")/.."
B=$1; SEEDS=${2:-"12345 777 20261206"}; EXTRA=${3:-}
OUT=docs/round2/$B; mkdir -p "$OUT"
# fixed test coordinates (the same for every batch and seed)
FIXED="0,0;3000,-2000;-6000,4000;8000,8000;-12000,-9000;15000,-6000"
CENTERS="$FIXED${EXTRA:+;$EXTRA}"
{
echo "commit $(git rev-parse HEAD) $(git status --porcelain | wc -l) uncommitted files"
echo "java $(java -version 2>&1 | head -1); $(nproc) cores; $(free -g | awk '/Mem/{print $2}') GB RAM; heap -Xmx8G"
echo "mods: realterra $(grep mod_version gradle.properties), fabric $(grep fabric_version gradle.properties), streams reflowing $(grep streams_reflowing_version gradle.properties), no C2ME"
echo "config hash $(sha1sum config/realterra.json 2>/dev/null | cut -c1-12 || echo default)"
} > "$OUT/env.txt"
for S in $SEEDS; do
  echo "=== seed $S $(date -u +%H:%M)"
  BENCH=${BENCH:-5:3:4000} tools/selftest.sh "$S" "${R:-6}" "${MAPS:-60000:96}" "$CENTERS" > "$OUT/run_$S.log" 2>&1
  mkdir -p "$OUT/$S"
  W=run/selftest/world/realterra-selftest
  # Part B 1.11: features writing outside their chunk area, and any errors in the server log
  { echo "far-chunk setBlock: $(grep -c 'far chunk' "$OUT/run_$S.log")";
    echo "exceptions: $(grep -cE 'Exception|Caused by' "$OUT/run_$S.log")";
    echo "ERROR lines: $(grep -c '/ERROR\]' "$OUT/run_$S.log")";
    grep -E 'far chunk|Exception|/ERROR\]' "$OUT/run_$S.log" | sort | uniq -c | sort -rn | head -20; } > "$OUT/log_errors_$S.txt" 2>/dev/null
  cp "$W/report.txt" "$OUT/$S/report.txt" 2>/dev/null || echo "no report for $S"
  for f in "$W"/noise_*_biome*.png "$W"/noise_*_height.png "$W"/noise_*legend* "$W"/area_*_iso.png "$W"/area_*_top.png "$W"/area_*_section*.png "$W"/*.csv "$W"/rivers_*.png "$W"/bands_*.png "$W"/island_*.png "$W"/gallery_*.png; do
    [ -f "$f" ] && cp "$f" "$OUT/$S/"
  done
done
echo "=== done $(date -u +%H:%M)"
