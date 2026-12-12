#!/usr/bin/env bash
# Gallery snapshot worlds: a production-like Fabric 1.21.1 server (RealTerra + C2ME + Streams Reflowing + Fabric API +
# Chunky, the owner's setup) that pregenerates, for one seed,
#   1. a 1,000 x 1,000 square centred on the nearest occurrence of every RealTerra biome (/locate biome), and
#   2. a 4,000 x 4,000 square around world spawn.
# The finished world is left in $OUT/world for the client screenshot tool (tools/snapshot_client.sh).
# usage: tools/snapshot_world.sh <seed> [out-dir=/home/user/snap/<seed>] [spawn-radius=2000] [biome-radius=500]
#   env JAR=path      the RealTerra jar to run (default build/libs)
#   env AREAS=tsv     biome areas to generate (lines of biomes.tsv from an earlier run: no /locate), for before/after
#   env SPAWN=0       skip the spawn square
set -uo pipefail
SEED=$1; OUT=${2:-/home/user/snap/$SEED}; SR=${3:-2000}; BR=${4:-500}
ROOT=$(cd "$(dirname "$0")/.." && pwd); J=/home/user/realbench/jars
ATTACH=0; [ -f "$OUT/server.pid" ] && kill -0 "$(cat "$OUT/server.pid")" 2>/dev/null && ATTACH=1
if [ $ATTACH = 0 ]; then # never overwrite jars a running server has open
mkdir -p "$OUT/mods"
cp $J/fabric-server-launch.jar "$OUT/"
cp $J/c2me.jar $J/chunky.jar $J/sr.jar $J/fabric-api.jar "$OUT/mods/"
cp "${JAR:-$(ls "$ROOT"/build/libs/realterra-*[0-9].jar)}" "$OUT/mods/realterra.jar"   # env JAR=... renders an older or newer build
cp ~/.gradle/caches/fabric-loom/1.21.1/minecraft-server.jar "$OUT/server.jar"
echo "eula=true" > "$OUT/eula.txt"
printf 'online-mode=false\nlevel-seed=%s\nview-distance=12\nsimulation-distance=8\nspawn-protection=0\nsync-chunk-writes=false\nspawn-monsters=false\n' "$SEED" > "$OUT/server.properties"
echo "serverJar=server.jar" > "$OUT/fabric-server-launcher.properties"
fi
cd "$OUT"
wait_for(){ until grep -q "$1" server.log; do sleep 2; kill -0 $PID 2>/dev/null || { echo "server died"; return 1; }; done; }
cmd(){ echo "$1" >&3; }
if [ $ATTACH = 1 ]; then
  # resume: attach to the server a previous run left running (its console fifo must still have a writer)
  PID=$(cat server.pid); exec 3>in.fifo; echo "attached to server $PID"
else
  rm -f in.fifo; mkfifo in.fifo; exec 3<>in.fifo
  java -Xmx${XMX:-8G} -jar fabric-server-launch.jar nogui < in.fifo > server.log 2>&1 &
  PID=$!; echo $PID > server.pid
fi
wait_for 'Done (' || exit 1
# 1. locate every biome (ids from the jar's biome folder); skipped when a previous run located them all
[ -n "${AREAS:-}" ] && [ ! -s biomes.tsv ] && cp "$AREAS" biomes.tsv
BIOMES=$(unzip -Z1 mods/realterra*.jar | sed -n 's#^data/realterra/worldgen/biome/\(.*\)\.json$#\1#p' | sort)
if [ -z "${AREAS:-}" ] && [ "$(wc -l < biomes.tsv 2>/dev/null || echo 0)" -ne "$(echo "$BIOMES" | wc -w)" ]; then
: > biomes.tsv
for b in $BIOMES; do
  n=$(grep -c -E "nearest realterra:$b |type \"realterra:$b\" within" server.log)
  cmd "locate biome realterra:$b"
  for i in $(seq 1 300); do
    [ "$(grep -c -E "nearest realterra:$b |type \"realterra:$b\" within" server.log)" -gt "$n" ] && break; sleep 1
  done
  line=$(grep -E "nearest realterra:$b |type \"realterra:$b\" within" server.log | tail -1)
  if [[ $line =~ \[(-?[0-9]+),\ [^,]*,\ (-?[0-9]+)\]\ \(([0-9]+)\ blocks ]]; then
    printf '%s\t%s\t%s\t%s\n' "$b" "${BASH_REMATCH[1]}" "${BASH_REMATCH[2]}" "${BASH_REMATCH[3]}" >> biomes.tsv
  else
    printf '%s\tNA\tNA\tNA\n' "$b" >> biomes.tsv
  fi
done
fi
cmd "chunky world minecraft:overworld"; cmd "chunky shape square"
touch pregen_times.txt
run_task(){ # center-x center-z radius; skips areas a previous run finished
  grep -q "^$1 $2 r$3 " pregen_times.txt && return 0
  local n; n=$(grep -c 'Task finished' server.log)
  if [ "$1" = spawn ]; then cmd "chunky spawn"; else cmd "chunky center $1 $2"; fi; cmd "chunky radius $3"; sleep 1; cmd "chunky start"; cmd "chunky confirm"
  local t0; t0=$(date +%s); sleep 20
  # Chunky does not always print "Task finished" (seen once on seed 12345), so also ask it every 30 s
  local idle; idle=$(grep -c 'No tasks running' server.log)
  while :; do
    [ "$(grep -c 'Task finished' server.log)" -gt "$n" ] && break
    [ "$(grep -c 'No tasks running' server.log)" -gt "$idle" ] && break
    cmd "chunky progress"; sleep 30; kill -0 $PID 2>/dev/null || { echo "server died"; exit 1; }
  done
  echo "$1 $2 r$3 $(( $(date +%s) - t0 ))s" >> pregen_times.txt
}
# 2. biome areas (the gallery needs these first), then 3. the spawn square
while IFS=$'\t' read -r b x z d; do [ "$x" = NA ] || run_task "$x" "$z" "$BR"; done < biomes.tsv
[ "${SPAWN:-1}" = 0 ] || run_task spawn 0 "$SR"
cmd "save-all flush"; sleep 10; cmd "stop"; while kill -0 $PID 2>/dev/null; do sleep 2; done; rm -f server.pid
echo "done $(date)" > DONE
