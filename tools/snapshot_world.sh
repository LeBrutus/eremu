#!/usr/bin/env bash
# Gallery snapshot worlds: a production-like Fabric 1.21.1 server (RealTerra + C2ME + Streams Reflowing + Fabric API +
# Chunky, the owner's setup) that pregenerates, for one seed,
#   1. a 1,000 x 1,000 square centred on the nearest occurrence of every RealTerra biome (/locate biome), and
#   2. a 4,000 x 4,000 square around world spawn.
# The finished world is left in $OUT/world for the client screenshot tool (tools/snapshot_client.sh).
# usage: tools/snapshot_world.sh <seed> [out-dir=/home/user/snap/<seed>] [spawn-radius=2000] [biome-radius=500]
set -uo pipefail
SEED=$1; OUT=${2:-/home/user/snap/$SEED}; SR=${3:-2000}; BR=${4:-500}
ROOT=$(cd "$(dirname "$0")/.." && pwd); J=/home/user/realbench/jars
mkdir -p "$OUT/mods"
cp $J/fabric-server-launch.jar "$OUT/"
cp $J/c2me.jar $J/chunky.jar $J/sr.jar $J/fabric-api.jar "$OUT/mods/"
cp "$ROOT"/build/libs/realterra-*[0-9].jar "$OUT/mods/"
cp ~/.gradle/caches/fabric-loom/1.21.1/minecraft-server.jar "$OUT/server.jar"
echo "eula=true" > "$OUT/eula.txt"
printf 'online-mode=false\nlevel-seed=%s\nview-distance=12\nsimulation-distance=8\nspawn-protection=0\nsync-chunk-writes=false\nspawn-monsters=false\n' "$SEED" > "$OUT/server.properties"
echo "serverJar=server.jar" > "$OUT/fabric-server-launcher.properties"
cd "$OUT"; rm -f in.fifo; mkfifo in.fifo; exec 3<>in.fifo
java -Xmx${XMX:-8G} -jar fabric-server-launch.jar nogui < in.fifo > server.log 2>&1 &
PID=$!
wait_for(){ until grep -q "$1" server.log; do sleep 2; kill -0 $PID 2>/dev/null || { echo "server died"; return 1; }; done; }
cmd(){ echo "$1" >&3; }
wait_for 'Done (' || exit 1
# 1. locate every biome (ids from the jar's biome folder)
BIOMES=$(unzip -Z1 mods/realterra-*.jar | sed -n 's#^data/realterra/worldgen/biome/\(.*\)\.json$#\1#p' | sort)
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
cmd "chunky world minecraft:overworld"; cmd "chunky shape square"
run_task(){ # center-x center-z radius
  local n; n=$(grep -c 'Task finished' server.log)
  if [ "$1" = spawn ]; then cmd "chunky spawn"; else cmd "chunky center $1 $2"; fi; cmd "chunky radius $3"; sleep 1; cmd "chunky start"; cmd "chunky confirm"
  local t0; t0=$(date +%s)
  until [ "$(grep -c 'Task finished' server.log)" -gt "$n" ]; do sleep 5; kill -0 $PID 2>/dev/null || { echo "server died"; exit 1; }; done
  echo "$1 $2 r$3 $(( $(date +%s) - t0 ))s" >> pregen_times.txt
}
# 2. biome areas (the gallery needs these first), then 3. the spawn square
while IFS=$'\t' read -r b x z d; do [ "$x" = NA ] || run_task "$x" "$z" "$BR"; done < biomes.tsv
run_task spawn 0 "$SR"
cmd "save-all flush"; sleep 10; cmd "stop"; wait $PID
echo "done $(date)" > DONE
