#!/usr/bin/env bash
# Gallery screenshots with the real Minecraft 1.21.1 client (Fabric, RealTerra + Streams Reflowing, no shaders; C2ME is server-side only, see STATUS.md,
# render distance 16) under Xvfb with Mesa llvmpipe software OpenGL. The camera is tools/snapshot (dev-only mod).
# usage: tools/snapshot_client.sh <world-dir> <views.tsv> <out-dir> [label]
#   world-dir: a pregenerated world from tools/snapshot_world.sh (e.g. /home/user/snap/12345/world). It is used in
#   place through a saves/ symlink, so the server that made it must not be running.
set -uo pipefail
WORLD=$(realpath "$1"); VIEWS=$(realpath "$2"); OUT=$(realpath -m "$3"); LABEL=${4:-}
ROOT=$(cd "$(dirname "$0")/.." && pwd); RUN=/home/user/snap/client_run
mkdir -p "$RUN/saves" "$RUN/mods" "$OUT"
rm -f "$RUN/mods/"*.jar
rm -f "$RUN"/mods/realterra*.jar; cp "${JAR:-$(ls "$ROOT"/build/libs/realterra-*[0-9].jar)}" "$RUN/mods/realterra.jar"; cp /home/user/realbench/jars/sr.jar "$RUN/mods/"
ln -sfn "$WORLD" "$RUN/saves/snap"
# options: no onboarding, no pause on focus loss, render distance 16, no music/sound
cat > "$RUN/options.txt" <<'E'
version:3955
onboardAccessibility:false
pauseOnLostFocus:false
renderDistance:16
simulationDistance:8
fov:0.0
guiScale:2
skipMultiplayerWarning:true
tutorialStep:none
joinedFirstServer:true
soundCategory_master:0.0
narrator:0
graphicsMode:1
ao:true
biomeBlendRadius:2
entityShadows:true
renderClouds:"false"
maxFps:260
enableVsync:false
E
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe LP_NUM_THREADS=${LP_NUM_THREADS:-4} MESA_GL_VERSION_OVERRIDE=4.5
cd "$ROOT/tools/snapshot"
xvfb-run -a -s "-screen 0 1600x900x24" ./gradlew runClient -q \
  -PrunDir="$RUN" -Pworld=snap -Pviews="$VIEWS" -Pout="$OUT" -Plabel="$LABEL" > "$OUT/client.log" 2>&1
echo "exit $?"; grep -c '\[snapshot\] saved' "$OUT/client.log"
