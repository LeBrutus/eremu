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
| B0 baseline | `claude/round2-b0-baseline` | DONE |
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

- **Climate scale vs. band crossings (B1).** Part B 1.1 asks for both broad climate zones (bands of 10-25 km) and 25 km
  transects crossing 3+ bands. These pull against each other: wider bands mean fewer crossings. Chosen: a folded
  climate field (wavelength 60 km, scale 22) giving ~6.6 km between band changes, ~73% of transects crossing 3+
  bands. Owner can widen bands (`climate_scale` in `tools/biome_cells.py`) at the cost of fewer crossings.
- **Arid vs. tropical (B1).** The hot band is split by a separate humidity field (wavelength 22 km); tropical where it
  is above 0.12.
- **Transition biomes are strips (B1).** Scandinavian taiga (polar|cold), Sahel scrub (arid|tropical), Patagonian
  forest (Andes|cold lowland) and Kimberley scrubland (Australian|other arid) appear as strips of `transition_width`
  420 blocks along borders between the named biomes, not as cells of their own.
- **Rare biomes are low-weight full cells (B1).** Weight 0.45 instead of a separate fine grid of small cells, so they
  keep the 2-4 km cell size. Every rare biome was present on the 60 km maps of all 3 seeds (see B1 evidence).
- **Socotra stays a rare arid land biome until B3** (islands batch).
- **Continents (B1).** Continentalness noise first octave -12 (was -10) and shifted by -0.19: land ~40% of the map
  in separate continents. Without the shift land was ~68% and formed one supercontinent.
- **Cave sealing (B1).** Caves and noodle caves are solid above `surface - 12 - 36*steepness`; entrances stay open
  only on slopes with steepness > 0.4 (hillsides). The deep caverns are sealed under 72 blocks of rock, so they never
  open to the surface.
- **/locate (B1).** Searches cell sites in a spiral up to 40,000 blocks before falling back to vanilla's search.
- **No snow in arid nival zones (B1).** The arid band's high-altitude zone uses dry alpine rock instead of snow.
- **`CellLayout.last()`** (used by debug tools when no world is at hand) only answers when exactly one seed is loaded.

## Log
