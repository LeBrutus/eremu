#!/usr/bin/env bash
# B10 real-world benchmark: a production Fabric 1.21.1 server with the owner's worldgen mods (C2ME 0.4.0-alpha.0.30,
# Streams Reflowing 2.17.5, Fabric API, Chunky), RealTerra vs the same server without RealTerra (vanilla terrain).
# usage: tools/realbench.sh <out-dir> <rt|van> <seed> [pregen-radius] [jump-x]
#   measures: (1) fill time of a 25x25-chunk square (render distance 12) around (jump-x, 0) on a fresh world, i.e. a
#   20,000-block teleport; (2) Chunky pregeneration rate (chunks/s) over a square of the given radius around 0,0.
# jars come from /home/user/realbench/jars (downloaded from Modrinth; see PROGRESS B10).
set -uo pipefail
OUT=$1; KIND=$2; SEED=$3; PR=${4:-512}; JX=${5:-20000}
ROOT=$(cd "$(dirname "$0")/.." && pwd); J=/home/user/realbench/jars
S=/home/user/realbench/srv_$KIND; rm -rf "$S"; mkdir -p "$S/mods" "$OUT"
cp $J/fabric-server-launch.jar $J/c2me.jar $J/chunky.jar $J/sr.jar $J/fabric-api.jar "$S/" 2>/dev/null
mv "$S"/{c2me,chunky,sr,fabric-api}.jar "$S/mods/"
cp ~/.gradle/caches/fabric-loom/1.21.1/minecraft-server.jar "$S/server.jar"
[ "$KIND" = rt ] && cp "$ROOT"/build/libs/realterra-*[0-9].jar "$S/mods/"
echo "eula=true" > "$S/eula.txt"
printf 'online-mode=false\nlevel-seed=%s\nview-distance=12\nsimulation-distance=8\nspawn-protection=0\nsync-chunk-writes=false\n' "$SEED" > "$S/server.properties"
echo "serverJar=server.jar" > "$S/fabric-server-launcher.properties"
cd "$S"; mkfifo in.fifo; exec 3<>in.fifo
T0=$(date +%s.%N)
java -Xmx${XMX:-8G} ${JAVA_EXTRA:-} -Xlog:gc:file=gc.log ${JFR:+-XX:StartFlightRecording=filename=$JFR,settings=profile -XX:FlightRecorderOptions=stackdepth=1024} -jar fabric-server-launch.jar nogui < in.fifo > server.log 2>&1 &
PID=$!
wait_for(){ until grep -q "$1" server.log; do sleep 1; kill -0 $PID 2>/dev/null || { echo "server died"; return 1; }; done; }
wait_for 'Done (' || exit 1
T1=$(date +%s.%N)
cmd(){ echo "$1" >&3; }
cmd "chunky world minecraft:overworld"; cmd "chunky shape square"
cmd "chunky center $JX 0"; cmd "chunky radius 192"; cmd "chunky confirm"; sleep 1
TA=$(date +%s.%N); cmd "chunky start"; cmd "chunky confirm"
wait_for 'Task finished' || exit 1; TB=$(date +%s.%N)
N1=$(grep -c 'Task finished' server.log)
cmd "chunky center 0 0"; cmd "chunky radius $PR"; sleep 1
TC=$(date +%s.%N); cmd "chunky start"; cmd "chunky confirm"
until [ "$(grep -c 'Task finished' server.log)" -gt "$N1" ]; do sleep 2; kill -0 $PID 2>/dev/null || { echo "server died"; exit 1; }; done
TD=$(date +%s.%N)
cmd "stop"; wait $PID
CH=$(( (2*PR/16+1)*(2*PR/16+1) ))
python3 - "$KIND" "$SEED" "$T0" "$T1" "$TA" "$TB" "$TC" "$TD" "$CH" "$PR" "$JX" > "$OUT/realbench_${KIND}_$SEED.txt" <<'PY'
import sys; k,s,t0,t1,ta,tb,tc,td,ch,pr,jx=sys.argv[1:]; t0,t1,ta,tb,tc,td=map(float,(t0,t1,ta,tb,tc,td))
print(f"kind {k} seed {s}")
print(f"startup to Done (spawn area): {t1-t0:.1f} s")
print(f"fill 25x25 chunks (render distance 12) after a {jx}-block jump: {tb-ta:.1f} s")
print(f"pregen square radius {pr} around 0,0 (~{ch} chunks): {td-tc:.1f} s, {int(ch)/(td-tc):.2f} chunks/s")
PY
python3 -c "
import re,sys
m=[float(x) for x in re.findall(r'->(\d+)M', open('gc.log').read())]
print('heap after GC: max %d MB, last %d MB (-Xmx ${XMX:-8G})' % (max(m), m[-1]) if m else 'no gc log')" >> "$OUT/realbench_${KIND}_$SEED.txt"
grep -E "Task finished|DelegateNode|Can't keep up|SR-D0055|SR-NETHASH|SR-D0056|Exception" server.log | head -120 > "$OUT/realbench_${KIND}_$SEED.log.txt"
cp server.log "$OUT/server_${KIND}_$SEED.log"
cat "$OUT/realbench_${KIND}_$SEED.txt"
