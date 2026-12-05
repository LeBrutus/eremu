#!/usr/bin/env bash
# Fresh-world headless check on a dedicated server.
# usage: tools/selftest.sh [seed] [radiusChunks] [maps] [centers]
#   e.g. tools/selftest.sh 12345 8 "32768:32,8192:8" "0,0;3000,-2000"
set -euo pipefail
cd "$(dirname "$0")/.."
SEED=${1:-12345}; R=${2:-8}; MAPS=${3:-32768:32,8192:8}; CENTERS=${4:-0,0}
D=run/selftest
rm -rf "$D/world"
mkdir -p "$D"
echo "eula=true" > "$D/eula.txt"
cat > "$D/server.properties" <<P
level-seed=$SEED
online-mode=false
spawn-protection=0
view-distance=6
simulation-distance=4
sync-chunk-writes=false
max-tick-time=-1
P
./gradlew --no-daemon -q runSelftest -PstRadius="$R" -PstMaps="$MAPS" -PstCenters="$CENTERS" 2>&1 | grep -v "Picked up" | tail -n 60
echo "---- report: $D/world/realterra-selftest/report.txt"
