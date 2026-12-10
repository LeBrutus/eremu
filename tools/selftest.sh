#!/usr/bin/env bash
# Fresh-world headless check on a dedicated server.
# usage: tools/selftest.sh [seed] [radiusChunks] [maps] [centers]
#   e.g. tools/selftest.sh 12345 8 "32768:32,8192:8" "0,0;3000,-2000"
#   env AREAMAP=SIZE:STEP also maps the terrain around every test area (e.g. AREAMAP=3072:6)
#   env GALLERY=true builds the tree, rock and log galleries at Y 330 over 0,0 and renders them (gallery_*.png)
#   env GROVEDEBUG=1 places Sagano paths, clearings and fords without bamboo (to see them in renders)
#   env BENCH=GRID:R:SPACING times GRIDxGRID areas of (2R+1)^2 chunks against a vanilla generator (e.g. BENCH=3:5:1600)
set -euo pipefail
cd "$(dirname "$0")/.."
SEED=${1:-12345}; R=${2:-8}; MAPS=${3:-32768:32,8192:8}; CENTERS=${4:-0,0}
D=run/selftest
rm -rf "$D/world"
mkdir -p "$D"
echo "eula=true" > "$D/eula.txt"
PORT=$(python3 -c "import socket; s=socket.socket(); s.bind(('', 0)); print(s.getsockname()[1])")
# a stale test server from an earlier run would hold the port: stop it, and use a free port anyway
pkill -9 -f "realterra.selftest=" 2>/dev/null || true
cat > "$D/server.properties" <<P
level-seed=$SEED
server-port=$PORT
online-mode=false
spawn-protection=0
view-distance=6
simulation-distance=4
sync-chunk-writes=false
max-tick-time=-1
P
./gradlew --no-daemon -q runSelftest -PstRadius="$R" -PstMaps="$MAPS" -PstCenters="$CENTERS" -PstAreaMap="${AREAMAP:-}" -PstGallery="${GALLERY:-false}" -PstBench="${BENCH:-}" ${JFR:+-PstJfr="$JFR"} ${GROVEDEBUG:+-PstGroveDebug=true} 2>&1 | grep -v "Picked up" | tail -n 60
echo "---- report: $D/world/realterra-selftest/report.txt"
