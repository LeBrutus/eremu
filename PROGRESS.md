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
| B1 climate, biome definition, caves | `claude/round2-b1-climate` | DONE, except cave gate FAILED on seed 777 |
| B2 drainage, rivers, lakes, canyons, coast | `claude/round2-b2-drainage` | IN PROGRESS (gate running) |
| B3 islands | | TODO |
| B4 slabs, fallen leaves, brine pools, carry-over checks | | TODO |
| B5 templates | | TODO |
| B6 shared geology, erosion filter, data maps, gradients, contours | | TODO |
| B7 biome bands | | TODO |
| B8 plants | | TODO |
| B9 full regression | | TODO |

## Decisions recorded (provisional, spec A says record them here)

- **Benchmark (B1).** The A9 perf gate compares p95 over 25 benchmark areas of 7x7 chunks, 4,000 blocks apart around
  (20000, 20000) (`BENCH=5:3:4000`, `tools/bench_stats.py`), not single chunks: the headless benchmark times whole
  areas. The first 3x3 benchmark was too small: one area costs 120-380 ms/chunk by terrain, and B1 moves the
  continents, so 9 fixed areas measured terrain mix more than code. Baseline re-measured the same way:
  `docs/round2/b0_baseline/bench25/`.
- **Cave-opening metric (B1).** Air with sky light at least 8 blocks below the lowest surface within 4 blocks, down
  64 blocks; per km^2 voxels, columns and 4-connected patches ("entrances"). The first version (2 below, 2 blocks)
  counted overhangs and cliff faces even in vanilla. The patch count is noisy (single specks count); voxels and
  columns are the gate numbers.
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

- **River network (B2).** Rivers and lakes are planned by `RiverNetwork` on a 128-block lattice: steepest descent,
  then depression breaching (pits lowest first; a basin whose lowest saddle is at most `max_breach` 24 blocks over its
  pit is drained over that saddle, deeper basins stay closed and end in a lake). Flow accumulates downstream; channels
  widen from 4 to 36 blocks with flow. All of it is a pure function of seed and position, computed per 16x16-node
  tile with a 40-node margin, so chunks agree. Tunables: `tools/rivers.py` -> `realterra_rivers.json`.
- **Lakes (B2).** At closed pits, and at breached pits at least 6 blocks deep. A breached lake stands at the level of
  the river leaving it (it drains through its cut saddle); a closed lake fills 55% of the way to its rim. Lakes are
  still near-circular discs (radius varies with angle), not true basin outlines: UNVERIFIED visually.
- **River biomes (B2).** River channels plus 3 blocks of bank are sub-biomes `river_temperate`, `river_cold`,
  `river_arid`, `river_tropical` by the parent biome's bank group, tagged `minecraft:is_river` (Streams Reflowing's
  outlet tag), `c:is_river`, `cobblemon:is_river`. Only whitelisted blocks.
- **Canyons carry rivers (B2).** The old gorge and canyon-river landform features (`gorge_water`, `canyon_river`) are
  retired: canyon biomes (Colorado, Hamersley, Takachiho, Moab, Exmouth) no longer carve their own water channel; the
  network's rivers run through them and the river carve cuts the canyon floor.
- **Water containment (B2).** River and lake water is placed by `river_water` (LAKES step) from the planned level down
  to real ground (not the heightmap, which stops on overhangs). Air beside the water is filled with the bank block
  down to the ground (at most 48) and 16 below; pockets under the bed likewise; a river column below a higher lake
  gets a bank wall up to the lake level. The leak metric counts water at Y 63 or above with air beside or under it,
  except 1-3 block steps between river reaches (rapids).

## B1 climate, biome definition, caves — evidence `docs/round2/b1_climate/<seed>/`

| Check | 12345 | 777 | 20261206 | Status |
| --- | --- | --- | --- | --- |
| 25 km transects crossing 3+ bands (2000 random) | 83.5% | 95.2% | 81.5% | DONE (owner wants 100%: see decision) |
| Land per band polar/cold/temperate/arid/tropical | 8/20/36/20/16% | 16/25/25/18/17% | 5/15/24/32/24% | DONE |
| Biomes absent from the 60 km map | none | none | none | DONE |
| /locate all biomes: not found, slowest | 0, 3 ms | 0, 4 ms | 0, 3 ms | DONE |
| Largest continent not touching the map edge (equal-area diameter) | 12.8 km | 3.8 km | 6.8 km | UNVERIFIED: most continents touch the 60 km map edge; see `noise_60000_height.png` |
| Land share (from the height maps) | 36% | 35% | 39% | DONE (baseline 58-61%) |
| Cave openings, voxels/km^2 RealTerra vs vanilla | 10k vs 78k | 41k vs 31k | 25k vs 161k | 12345 and 20261206 DONE; **777 FAILED** (baseline 150k) |
| Perf p95 vs baseline (25 areas) | +6.5% | +6.8% | +14.3% | DONE (gate < 25%) |
| Blocks outside the whitelist | none | none | none | DONE |
| Biome size 2-4 km | cells 2600 blocks apart | | | UNVERIFIED: no direct per-biome size measurement yet |
| Pure biome cores / no snow in deserts | arid nival zone uses dry rock | | | UNVERIFIED visually |

Next steps for the 777 cave gate: find which benchmark areas hold the openings (`caveOpenings` per area in the
benchmark) and whether they are noise caves or 3D landforms (pillars, arches, karst: allowed geology). Seal
switch for A/B: `RT_NOSEAL=1 python3 tools/gen_worldgen.py`.

## Log

- B1: climate bands, continents, cave seal, /locate, humidity fold; gate run on 3 seeds (see B1 table).
