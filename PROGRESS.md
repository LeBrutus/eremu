# RealTerra Round 2 — progress

Spec: `docs/round2/RealTerra Master Spec v3.md` (the only spec). Batch order from A9:
baseline → climate/caves → drainage/coast → islands → slabs/compatibility → templates → shared geology/erosion/detail →
biome bands → plants → full regression.

Status words: **DONE** (built and the automated gate passed), **FAILED** (built, gate fails; evidence kept),
**BLOCKED** (cannot be done here; reason given), **UNVERIFIED** (built, no automated gate possible here: needs the
owner's eyes or a tool not available), **TODO** (not started).

Visual approval is pending for everything: all pictures are headless renders (`IsoRender`, no lighting, no foliage
tint fidelity, no client). No in-game screenshots exist.

## Evidence layout

`tools/round2_run.sh <batch>` runs the same headless self test on the 3 fixed seeds (12345, 777, 20261206) at the
same 6 fixed coordinates (0,0; 3000,-2000; -6000,4000; 8000,8000; -12000,-9000; 15000,-6000), with 60,000 x 60,000
maps (96 blocks per pixel) and a 3x3 benchmark against the vanilla generator. Output: `docs/round2/<batch>/<seed>/`
(report.txt, maps, iso/top/section renders), `env.txt` (commit, Java, cores, mods), `run_<seed>.log`.

Environment: 4 cores, 15 GB RAM, Java 21, heap 8 GB, Fabric API and Streams Reflowing (from the build), no C2ME
(not available in this environment).

## Batches

| Batch | Branch | Status |
| --- | --- | --- |
| B0 baseline | `claude/round2-b0-baseline` | in progress |
| B1 climate, biome definition, caves | `claude/round2-b1-climate` | in progress |
| B2 drainage, rivers, lakes, canyons, coast | | TODO |
| B3 islands | | TODO |
| B4 slabs, fallen leaves, brine pools, carry-over checks | | TODO |
| B5 templates | | TODO |
| B6 shared geology, erosion filter, data maps, gradients, contours | | TODO |
| B7 biome bands | | TODO |
| B8 plants | | TODO |
| B9 full regression | | TODO |

## Decisions recorded (provisional, spec A says record them here)

## Log
