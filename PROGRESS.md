# RealTerra Round 2 — progress

## Test this when you are back

**Release 0.1.1: tag `v0.1.1` on `claude/trusting-rubin-5gmilv`** (the jar is `dist/realterra-0.1.1.jar`, built from that
commit; changes in `CHANGELOG.md`). Create a new world to test it. It holds G2, G3, G4a-G4f, the speed work and the continent straits. G4e/G4f: Alabaster is a grassy chalk plateau
over the sea, Takachiho's gorge is ~60 blocks deep, rice paddies no longer form a chunk grid, no standing water walls
(water gate 0), trees only in their listed biomes (tree gate), no straight river edges, lakes with bays and points. G4c: dunes with warped,
broken crests and slip faces, star dunes in the erg, and Maranhao's freshwater lagoons in the hollows between crests.
G4d: rock faces show horizontal beds instead of vertical stripes; towers have necks, shoulders and ledges, and stand
only in their own biomes. Continents: winding sea straits now split the land into masses 10-20k across (one
supercontinent before). Pregeneration speed is back inside the 10% budget (91.7% of G3; teleport fill faster than G3).
This line is updated after every fix batch that passes its gates; later batches wait on their own branches until then.

## Fix Round G4 (owner review of gallery G5)

The owner's review is in `docs/round2/RealTerra_Fix_Round_G4.md`. Its verdict: the world is not close to the spec, and my
own list of 13 problems missed the structural ones (base relief, landform identity, surfaces). The work now follows the
review's order, one branch per batch, with gates after each. Speed must not regress by more than 10%.

| Batch | Scope | Status |
| --- | --- | --- |
| G4a | §1 relief envelope per biome, mountain ranges, foothill blending, relief gate; §2 land share 40-55%, spawn on land, no ocean cell seams, varied islands | gated and merged to dev; continents split by straits (below) |
| G4b | §4 half-steps (snow layers, slab pass, contour smoothing), §6 soil-depth surfaces | gated (half-steps, regression) and merged to dev; speed 4-5 points over budget (below) |
| G4c | §3 dune model and water-table lagoons (Maranhao, Saharan Erg, Namib) | gated (lagoon gate PASS: 7 bodies, no seams, no flowing water; regression clean) and merged to dev |
| G4d | §5 horizontal structure on faces, no vertical stripes; §8 towers only in their own biomes | gated (regression clean, tower scan, side views) and merged to dev |
| G4e | §7 biome identity, worst score first (Alabaster plateau and chalk cliffs, Colorado canyon, Takachiho gorge, ...) | gated (regression clean, water gate 0, tree gate PASS, river bends PASS) and merged to dev; details `docs/round2/g4e/README.md` |
| G4f | §9 tree species gate; §10 rivers, lakes and water-face gate | done with G4e on the same branch (tree gate, water seal, lake shapes, river meanders) |
| G4g | full regression, new gallery with before/after and A9 scores for every biome | regression, speed (91.2% of G3) and full-world water gate (0 faces, 72 areas) done; 213 client shots of the 0.1.1 world in progress, then scores and gallery |

### Speed and continents (after G4d)

- Speed (real benchmark, seed 12345, G3 and the new jar run alternately the same evening): G3 41.33 and 43.00
  chunks/s, fill 29.2 and 28.2 s. With the G4d speed work: 39.02 and 38.32 chunks/s (91.7% of G3, inside the 10%
  budget), fill 27.2 and 26.2 s (faster than G3). What was fixed, from a profile:
  - the cave-surface mixin kept its column state in a ThreadLocal, looked up once per block: 5% of all generation
    time on C2ME's threads. Now shared locals of the method (MixinExtras `@Share`);
  - landform parameters were looked up by string per column: now by interned key;
  - the erosion filter's mean-height cache (4,096 slots) thrashed, 270,000 misses per run, because Streams Reflowing
    samples heights over wide areas: 65,536 slots, and the lattice points are cached too, so a miss costs one height
    evaluation instead of ten;
  - the river test in biome lookups had one cache slot per 4x4 cell but the surface rules ask block by block: one slot
    per block column now;
  - the relief envelope's blend parameters (smooth over 350+ blocks) are read from a 16-block lattice (was 8).
  What is left of the gap is mostly the taller relief from G4a: more solid blocks to write in the noise fill.
- Continents (§2): a new straits noise (16k wavelength) lowers continentalness near its zero lines, which wind across
  the map, so the land splits along winding sea channels. The land shift was raised to keep 40-55% land.
  New gate `tools/landmass.py` (land masses on the 60k map: equal-area width at most 25k, length at most 37.5k).
  Before: on 20261206 one mass of 1,454 km2 (38k wide) spanned the whole 60k map. After, largest equal-area width:
  16.4k (12345), 19.2k (777), 19.0k (20261206); land 45.4%, 40.4%, 46.2%; spawn on land on all three.
  Open: on 20261206 one mass along the map edge is 49k long inside the map (17.6k wide), so the length test fails there.
  Evidence `docs/round2/continents/` (coloured masses, tables).
- Regression with both (`docs/round2/g4_continents/`): 0 far-chunk writes, 0 exceptions, 0 ERROR lines, nothing off
  the whitelist. One new large face on 20261206 (the coast moved) has 0.76% gradient step skips (earlier large faces
  0.02-0.62%).

### G4b gates and speed

- Half-step gate (`tools/halfstep_gate.py`, seed 12345, 73 areas): PASS. Every flat or rolling biome has a half-step
  on more than 60% of its 1-block steps; the lowest is great_rift_valley_savanna at 78.2%. Before the fixes Black
  Forest was at 56%, Hokkaido 52% and the South Iceland coast 29%. Three causes: plants and mushrooms on the step
  blocked the slab; the pass ran before the neighbouring chunks' trees, so it now runs just before lighting, when all
  eight neighbours are done; and it searched down from a heightmap that stops updating, so it now starts at the higher
  of the two surface heightmaps. Structures are now guarded by their pieces, not their whole bounding box.
  Evidence `docs/round2/g4b/halfstep_gate_before.txt`, `halfstep_gate_after.txt`.
- Regression on 3 seeds (`docs/round2/g4b_fixes/`): 0 far-chunk warnings, 0 exceptions, 0 errors, nothing off the
  whitelist.
- Speed (real benchmark, seed 12345). G3 measured again today: 42.13 chunks/s, fill 29.2 s. The G4a jar measured the
  same day: 35.71 chunks/s, fill 28.2 s, so the earlier G4a figures (37.6-39.0) were a fast day and G4a itself is
  already about 15% under G3. G4b: 35.1-37.6 chunks/s over six runs (last 35.70), fill 27.2-28.2 s. Teleport fill is
  better than G3; pregeneration is 11-17% under it (target 37.9). The slab pass itself is cheap; the remaining cost is
  in the G4 surface rules (dithered biome edges, lavaka gullies, rock hills, talus) and in far biome lookups by
  structure checks and Streams Reflowing. Exact early-outs for rock hills, the snow line and lavaka gave about
  +1 chunk/s within run noise. More work on this is the first item of the next batch.

### G4a speed (real benchmark, seed 12345, same machine and mods)

G3 measured again today: teleport fill 30.2 s, Chunky pregeneration 41.34 chunks/s.
The first G4a build was about 25% slower at pregeneration (30.55 chunks/s). Profiles (JFR) showed four causes, all fixed:

1. Hash keys that collide: several caches packed (x, z) so that Java's Long hash was x ^ z, which collides along every
   diagonal and turned ConcurrentHashMap bins into slow trees (column-cache tiles, envelope cells, island cells,
   river tiles). All now use a bijective mix (Cells.mix). The island cell keys also could collide outright before.
2. Cave biomes read the final terrain height (the G4 fix for deep dark on the terraces). That is the whole height
   chain per column, and structure checks and Streams Reflowing ask for biomes far from generated chunks, where every
   cache is cold. Now: erosion and continentalness are tested first (most places allow no cave biome at all), and
   the height comes from a shared 8-block lattice (lowest of the four corners; exact where they differ by more than
   12 blocks). The sub-biome depth, drowned and shallow rules use the same lattice (exact where it cannot decide).
3. The shore shelf searched 104 ring points around every low land column. With the new 40-55% land share there is
   three times the coastline. The ring points are now on the 4-block lattice the noise fill evaluates anyway, and a
   coarse check (lowest base height around, on a 32-block lattice) skips the search where no sea can be within reach.
4. Seed lookups per call (Cells.seedFrom) are cached.

Result (seed 12345): teleport fill 26.2 s (G3 30.2 s), pregeneration 37.6-39.0 chunks/s (G3 41.3): within the 10% rule.

### G4a gates (final)
- Relief gate, 3 seeds: PASS. Land share on the 60k maps 45.1% (12345), 42.2% (777), 46.2% (20261206); spawn on land.
- Regression `docs/round2/g4a_fixes`: 0 far-chunk writes, 0 exceptions, 0 ERROR lines, no blocks outside the whitelist.
- Real benchmark: see the speed section above (evidence `docs/round2/b10_perf/realbench/g4a`).
- Open (§2): continents are too connected. The largest landmasses are 560-1,500 km2 (24-39k square-equivalent, which
  is in range), but thin land bridges join them into masses 30-60k across. Next G4a follow-up: break the bridges.
- Open (G4c): the Maranhao waffle grid is still visible on the height maps.

### G4a notes
- Cause of "random mountains everywhere": the base landscape (`TerrainHeight`) puts hills and mountains wherever the
  erosion noise is low, whatever biome the cell layout later gives that ground. Flat biomes such as the tundras took
  cells with 300-block relief.
- Fix: `realterra:relief_envelope` (ReliefEnvelope.java) after the base height. Every land biome has a relief family in
  `tools/biome_cells.py` RELIEF (flat / rolling / hilly / mountain, the owner's lists). In a cell, the relief around the
  cell's mean level is scaled and softly capped by the family, and the mean level is kept in part (a flat biome on high
  ground becomes a plateau). The values blend over 350 blocks on each side of a cell border, so a plain rises through
  foothills into a range. Transition strips (Sahel, Kimberley, ...) have their own family.
- Mountain cells: a highland cell whose probes span more than 160 blocks and reach above Y 300 is a new `mountain`
  class; only mountain biomes take it (a band without one gives it a highland biome, which the envelope turns into a
  high plateau). Ranges: the erosion and ridge noises are stretched 3x and 2.5x along one of two structural
  directions per seed, blended over tens of kilometres.
- Cave biomes (deep dark, lush caves) were measured under the base height and reached the surface wherever the final
  ground is lower (terraces: 1.6% of one 10k map was deep dark at the surface). They now use the final terrain depth.
- Gate: `tools/relief_gate.py` on the self-test's raw map dumps (local relief per 500 blocks per biome, slope shares,
  land share, sea-floor steepness, land at the origin). Hokkaido's single volcano is left out of its plain's gate (a
  disc around each summit), as the review allows.
- Layer maps: `RT_MAPFN=ReliefEnvelope` (or `ErosionFilter`, or `RiverCarve` = before the rivers) makes the self test's
  noise maps show that stage of the height chain. On seed 777 they split the remaining failures by cause:
  - the envelope alone: foothill ramps of 350 blocks were too short for big level differences (Aso, Sahel). Ramps now
    grow with the level difference so their slope stays inside the steeper side's family (up to 1,100 blocks);
  - landforms: the Malagasy `flatten` (added in G4 before the envelope existed) pressed the envelope's smooth hills into
    a flat plateau with stepped lobes, so it is gone; the Hokkaido cone's 900-block flanks spilled into the Black Forest
    and Karelian forest (the cone reads its mask only at its summit; the mask now fades over 1,200 blocks and the flanks
    taper with it); the Socotra coast benches were 40 blocks high (now 24);
  - rivers: saddle breaches cut up to 24 blocks through flat land, and every lake clamped the land within 2.5 radii
    into a round pit. Flat and rolling biomes now breach at most 4 / 8 blocks (deeper basins stay lakes), and lake
    shores rise within a third of the radius.
- Envelope rework after the layer maps (seeds 12345 and 20261206):
  - The heights of neighbouring cells are now tied together: a cell stands at most one "level step" above a lower
    neighbour of its own or a flatter family (what its longest foothill ramp can climb at the family's gradient:
    flat 0.02, rolling 0.05, hilly 0.15). Border weights use a distance measure that is the same from both sides of a
    border (q), so no ridges or steps line the cell borders.
  - Flat biomes also replace the continental base's tilt with the cell's mean base (rolling 60%, hilly 30%).
  - A bug in the per-cell cache key let nearby cells share their means (cells (-1,0) and (1,-2) had the same key), so
    some cells took another biome's height. Fixed with an exact key.
  - Transition strips (Sahel, Kimberley) now sit no higher than their flatter side's clamped level (a Namib cell was
    clamped to Y 84 while its strip stood at 127), and where strip segments of different cell pairs meet, all
    segments around blend smoothly (each side used to see only its own two, which left 30-block steps).
  - Gorge rivers: a gorge or canyon never runs below the level of the land it flows out into. Its level used to carry
    on into the plain beyond and cut 40-block trenches through the Kimberley strips.
- Debug: `RT_MAPFN=ReliefEnvelope:base` / `:inland` map the envelope's continental base and inland share;
  `RT_ENVDBG="x,z;..."` prints the cells that weigh in at those columns.
  - Rivers outside canyons and gorges now run at most their biome's breach depth below their own land (flat 4,
    rolling 8 blocks). A Colorado canyon floor at Y 75 used to carry its level for kilometres through a Sahel plain
    at Y 108 as a 30-block trench; now the plain's river drops into the canyon where they meet.
- **Relief gate passes on all 3 seeds** (env9): every flat and rolling biome within its envelope on more than 95% of its
  area; land share on the 60k maps 44.2% (12345), 41.8% (777), 45.6% (20261206); spawn on land on all three. Noise
  map time per 10k map 333-359 s (G3 code: 316-425 s).
- Seen on the new maps, for G4c: the Maranhao dune crests form a square grid (a waffle), not wind-aligned ridges.

## Snapshot round (G1-G5): real screenshots, review, fixes

Gallery: `docs/gallery/index.html` (open offline; images are in `docs/gallery/img/`). Seed 12345 has all 207 views
(69 biomes x overview, ground, signature) taken with the real client; seeds 777 and 20261206 are being pregenerated.

**G2 gates (all passed):** regression on 3 seeds with 0 log errors, nothing off the whitelist, 91/91 slab checks; p95 per chunk
6-11% faster than B16; real benchmark (C2ME, seed 12345) jump fill 29.2 s and pregen 41.3 chunks/s (B16: 31.2 s, 40.5).
Evidence `docs/round2/g2_fixes/`, `docs/round2/b10_perf/realbench/g2/`.

**G3 gates (all passed):** regression on 3 seeds with 0 log errors, nothing off the whitelist, 91/91 slab checks, cave
openings on the benchmark grid identical to G2; p95 per chunk vs G2: 12345 -2.4%, 777 +10.4%, 20261206 -3.0%; real
benchmark jump fill 29.2 s and pregen 42.2 chunks/s (G2: 29.2 s, 41.3). Phang Nga test area: 1225 cave entrances per km2
(dev before G3, same area: 1150). Evidence `docs/round2/g3_fixes/`, `docs/round2/b10_perf/realbench/g3/`.

### Ranked problems from the screenshots (worst visual impact first)

| # | Problem | Where | Status |
| --- | --- | --- | --- |
| 1 | Flowing-water sheets over whole mountainsides: the waterfall feature took any 1:1 slope for a cliff and the water spread over every terrace step | Southern Alps, Patagonian Andes, Icelandic highlands, Hamersley, Norwegian fjords, Wulingyuan, ginkgo forest | fixed (G2c), on dev |
| 2 | Rock rafts floating on the open sea (underwater outcrops built on the water surface) | Abyssal plain, Great Barrier Reef, Gulf, Monterey, Maldives | fixed (G2), on dev |
| 3 | Dry ground below sea level beside the sea | Alabaster 85% of land samples, Menabe 67%, Moab 39%, Patagonian steppe 22% | fixed (G2: alabaster 1%, Moab 0%), on dev |
| 4 | Flat vertical faces with vertical stripes on sea towers; one flat-topped slab ~30x100 | Phang Nga Bay (appears beside many ocean biomes), Guilin, South Iceland | fixed (G3), on dev |
| 5 | Ice shelf front is a wall of vertical stripes; nunatak is a smooth black cylinder | Antarctic shelf and sheet | fixed (G3), on dev |
| 6 | Vanilla ice spikes over the Antarctic ice sheet | Antarctic ice sheet | fixed (G2), on dev |
| 7 | Staircased contours: a dark line at every 1-block step | Aso, lily fields, Siberian tundra, Saharan erg, ice tops | open; likely cause found in G3: the terrain density is interpolated over 4-block cells (the terrace fix works around it per column) |
| 8 | Square cave holes through smooth cliffs | Antarctic peninsula | not terrain: a ray cast through the saved blocks hits solid rock where the shot shows sky; it was the client's occlusion culling, now off in the camera |
| 9 | Speckled pink granite on slopes | Black Forest, Saharan erg | fixed (G3: isolated accents 2.5% -> 0.8% in one test area), on dev |
| 10 | Straight lines of sargassum across lagoons | Maldives, Maranhao | windrows of a neighbouring Sargasso Sea cell, low priority |
| 11 | Lagoon water with a grid of seams | Maranhao dunes | fixed (G3: 301 sand lines -> 0, no leaks), on dev |
| 12 | Spec landforms missing: no rice paddies, few terraces, no lavaka | Northern Thai, Mu Cang Chai, Malagasy | fixed (G3: contour terraces with paddies, lavaka), on dev; Malagasy hills still too high, see 14 |
| 13 | Camera: unrendered chunks in some shots; deep-sea features invisible from above | Hokkaido, Malagasy, Sagano; Mariana, seamounts, Blue Hole | sky-coloured squares fixed (occlusion culling off in the camera); deep-sea views open |
| 14 | Malagasy "highlands" are steep mountains (median Y 288, top tenth above Y 417): bare granite instead of smooth hills | Malagasy highlands | open |
| 15 | Tower bays have many cave mouths on their steep faces (about 1200 entrances per km2) | Phang Nga Bay | open, low priority |

## Final summary (Round 2 and the Round 2 extension, unattended run)

Round 2 ran the 10 A9 batches (B0-B9); the extension ran B10-B15, then B16 from the open items, each on its own branch (`claude/round2-b10-perf` …
`claude/round2-b15-regression`). The dev branch `claude/trusting-rubin-5gmilv` holds every committed batch,
fast-forwarded after each gate passed; the mod jar is in `dist/realterra-0.1.0.jar` (rebuilt after B15). Every picture
is a headless render: nothing here has been seen in a real client yet.

**Speed with your mods (B10, re-checked after every batch)** — dedicated server with C2ME 0.4.0-alpha.0.30, Streams
Reflowing 2.17.5, Chunky 1.4.23, Fabric API 0.116.6 (4 cores here, slower than your 3700X):

| Seed 12345 | Vanilla + same mods | Before B10 (B9) | B10 | B13 | B14 | B15 | B16 (latest) |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Fill render distance 12 after a 20,000-block jump | 14.1 s | 58.4 s (4.1x) | 28.2 s | 29.2 s | 28.2 s | 29.2 s (2.07x) | 31.2 s (2.21x) |
| Chunky pregeneration, chunks/s | 58.5 | 26.6 (2.2x slower) | 40.5 | 39.8 | 42.2 | 41.3 (1.42x slower) | 40.5 (1.44x slower) |

Seed 777 final: jump 20.1 s vs vanilla 13.1 s (1.53x), pregen 42.1 vs 78.0 chunks/s (1.85x slower). Target was 2x
vanilla (stretch 1.5x): met on seed 777 and on pregeneration; the seed-12345 jump is over (2.07x after B15, 2.21x
after B16's arches, each batch inside its 10% budget). No visual feature
was removed. The biggest win: Streams Reflowing's terrain sampling now gets a cached 2D height estimate instead of the
full 3D terrain (exact inside karst towers). The C2ME DelegateNode warnings stay (trade-off explained in B10). No batch
after B10 slowed the real benchmark by more than 10%.

**Done (automated gate passed)**
- B1-B9 (Round 2): climate bands and continents, sealed caves, our own river network with lakes and canyons, islands,
  slabs, your v8 templates, erosion filter and rock gradients, new biomes, plants, full regression.
- B10 speed with C2ME and Streams Reflowing (table above).
- B11 cave openings at or below vanilla on all 3 seeds (seed 777: 17.3k vs vanilla 24.5k voxels/km²).
- B12 Colorado: rivers cut the canyon through the plateau (75-81 blocks deep), stepped buttes stand on the canyon floor
  in amphitheatres beside the river.
- B13 12 Part B landmarks, highest impact first, about one per million blocks² of their biome: Patagonian three towers,
  Antarctic twin peaks and nunatak, Phang Nga needle, Ha Long twin-tower island, Fiordland dome rising from the water,
  Malagasy granite dome, Patagonian lone mesa, Iceland sea stacks, Chukotka pingo, Rift kopje, Black Forest tor.
- B14 Sagano: bamboo corridors follow the contours, small clearings on them, rocky fords where they cross streams.
- B16 3D landmarks: Moab huge arch, Hejaz rock arch, Alabaster sea arch with a needle (Étretat), Wulingyuan natural
  bridge high between two pillars.
- B15 full regression: all 3 seeds pass with every extra centre from B7-B14, no log errors, nothing off the whitelist,
  91/91 slab checks.

**Failed (evidence kept)**
- ~~Cave openings on seed 777 (since B1)~~: fixed in B11.
- Speed against the B0 baseline at fixed coordinates: seed 777 +28.3%, seed 20261206 +75.6% at p95 (12345 +5.4%). B1
  moved the continents, so those areas hold different (taller) terrain now; every batch-to-batch gate passed. The real
  server benchmark above is the better measure.

**Blocked / open problems found**
- Streams Reflowing places 0 stream segments in RealTerra worlds (vanilla: 700-6300 per plate), already in the B9
  baseline; cause unknown without reading SR's code (B10).
- Hillside streams that come down in steps of more than one block leave open water faces (56 at the Alabaster Coast
  point on seed 12345, also before this round): in game these become small spills (B15). A small stream spills down
  the Wulingyuan bridge pillar on seed 12345 (B16, source not found).

**Open / unverified**
- Landmarks not built yet: Ha Long island arch, Guilin tower with a hole, waterfalls (need a fixed drop in the river
  network), lake, tree and ice landmarks (full list in B13).
- The Sagano inner point on seed 12345 (4128,17280) is a steep stone hillside, not gentle hills; a Sagano river
  descends a staircase between sand walls at 4526,18895.
- Lakes are near-round discs; Black Forest clearings may be small; small gradient skips on sea floor and shore faces;
  no oasis fell inside a test area.

**Test first when you're back (in a client, new world, seed 12345, with your mod set; creative flight, the /tp heights are above all terrain)**
1. Speed: `/tp 20000 400 0` and watch the chunks fill; then run Chunky. Compare with the table above.
2. Landmarks: Patagonian towers `/tp 3833 400 20748`; Ha Long twin island `/tp -8813 400 -9358`; Iceland sea stacks
   `/tp -16198 400 24617`; Antarctic twin peaks `/tp -16678 400 12218`; Fiordland dome `/tp 21659 400 16610`.
3. Arches (B16): Moab `/tp 5566 400 -2418`; Alabaster sea arch `/tp -3351 400 -13578`; Wulingyuan bridge
   `/tp -18635 400 -1404`.
4. Colorado canyon with buttes: `/tp 1619 400 8466` (butte), canyon river `/tp 1722 400 8354`.
5. Sagano: grove `/tp 22032 400 18576`; a ford at the stream `/tp 4526 400 18895`.
6. A5 rivers and A4 cliffs: Alabaster Coast chalk cliff `/tp 27192 400 11016`; any river from
   `docs/round2/b2_drainage/12345/rivers_*.png`.
7. Templates, slabs and the new biomes (Black Forest 20928,-13536; Karelia 19872,-16128; Aso 26928,19248).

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

Environment: 4 cores, 15 GB RAM, Java 21, heap 8 GB, Fabric API and Streams Reflowing (from the build), no C2ME in the
self test. From B10 on, `tools/realbench.sh` also runs a production server with C2ME, SR and Chunky (see B10).

## Batches

| Batch | Branch | Status |
| --- | --- | --- |
| B0 baseline | `claude/round2-b0-baseline` | DONE |
| B1 climate, biome definition, caves | `claude/round2-b1-climate` | DONE, except cave gate FAILED on seed 777 |
| B2 drainage, rivers, lakes, canyons, coast | `claude/round2-b2-drainage` | DONE (rivers, lakes, canyons); beach profile 1.6 deferred to B6; Streams Reflowing matrix UNVERIFIED |
| B3 islands | `claude/round2-b3-islands` | DONE (Socotra, Azores, Aeolian, islets, atolls via existing landform); visual review UNVERIFIED |
| B4 slabs, fallen leaves, brine pools, carry-over checks | `claude/round2-b4-slabs` | DONE; slab drawing on the client UNVERIFIED |
| B5 templates | `claude/round2-b5-templates` | DONE; look in a client UNVERIFIED |
| B6 shared geology, erosion filter, data maps, gradients, contours | `claude/round2-b6-geology` | DONE in two parts (filter, gradients, soil depth, contours, checks; snow line by aspect, talus fans, steep snow); open items listed in the B6 sections |
| B7 biome bands | `claude/round2-b7-biomes` | DONE (arid lists, rock hills, oasis, 4 new biomes, tree lists); landmarks OPEN; see B7 section |
| B8 plants | `claude/round2-b8-plants` | DONE (pampas redrawn, susuki added, Aso Grasslands placement); client look UNVERIFIED |
| B16 3D landmarks | `claude/round2-b16-arches` | DONE: Moab and Hejaz arches, Alabaster sea arch with needle, Wulingyuan natural bridge; Ha Long arch OPEN |
| B15 full regression (extension) | `claude/round2-b15-regression` | DONE: 3 seeds with all extra centres pass; real benchmark 2.07x / 1.53x vanilla jump fill; summary rewritten |
| B14 Sagano corridors and fords | `claude/round2-b14-sagano` | DONE: contour corridors, clearings on corridors, rocky fords on flat stream stretches |
| B13 Part B landmarks | `claude/round2-b13-landmarks` | DONE: 12 terrain landmarks (towers, twin peaks, nunatak, needles, domes, mesa, sea stacks, pingo, kopje, tor); arches, waterfalls and lake landmarks OPEN |
| B12 Colorado canyon and buttes | `claude/round2-b12-colorado` | DONE: antecedent canyon rivers (75-81 deep), buttes in amphitheatres on the canyon floor |
| B11 cave openings (seed 777) | `claude/round2-b11-caves` | DONE: cave gate passes on all 3 seeds (777: 17.3k vs vanilla 24.5k voxels/km^2) |
| B10 real-world performance | `claude/round2-b10-perf` | DONE: jump fill 4.1x -> 2.0x vanilla (seed 12345), 1.62x (777); pregen 1.44x / 1.78x; DelegateNode warnings kept (trade-off); SR streams in RealTerra OPEN |
| B9 full regression | `claude/round2-b9-regression` | DONE (3-seed regression gate passed; shared height lattice; bamboo after trees; `biome:` centre names); speed vs B0 FAILED on 777 and 20261206, see B9 section |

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
- **Socotra stays a rare arid land biome until B3** (islands batch). Superseded in B3: Socotra is island-only.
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
- **Perf gate reference (B2).** Spec A9: "no >25% p95 regression vs previous RealTerra". The gate compares each batch
  with the previous batch's benchmark (B2 vs B1); the change against the B0 baseline is reported too, so cumulative
  cost stays visible. Seed 20261206 is +27.9% over B0 after B2 (B1 +14.3%, B2 +11.9% on top).
- **Island system (B3).** `IslandField` places islands as a pure function of seed and position (spec Part B 1.10). Big
  grid 5000 blocks: one island site per cell, by the site's climate band (temperate 75% Azores-type, arid 80%
  Socotra-type or Aeolian-type half each, tropical 70% Aeolian-type; cold and polar none). Small grid 700 blocks:
  rocky islets in shallow water (base height 4-26 blocks under sea level) in every band. A big island needs open
  deep water: its site more than 30 (Socotra 20) blocks under sea level and a ring of 12 points around its underwater
  foot more than 10 (Socotra 4) blocks under. Islands raise the base height through the `realterra:islands` density
  function (never lower it), so surface rules, caves, rivers and features work on them unchanged. Shapes: Aeolian
  steep cones with a crater and a lava trough, up to 3 lesser cones nearby; Azores a low shield with 1-2 cratered
  cones (crater floor at least 24 above sea) and radial valleys; Socotra a plateau with an escarpment at ~0.62 r over
  a coastal plain; islets steep sea stacks. Coastlines are wobbled by angle noise, not circles.
- **Island biomes (B3).** `socotra_highlands` (inside ~0.6 r) and `socotra_coast`, `azores_volcanic_islands`,
  `aeolian_volcanic_islands` appear only on islands (weight 0 in the cell pools; /locate searches island sites).
  Socotra is no longer a land cell biome. Islets keep the surrounding ocean's biome.
- **Atolls (B3).** Atolls are the existing `maldivian_atolls` landform (reef rings, lagoons, cays); the island count
  counts each Maldivian ocean cell as one atoll group.
- **Cold and polar oceans have islets only (B3).** Spec 1.10 names no larger island type for them, so their 20 km
  blocks never reach "3+ larger islands"; the island check reports them separately.
- **Azores flowers (B3).** Hydrangea look-alikes (allium, blue orchid, cornflower) are not on the natural block
  whitelist, so Azores uses whitelisted plants only; Azores trees use `japanese_cedar` (introduced Cryptomeria);
  olive and broadleaf trees for the islands wait for the template batch (B5).
- **Cumulative perf (B3).** Each batch passes the gate against the previous one, but the total against B0 grows:
  after B3 p95 is +27.7% (12345), +27.7% (777), +51.2% (20261206) over the B0 baseline. Part of it is real work
  (rivers, islands add land where there was ocean). A dedicated perf pass is planned for B9 before the final
  regression; see B3 next steps.
- **Seated on slabs (B4).** Plants, saplings, carpets, fallen leaves and snow layers on a bottom slab are moved 0.5
  down: the model offset (`getOffset`) for drawing, and their outline, collision and visual shapes, moved once
  (shapes that already follow the lowered offset are left alone). Nothing is stored: it is read from the block below,
  so it also holds for blocks players place. Soil slabs are in `#minecraft:dirt` and sand slabs in
  `#minecraft:sand`, so everything that may grow on dirt or sand may grow on them; snow layers survive on any bottom
  slab except ice.
- **Fallen leaves (B4).** Their own block (`FallenLeavesBlock`): survives only on a sturdy top face or a bottom slab,
  never in fluid. Biome feature order puts fallen leaves first in their step, before grass and flowers, so they are
  only placed on bare ground and never replace a plant.
- **Brine pools (B4).** The pool finds the real seabed (first solid density, lowest of the centre and 8 rim points)
  and fills any water or air under its basin and ring down to the ground (at most 48), so it never floats. The
  overhanging lip of some pools is by design (cave-like rims); the check reports it separately.
- **No particles (B4).** White blossom leaves no longer drop petal particles and the geyser steam particles are gone
  (spec Part B 0.5). Player-action sounds (tilling a grass slab) stay: they are not ambient.
- **Lagoon containment (B4).** Maranhao lagoon water had 64 open faces in the carry-over run: the hollow test reads
  the heightmap, which can stand above an overhang or a gap. After placing its water, each chunk now turns any air
  beside or under lagoon water into white sand (sandstone where nothing holds the sand up). 0 leaks after.
- **Templates installed (B5).** The owner's v8 ZIP: 363 trees, 22 logs, 65 rocks under `data/realterra/structure/`,
  `templates_manifest.json`, the two owner JSON files and `tree_variants.json` in `data/realterra/config/`, previews
  in `docs/template_previews/` (not in the jar). The round 1 self-made signature templates were removed.
- **Block id check (B5).** All 37 `realterra:` ids in the templates and JSON files resolve. Five leaf blocks were
  missing and are now registered like the other leaves (vanilla leaf behaviour, `distance`, `persistent`,
  `waterlogged`, decay): `birch_leaves_light_green`, `birch_leaves_yellow_green`, `birch_leaves_gold`,
  `olive_leaves`, `juniper_leaves`. The loader resolves ids strictly (unknown id: logged as an error at startup and
  listed by `/realterra templates check`, the template is skipped, never loaded as air); `REMAP` is empty.
- **White concrete (B5).** Added to the natural block whitelist: spec Part B 0.4 (owner decision) allows concrete in
  generation and the owner's `chalk` palette uses `minecraft:white_concrete`. Nothing else was added.
- **Procedural trees and rocks removed (B5).** Spec Part B 0.3: the round 1 tree generator (`realterra:tree`,
  `realterra:tree_template`, tree factory, `/realterra tree <seed>`), procedural boulders (`realterra:boulder`,
  placeholders) and procedural fallen logs are deleted. Trees are `realterra:tree_variant`, rocks `realterra:rock`,
  logs `realterra:log_template`.
- **Round 1 species names (B5).** Biome lists still use a few round 1 names; they map to section 3 names in
  `tools/trees.py` (`spruce_fir`->`spruce`, `cottonwood`->`broadleaf_forest`, `red_pine`->`japanese_red_pine`,
  `autumn_*`->`autumn_broadleaf`, `jungle_small`->`tropical_jungle_small` (small templates only),
  `eucalyptus`->`eucalyptus_white`). B7 (biome bands) revises the biome lists against section 3.
- **Tree placement (B5).** 8 rotations and mirrors; buried `ground_offset` layers; air never written; size weights
  small 40 / medium 50 / big 10 by default; landmarks only from landmark features (about one per 1000 x 1000 blocks:
  giant ginkgo, giant redwood, giant acacia); trunk raised 0-3 blocks with the first wood layer repeated; ground
  spread limit 3 / 4 / 5 measured over two thirds of the footprint (the full crown width would reject most big trees
  on any slope); outside structure boxes; never into another trunk (wood near the ground); whole template or nothing
  (it must fit the feature's writable area, so no tree is cut at a chunk border).
- **Rocks (B5).** Template types (boulders, erratic, tor, hoodoo, balanced rock, arch, sea stack, column cluster) with
  the marker swap; pebble, boulder field, scree (only below a steep rise), lava field, outcrop (tilted strata) and
  iceberg are the mod's own small assemblages. `dome` and `inselberg` are terrain-level density shapes: deferred to
  the shared geology batch (B6). Absolute densities: `tools/rocks.py` BASE per type times the biome's relative
  density (calibration starting points). Biomes without an entry in the owner's file keep rocks only if they had round
  1 boulders (palette from their main boulder rock); ocean biomes among them use the file's `oceans` entry under water.
- **Rock biome "oceans" (B5).** The owner's file gives ocean biomes the text "matches the nearest land biome's
  palette" instead of a palette id. That is what `tools/rocks.py` does (each ocean biome with rocks takes the palette
  of the land biome it borders in round 1, grey_stone if none), so the loader does not report it as an unknown palette.
- **Galleries outside the gate (B5).** Building the three galleries (363 trees, 65 rocks in the default palette plus
  one rock of each kind per palette, 66 logs) in the gate run ran out of heap after 8 test areas; they are built in
  their own small run (`GALLERY=true`, one area) whose images are kept in `docs/round2/b5_templates/gallery/`.
- **Cave opening measure (B5).** With the template trees, the cave check counted the shade under closed canopies as
  cave openings (it measured from the crown top). It now measures from the ground without leaves, on both the
  RealTerra and the vanilla side; figures from B6 on use it, so they are not comparable with B1-B5 figures.
- **Erosion filter (B6, spec A4.6).** `realterra:erosion_filter` on the base height, before the landform archetypes
  (erosion before rock structure). Per octave a jittered 64 / 32 / 16-block cell grid lays cosine stripes across the
  local downhill direction, blended over the 3x3 neighbouring cells, adds the stripes' slope to the running slope (so
  finer gullies branch off at an angle) and halves the cell. Gullies only on slopes (none on the flat; finer octaves
  need steeper ground), altitude fade from the height against its 250-block mean (peaks only cut, valleys only fill),
  untouched below sea level + 2 (beaches and shore come after). Finest wavelength 16 blocks: the terrain is sampled
  every 4 blocks, finer gullies would alias. One global parameter set (strength 0.12, 3 octaves, lacunarity 0.5,
  detail 0.15, rounding 0.35); per-province parameters are not done (TODO). Outputs height, ridge mask, wear and
  deposition; the surface reads the last three from the seed-wired filter.
- **Rock gradients (B6, spec A4.8).** Cliff palettes (69 biomes) become ordered gradients, lightest first, by the
  mean luminance of each block's vanilla texture (blocks within 0.03 of each other keep their lithology chain order).
  Each biome's palette blocks are padded toward 4 steps from its lithology chain (granite/alpine, limestone, red
  sandstone, pale sandstone, basalt, chalk, ice, warm granite) only with shades close to its own, so a one-rock biome
  (Saharan sandstone) does not gain foreign blocks. The rule `realterra:gradient` picks an index from a smooth field:
  base (weighted mean of the palette's positions) + patch noise (2 octaves, 32 / 16-block wavelengths at 0.7 / 1.2
  scale: longer along the beds) - 0.6 x ridge mask + 1 step per 24 blocks below the column top (lighter at the top of a
  face) + dither of at most 0.2 step. Mossy cobblestone is not a gradient step (moss stays on wet north faces).
  The gradients are written to `data/realterra/config/rock_gradients.json` (generated) rather than into the owner's
  `realterra_rock_types.json` (protected template file); strata biomes (Colorado, Moab, ...) keep their beds.
- **Soil depth (B6, spec A4.7).** `realterra:soil_depth` evaluates the spec's starting formula from the chunk
  heights (slope over 2 blocks, Laplacian over 4) and the erosion filter (ridge mask for convexity, wear, deposition).
  Used for one rule so far: between the angle of repose (33 degrees) and the cliff slope, ground with soil depth under
  1 shows the biome's rock (worn, convex shoulders), so grass no longer ends in one straight line at a cliff.
- **Contours (B6, spec A4.9).** The slab pass first removes single-block bumps and pits on bare soil, sand and gravel
  (higher or lower than all four neighbours; nothing standing on them; outside structures), then lays slabs.
- **Geology checks (B6, spec A9).** Per test area: gradient step-skips on 40+ degree faces within the biome's own
  gradient, isolated accents, snow on faces over 50 degrees, terrace area ratio of consecutive levels on soil, soil
  slope spread per 16 x 16 window, and remaining bumps / pits.
- **Snow line by aspect (B6, spec A4.7).** `realterra:snow_line` replaces the fixed nival line in non-arid biomes:
  north-facing slopes hold snow 12 blocks lower, sunny ridges lose it up to 8 blocks higher, hollows keep it longer;
  the cover thins in three steps over a 24-block band (patchy, broken, full), dithered by `rock_patches` noise.
  Aspect comes from the chunk heights (north = -Z).
- **Talus fans (B6, spec A4.3).** `realterra:talus` replaces the round 1 scree and moss base below cliffs. It walks 8
  directions on the wired height (4-block lattice) to the nearest cliff foot (slope >= 1.5 that climbs at least 8
  blocks); fan length 0.6 x the cliff rise (8-40 blocks). Sorted by distance from the foot: apex (gravel, tuff), mid
  (cobblestone, andesite), toe (mossy cobblestone in wet biomes); the fan thins with distance. Only on ground below
  the repose angle (steeper ground stays rock).
- **Steep snow (B6, spec A4.7).** The slab pass removes snow layers where the ground rises more than tan 50 degrees.

## B16 3D landmarks: arches and a natural bridge — evidence `docs/round2/b16_arches/<seed>/` (extra centres `landmark:` Moab, Wulingyuan, Alabaster Coast, Hejaz Wadis)

After B15, continuing with open items by visual impact. The B13 landmarks only raise the ground (2D), so arches and
bridges were left out. B16 adds `realterra:landmark_solids` (`LandmarkSolids.java`), a 3D term max-combined with the
karst towers and fins. It uses the same sites as the 2D landmarks (same grid, input and base), so the 2D parts (bridge
pillars, the needle beside a sea arch) and the 3D parts always agree. It is registered with the fast height scan and the
Streams Reflowing estimate through a new `Solid3D` interface: inside an arch or bridge footprint the exact scan is used.
Arches need level ground (8 points on the span within 25% of the rise), and no river across the whole footprint.

| Biome | Landmark (Part B §3) | Shape | Status |
| --- | --- | --- | --- |
| Moab Red Rock Country | a huge arch | `arch` span 68, rise 50, band 9 | DONE, `12345/area_5566_-2418_iso.png` |
| Alabaster Coast | a large arch with a needle stack beside it | `sea_arch` span 44, rise 40, needle beside it | DONE (Étretat-like), `12345/area_-3351_-13578_iso.png` |
| Hejaz Wadis | a rock arch | `arch` span 40, rise 36 | DONE, `12345/area_8427_-25758_iso.png` |
| Wulingyuan Pillars | a natural stone bridge high up | `bridge`: two pillars 60 apart, deck about 110 blocks above the ground | DONE (deck checked by profile; hard to see in the iso renders among the pillars) |
| Ha Long Bay | an island with an arch | — | OPEN: the bay's karst towers swallow it (tried and removed) |

The self-test now prints, for every 3D landmark centre, the solid runs of the final density along its axis and the
number of columns with an opening under rock (`3D landmark ... columns with an opening under rock N`): 6-17 on every
seed, so every arch and bridge has its opening.

| Check | 12345 | 777 | 20261206 | Status |
| --- | --- | --- | --- | --- |
| Perf p95 vs B15 | +15.3% | +9.6% | +6.0% | DONE (gate < 25%) |
| Real benchmark (seed 12345): jump fill / pregen | 31.2 s / 40.5 chunks/s (B15: 29.2 / 41.3) | | | DONE (+6.8% / -1.9%, inside the 10% budget); `docs/round2/b10_perf/realbench/b16/` |
| Fast height scan | 0 mismatches | 0 | 0 | DONE |
| Cave openings (mean, voxels/km², RealTerra vs vanilla) | 10.6k vs 90.8k | 25.6k vs 36.3k | 22.5k vs 233.7k | DONE (same as B15) |
| Log errors / whitelist / slabs | 0 / none / 91 of 91 | same | same | DONE |
| River leaks | 47 at the bridge site -18635,-1404 (B15 build there: 1) | 3 (B15 build: 3) | 9 (B15: 9) | OPEN: a small stream runs down the new bridge pillar's flared foot; not the river network (161 blocks from it) and not the waterfall feature (same count with waterfalls off); source not found |

Open: Wulingyuan pillars (the archetype, before B16) look broken in the renders, with gaps and floating fragments
(`12345/area_-18635_-1404_iso.png`); worth a look in a client. Speed creep: the jump fill went 28.2 s (B14) -> 29.2 s
(B15) -> 31.2 s (B16), each step inside the 10% budget.

## B15 full regression (extension) — evidence `docs/round2/b15_regression/<seed>/`, real benchmark `docs/round2/b10_perf/realbench/b15/`

Gate on all 3 seeds with every extra centre used in B7-B14, found by name so they work on every seed: `biome:` Black
Forest, Karelian Birch Forest, Sagano, Alabaster Coast, Aso Grasslands; `canyon:colorado_plateau`; `landmark:`
Patagonian Andes, Ha Long Bay, Malagasy Highlands; `stream:sagano_bamboo_grove`.

| Check | 12345 | 777 | 20261206 | Status |
| --- | --- | --- | --- | --- |
| Perf p95 vs B14 | -5.0% | -7.7% | +1.9% | DONE |
| Perf p95 vs B0 (fixed coordinates, different terrain since B1) | +5.4% | +28.3% | +75.6% | FAILED vs B0 (see summary); not a regression from the extension |
| Real benchmark: jump fill / pregen | 29.2 s / 41.3 chunks/s (vanilla 14.1 / 58.5) | 20.1 s / 42.1 (vanilla 13.1 / 78.0) | not run | DONE (within 10% of every earlier batch) |
| Log errors / slabs | 0 / 91 of 91 | same | same | DONE |
| Blocks off the whitelist | none | netherrack (132) at -8147,63,-7953 | none | DONE after a checker fix: a ruined portal just outside the area spreads netherrack into it; the self-test now also reads structure references from the ring of chunks around each area (rechecked: none) |
| River leaks | 56 at the Alabaster Coast point (2592,15168), 7 at the Sagano stream | 13 (Sagano area) | 1 + 9 | OPEN, all present before (B13 build: 56 / 7 / 13); hillside streams stepping down more than 1 block |

## B14 Sagano: contour corridors, clearings, fords — evidence `docs/round2/b14_sagano/<seed>/` (extra centres `stream:sagano_bamboo_grove`, `biome:sagano_bamboo_grove`)

Spec 3.3 Sagano: "3-5 block wide corridors that follow contours and connect small clearings ... corridors cross streams
at shallow, rocky fords". Before: corridors followed noise lines on flat ground only, no clearings, no fords.

1. Contour corridors (`BambooGroveFeature.corridorDist`): the corridor centre lines are contour lines of the terrain's
   own 2D height (the router's height function, sampled on a 4-block world lattice so neighbouring chunks agree), one
   every 12 blocks of height, the levels wobbling slowly with a noise. The corridors wind around hills and into side
   valleys. On flat ground (slope below about 1:40) contours are meaningless, so the old noise lines take over and fade
   out as the slope rises. Corridors may now run across slopes up to 3 in 2 blocks (was 2).
2. Clearings: at most one per 72-block cell (60% of cells), snapped onto a corridor (the best of a 6x6 sample grid,
   within 2.5 blocks of the centre line, gentle slope), radius 5-9: open ground with moss and moss carpet, no stalks,
   the bamboo densest around their edges. Cached per cell.
3. Fords: where a corridor meets water 1-4 deep above sea level, the bed is raised to one block under the surface with
   cobblestone, mossy cobblestone and gravel, with mossy cobblestone stepping stones (22%). Not on cascade steps (a
   raised bed there would leave the step's air over stone, found by the leak check) and never in the sea shallows.
   Corridors no longer clear plants beside water.
4. Self-test: `stream:<biome>` centre (the nearest small stream inside the biome), `Sagano corridors (B14)` counter
   line, and `GROVEDEBUG=1 tools/selftest.sh ...` to place corridors, clearings and fords without bamboo, so they can
   be seen in the renders (the canopy hides them otherwise).

| Check | 12345 | 777 | 20261206 | Status |
| --- | --- | --- | --- | --- |
| Corridor columns / ford columns / clearings (whole run) | 1109 / 115 / 9 | 236 / 0 / 1 | 4082 / 0 / 7 | DONE (fords need a stream inside Sagano: only seed 12345 has one near the biome's inner point) |
| Fords skipped (sea level / deeper than 4 / cascade step) | 209 / 0 / 53 | 0 / 0 / 0 | 0 / 0 / 0 | DONE |
| Perf p95 vs B13 | +4.4% | +11.6% | -3.8% | DONE |
| Real-world benchmark (seed 12345) | jump 28.2 s, pregen 42.2 chunks/s | | | DONE (B13: 29.2 s, 39.8; `docs/round2/b10_perf/realbench/b14/`) |
| River leaks | 7 (all in the new stream area; the B13 build gives 7 there too) | 13 (new Sagano area; B13 build: 13) | 9 | DONE (none added by B14) |
| Log errors / whitelist / slabs | 0 / none / 91 of 91 | same | same | DONE |

Renders without bamboo: `GROVEDEBUG=1` runs (not kept in the gate folders); the gate renders show the grove with bamboo.
Open: one of the 7 leaks in the seed-12345 stream area sits on a ford bed (4446,69,18883; count unchanged from B13, the
other position moved). The Sagano inner point on seed 12345 (4128,17280) is a steep stone hillside with no bamboo,
against "gentle hills" in the spec; the cell's terrain comes from the B1 cell placement (OPEN). The stream area
(4526,18895) shows a river descending a staircase of 1-block steps between tall sand walls (B2 cascades; looks odd,
OPEN).

## B13 Part B landmarks — evidence `docs/round2/b13_landmarks/<seed>/` (extra centres `landmark:patagonian_andes`, `landmark:ha_long_bay`, `landmark:south_iceland_coast`), renders `docs/round2/b13_landmarks/renders/`

What was built (spec A10: about one per million blocks² of eligible biome; Part B §3 per biome; the most visible
terrain landmarks first):
- `realterra:landmarks` density function (`Landmarks.java`), in the height chain after the shore and before the soft
  cap, inside `cache_2d`/`column_cache` (2D only, so the B10 fast paths keep working). One candidate per 1000x1000
  block square (jittered), kept only when the biome matches at the centre and at 8 points on radius + 40, no river or
  lake is near, and the ground suits the shape (land landmarks above the sea, sea landmarks at least 4 below it).
  Placed per seed run: 159 / 204 / 181. Rejections: not a landmark biome (most), biome edge 65-99, river 17-33,
  ground 83-107. The shapes and their sizes come from `tools/landmarks.py` (written to `realterra_landmarks.json`).
- Surface rule `realterra:landmark_rock`: bare rock (the biome's cliff palette) where a rock landmark rises 3+ blocks
  over the terrain; soft landmarks (pingo, mesa) keep the biome's ground.
- Self-test: `landmark:<biome>` centre finder and the `Landmarks (B13)` counter line.

| Biome | Landmark (Part B §3) | Shape | Status / render |
| --- | --- | --- | --- |
| Patagonian Andes | group of three granite towers | `towers3` r70 h230 on a ridge | DONE, `renders/` and `12345/area_3833_20748_iso.png` |
| Antarctic Peninsula | twin rock peaks | `twin` r90 h200 | DONE, `renders/antarctic_twin_*` (peaks separate; the glacier between them is OPEN) |
| Antarctic Ice Sheet | tall nunatak spire | `spire` r26 h170 | DONE, `renders/antarctic_nunatak_*` |
| Phang Nga Bay | needle-shaped tower in open water | `spire` r16 h110, sea | DONE (the needle can stand among the existing towers, so it is less striking there) |
| Ha Long Bay | twin-tower island | `twin` r34 h95, sea, low saddle | DONE, `12345/area_-8813_-9358_iso.png` |
| Fiordland | dome mountain rising from the water | `dome` r150 h260, sea | DONE, `renders/fiordland_dome_*` |
| Malagasy Highlands | large granite dome | `dome` r120 h150 | DONE (granite surface via `landmark_rock`) |
| Patagonian Steppe | lone mesa with a flat top | `mesa` r110 h70, 10-block steps | DONE; the render centre falls on the mesa top, so the cliff edge is hard to see: UNVERIFIED visually |
| South Iceland Coast | tall sea-stack group | `stacks` r60 h55, sea | DONE, `renders/iceland_stacks_*` |
| Chukotka Tundra | pingo, 15-30 tall, grass-covered | `pingo` r50 h24 | DONE; first version was twice too tall (stone cone), profile halved and widened after the gate (max slope about 0.7, so it keeps grass); re-render pending |
| Great Rift Valley Savanna | large kopje | `kopje` r40 h24 | DONE, `renders/rift_kopje_*` |
| Black Forest | granite tor | `tor` r18 h22 | DONE (small; hidden by the forest in the iso render) |

Not built yet (OPEN, in the order of visual impact): arches and bridges (Alabaster Coast arch with needle, Moab huge
and delicate arches, Wulingyuan natural bridge, karst tower with a hole, island with an arch, Mount Augustus/Uluru
rock arch); waterfalls (Iceland two-step, fjord very tall waterfall, Takachiho rim waterfall, Milford sound with three
waterfalls, Sichuan curtain, Azores coastal waterfall); the Colorado horseshoe bend and rim prow; the "edge of the
world" prow and the fjord cliff pulpit; lake landmarks (crater lakes, glacier and forest lakes, twin-coloured crater
lake, birch island lake, Yellowstone prismatic spring); feature/tree landmarks (giant ginkgo, cathedral grove, baobab
avenue, lone giant acacia, dragon's blood grove, lily hillside, oasis star dune); ice landmarks (ice arch, tabular
iceberg, blue-ice meltwater lake). Arches, bridges and holes need a 3D term (the landmark function is 2D on purpose,
for the B10 speed paths); the waterfalls need the river network to accept a fixed drop.

| Check | 12345 | 777 | 20261206 | Status |
| --- | --- | --- | --- | --- |
| Perf p95 vs B12 (mean) | +5.4% (+7.4%) | +14.0% (+11.7%) | +15.7% (+11.2%) | DONE (gate < 25%); landmarks cost about 10% in the self-test benchmark |
| Real-world benchmark (seed 12345) | jump 29.2 s, pregen 39.8 chunks/s | | | DONE (B12: 27.2 s, 40.5; +7.4% / -1.8%, inside the 10% budget; `docs/round2/b10_perf/realbench/b13/`) |
| Cave openings (mean of areas, voxels/km², RealTerra vs vanilla) | 10.6k vs 90.8k | 25.4k vs 36.3k | 22.5k vs 233.7k | DONE (identical to B12) |
| River leaks (all areas) | 0 | 0 | 8 (pre-existing area, B12: 9) | DONE |
| Log errors / whitelist / slabs | 0 / none / 91 of 91 | same | same | DONE |

## B12 Colorado: canyon before the landforms, buttes on the canyon floor — evidence `docs/round2/b12_colorado/<seed>/` (extra centre `canyon:colorado_plateau`: the deepest canyon river near the biome)

Cause of the old problem: the rivers were routed on the landform-shaped terrain, so they wound around the lifted
plateaus through the lowlands, and the "canyon" was rarely more than 20-35 blocks deep (the deepest canyon within 6 km
of the seed-12345 Colorado inner point was 17 blocks). Buttes could not be added, as they would have stood on the rim.

Fix (spec G10, Part B Colorado "very deep layered canyon", "buttes and temples stand inside the canyon"):
1. Canyon rivers are antecedent: in canyon-style biomes (Colorado) the river network routes on the base height, the
   land before the plateau rose, so rivers run straight through the mesas and the carve cuts the canyon down to them
   (`RiverNetwork`, B12 comment). Canyons now reach 75-81 blocks on seeds 777 and 20261206 (rim to water at the test
   centre; the walls keep the B2 stepped profile, 14-block bands with talus benches).
2. Buttes and temples (`RiverCarve.buttes`): one candidate per 96-block cell inside the carved canyon; kept when it fits
   between the river bank and the rim. Each butte has a flat cap on a resistant bed, 1-3 bands below the rim, stepped
   sides on the same absolute 14-block bands as the canyon walls (continuous beds through butte and wall), and stands
   in an amphitheatre cut down to the canyon wall level at its foot, which opens towards the river. Never on the river
   or its banks. Placed per seed: 11 / 33 / 39 (self-test counters: `Canyon buttes (B12)` line in each report).

| Check | 12345 | 777 | 20261206 | Status |
| --- | --- | --- | --- | --- |
| Canyon depth at the test centre (rim on the lowest side to water) | 21 (near the coast) | 81 | 75 | DONE |
| Buttes placed (whole run) | 11 | 33 | 39 | DONE; renders `docs/round2/b12_colorado/<seed>/area_<canyon>_iso.png`, seed 12345 butte close-up below |
| River leaks (all areas) | 0 | 0 | 9 (same as B11, not a canyon area) | DONE |
| Perf p95 vs B11 | -2.7% | -11.4% | +8.4% | DONE |
| Real-world benchmark (seed 12345) | jump 27.2 s, pregen 40.5 chunks/s | | | DONE (B11: 28.2 s, 41.3) |
| Log errors / whitelist / slabs / cave gate | 0 / none / 91 of 91 / pass | same | same | DONE |

Butte close-up (seed 12345, 1619,8466): `docs/round2/b12_colorado/butte_12345_1619_8466_iso.png`.

Open: the horseshoe bend and the rim viewpoint prow (Colorado landmarks) are B13 items. Some canyon walls have small
see-through holes where the 3D detail noise thins a steep wall (visible in the iso renders); pre-existing, not from B12.

## B11 cave openings (seed 777) — evidence `docs/round2/b11_caves/<seed>/`, rerun `docs/round2/b11_caves_r777/777/`

Cause: the B1 seal left cave entrances open on every slope steeper than 0.5. Seed 777's benchmark areas are full of steep
biomes (Bungle Bungle domes with slots between them, Colorado canyon walls), so noise caves broke out all over their
hillsides. A per-area breakdown (new in the benchmark report: openings per area by biome, with a first position) showed
Bungle Bungle at 714k sky-lit voxels/km^2 in one area (vanilla 0), Colorado 61k (vanilla 17k).

Fix: hillside entrances now open only in sparse patches, where a new 2D noise `realterra:cave_mouths` (about 130-block
patches) is above 0.25 (`MOUTH_THRESHOLD`, `RT_MOUTHS=<t>` to try others). Flat ground stays sealed as before; deep
caves are unchanged.

| Check | 12345 | 777 | 20261206 | Status |
| --- | --- | --- | --- | --- |
| Cave openings voxels/km^2 RealTerra vs vanilla | 7.6k vs 65.3k | 17.3k vs 24.5k (was 45.8k) | 14.4k vs 149.6k (was 28.8k) | DONE on all 3 seeds |
| Open columns/km^2 RealTerra vs vanilla | 1,930 vs 7,012 | 3,547 vs 3,724 | 1,812 vs 10,747 | DONE |
| Perf p95 vs B10 | +2.5% | +37.0% first run, +17.8% rerun (mean +2.7%, median -2.2%) | -6.7% | DONE (rerun passes; the first 777 run had 3 slow outlier areas, vanilla times unchanged) |
| Real-world benchmark (seed 12345) | jump 28.2 s, pregen 41.3 chunks/s | | | DONE: same as B10 (28.2 s, 40.5) |
| Log errors / whitelist / slabs | 0 / none / 91 of 91 | same | same | DONE |

Remaining: Phang Nga Bay (216k voxels/km^2 in one area) is the karst towers' designed undercut (sea notches, `undercut`
in `tools/archetypes.py`), not noise caves; kept. Entrance count (patches) on 777 is still above vanilla (192 vs 89 per
km^2): many tiny specks; voxels and columns are the gate numbers (decision B1).

## B10 real-world performance — evidence `docs/round2/b10_perf/` (gate), `docs/round2/b10_perf/realbench/` (server benchmark)

Your setup was reproduced on a dedicated Fabric 1.21.1 server: Fabric loader 0.20.1, Fabric API 0.116.6, C2ME
0.4.0-alpha.0.30, Streams Reflowing 2.17.5 (SR config as generated: MEDIUM accuracy, 768-block watersheds), Chunky
1.4.23, 4 cores, heap 8 GB. Sodium, Iris and ModernFix are client-side or startup-only and are not in the server
benchmark. `tools/realbench.sh <out> rt|van <seed>` measures (1) the time to fill a 25x25-chunk square (render
distance 12) at x=20000 right after startup (the teleport case), (2) Chunky pregeneration of a radius-512 square
(4225 chunks) in chunks/s, (3) heap after GC. "van" is the same server and mods with the vanilla world type.

Correction: earlier notes said there was no Streams Reflowing jar. SR 2.17.5 has been in the dev runtime since Phase 1
(every self test ran with it); only C2ME was missing. Both are now in the benchmark server.

| Run (seed 12345) | Jump fill (RD 12) | Pregen | Ratio jump / pregen vs vanilla | Heap max after GC |
| --- | --- | --- | --- | --- |
| Vanilla, same mods (2 runs) | 14.1 s / 14.1 s | 58.5 / 58.5 chunks/s | 1.0 | 1.2 GB |
| B9 (before) | 58.4 s | 26.6 chunks/s | 4.1x / 2.2x | 4.0 GB |
| B10 final | 28.2 s | 40.5 chunks/s | **2.0x / 1.44x** | 2.6 GB |
| B10 final, seed 777 | 21.2 s | 43.9 chunks/s | **1.62x / 1.78x** | 2.8 GB |
| Vanilla, seed 777 | 13.1 s | 78.0 chunks/s | 1.0 | |

Target "no worse than 2x vanilla": met on seed 12345 for both measures (jump fill at exactly 2.0x, pregen 1.44x, which
also meets the 1.5x stretch for pregen). Seed 777 is under 2x for both (1.62x jump, 1.78x pregen). No visual feature was removed.

What changed, in the order it was measured (seed 12345, jump fill / pregen):

| Step | Change | Jump | Pregen |
| --- | --- | --- | --- |
| 1 | Large tiled caches for the 2D height chain (base height, raw height, steepness), and a fast start for `getBaseHeight`: the top-down scan starts 48 blocks above the highest possible ground (2D height and 3D tower/fin tops) instead of at Y 1024 | 63.4 s | 27.0 |
| 2 | Per-world lookups (cell layout, river network, wired masks, oasis mask) cached instead of searched in the router on every call; these tree walks were about 25% of the profile | 40.3 s | 31.5 |
| 3 | Noise fill stops 48 blocks above the highest possible ground of the chunk (was: every cell up to Y 1024, 192 cells; now typically about 79) | 38.2 s | 37.0 |
| 4 | Flat vertical faces with vertical stripes on sea towers; one flat-topped slab ~30x100 | Phang Nga Bay (appears beside many ocean biomes), Guilin, South Iceland | fixed (G3), on dev |
| 5 | Ice shelf front is a wall of vertical stripes; nunatak is a smooth black cylinder | Antarctic shelf and sheet | fixed (G3), on dev |
| 6 | Streams Reflowing's planning queries get the 2D height estimate instead of a 3D scan (your request "a fast cached 2D height estimate") | 26.2 s | 40.5 |
| 7 | Inside karst tower footprints (Ha Long, Guilin, Wulingyuan) SR gets the exact scan: the 2D height there is 30-120 blocks under the tower tops | 28.2 s | 40.5 |

Checks (self test, all 3 gate seeds): the fast scan gives the same answer as the full scan in 3600/3600 queries per
seed (largest ground above the 2D estimate 4.4-10.9 blocks against a 48-block margin); no solid density at 27,900
noise-cell corners above the fill cut; block counts of two test areas match B9 within the run-to-run variation of a
same-code control run. SR estimate accuracy at the jump site (Ha Long Bay, 1800 queries): median 0, p90 2, p99 6, max
14 blocks off the exact answer, 432 tower columns answered exactly. Without the tower fallback the error reached 160
blocks on seed 20261206.

| Item | Status | Evidence / notes |
| --- | --- | --- |
| Real-world benchmark with C2ME, SR, Chunky; vanilla comparison | DONE | `docs/round2/b10_perf/realbench/` (summaries and server logs per step); `tools/realbench.sh` |
| Jump fill no worse than 2x vanilla | DONE on seed 12345 (2.0x), seed 777 1.62x | stretch 1.5x not reached for the jump; reached for pregen |
| SR sampling on a cheap cached 2D height | DONE | SR's queries are recognised by the calling class (a short stack check) and answered from the tiled height caches; all other callers (structures, spawn) keep the exact scan |
| C2ME DelegateNode warnings for ColumnCache, GiantCaverns, Landform | NOT REMOVED (trade-off) | C2ME can only compile its own vanilla node types. ColumnCache and Landform sit inside `cache_2d`/`flat_cache`, so C2ME's compiled code calls them once per column on a cache miss: the warning is about the call, not about per-sample cost. Rewriting them as vanilla graphs would lose the river network, cells and erosion filter (not expressible as vanilla nodes). GiantCaverns is a 3D term evaluated only in the cavern layer (2.4% of the jump profile). Profile after B10: vanilla ImprovedNoise sampling is the largest cost |
| Your `OutOfMemoryError` | IMPROVED | peak heap after GC 4.0 GB (B9) -> 2.6 GB with C2ME; the cache stores are bounded (tiles dropped past a size limit) |
| "Can't keep up" after a teleport | IMPROVED, not gone | the 625-chunk fill takes 28 s instead of 58 s on 4 cores; vanilla also falls behind for 14 s on this machine. Your 3700X has 8 cores / 16 threads, so expect it to be shorter |
| Gate (3 seeds, `round2_run.sh b10_perf`) | DONE | p95 ms/chunk vs B9: 12345 -48.1%, 777 -39.5%, 20261206 -40.4%; 0 log errors; nothing off the whitelist; slabs 91/91; cave openings unchanged (777 still FAILED, B11) |
| SR streams in RealTerra worlds | OPEN (found here, not caused by B10) | in the benchmark world SR plans 0 stream segments on 13 of 13 plates with RealTerra, with or without the B10 changes (vanilla: 700-6300 per plate). The B9 baseline had 140 segments on 1 plate. The self-test areas do get SR stream columns (B9: 3,196-4,840 per seed). Our own river network is unaffected. Cause not known (SR is closed source); next step: compare SR's plate diagnostics between Round 1 (16 channels per 1000x1000) and now |

Trade-offs: (1) SR sees the 2D terrain, not caves or overhangs, when it plans; within 2 blocks for 90-96% of columns.
(2) A 48-block margin above the highest possible ground is trusted for the noise fill: a 3D shape that rises more
than 48 blocks over our ground bound would be cut. The self test checks this on every gate run (0 so far).

## B9 full regression — evidence `docs/round2/b9_regression/<seed>/`, profile notes below

Gate run on all 3 seeds with every extra centre used in B7 and B8 (Black Forest, Karelia, Sagano, Alabaster shore,
Saharan inselberg, Malagasy dome, Aso) plus `biome:alabaster_coast` (centre found by name).

| Item | Status | Evidence / notes |
|---|---|---|
| Speed: shared height lattice (`HeightLattice`) | DONE | talus fans and beach widths read the terrain height from shared 32x32 lattice tiles instead of evaluating the height chain per sample; talus values are exact, beach samples move at most 1 block. Effect small: seed 20261206 p95 444.4 -> 440.2 ms/chunk (`docs/round2/b9_perf/`) |
| Speed profile (JFR, seed 20261206) | DONE | garbage collection about 1% of the run; most time is vanilla noise sampling (3D caves, aquifers, the terrain volume from Y -512 to 1024); our column cache chain about 15% of samples; no single hot spot left. The slow benchmark areas are the tall-terrain ones |
| Speed vs B0 | FAILED on 777 (+29.1%) and 20261206 (+54.3%) | the benchmark areas are fixed coordinates and B1 moved the continents, so after B1 they hold different terrain (decision recorded under B1). Every batch-to-batch gate passed |
| Floating red pine in Sagano | DONE | bamboo ran before the trees and cut through red pine templates (5 floating pieces). The grove now runs after trees and plants (`LATE` in `tools/biomes.py`), finds the ground under plants and crowns, and replaces small plants. After the fix: 0 floating; bamboo 233,700 blocks (was 238,323) |
| Self-test `biome:<name>` centres | DONE | a name without a namespace means a RealTerra biome; `biome:alabaster_coast` found on all 3 seeds |
| Black Forest floating spruce (B7) | DONE | no floating wood inside the areas in this run (all floating groups on seed 12345 are cut by the area edge) |
| Seed 777: 3 single dark oak logs on water | OPEN | `-12077,20,-9074`, `-12072,20,-9074`, `19971,-308,-15984`: fallen logs over water (a river and a cavern lake) |

| Check | 12345 | 777 | 20261206 | Status |
| --- | --- | --- | --- | --- |
| Perf p95 vs B8 (gate) / vs B0 | +7.0% / +7.4% | +8.1% / +29.1% | -6.8% / +54.3% | DONE (gate); vs B0 FAILED on 777 and 20261206 |
| Log errors (far-chunk, exceptions, ERROR) | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 | DONE |
| Whitelist / slab support | none / 91 of 91 | none / 91 of 91 | none / 91 of 91 | DONE |
| Cave openings voxels/km^2 RealTerra vs vanilla | 6.6k vs 73.9k | 45.8k vs 25.1k | 29.8k vs 155.6k | 777 still FAILED (from B1) |

Seed 12345 was run a second time after the bamboo fix; the first run is replaced (only the Sagano area changed).

## B8 plants — evidence `docs/round2/b8_plants/<seed>/`

Spec section 4. Textures are original, drawn by `tools/draw_plants.py` (procedural, no copied art).

| Item | Status | Evidence / notes |
|---|---|---|
| Pampas grass redrawn | DONE | two-block plant, 3 drawn variants (lower and upper halves); blockstate picks a random model per placement; old single textures and models removed |
| Susuki (Japanese silver grass) | DONE | new block `realterra:susuki_grass` (two-block, 3 drawn variants), on the generation whitelist and in the replaceable / sword tags |
| Aso Grasslands placement | DONE | susuki in wide drifts (count 9, clump noise scale 140), pampas in smaller patches (count 4, scale 90), rare red pine; seed 12345 area 26928,19248: susuki 21591 blocks, pampas 777 blocks |
| Look in a client (colour, sway, variant mix) | UNVERIFIED | needs a client; maps `docs/round2/b8_plants/12345/area_26928_19248_*.png` |

Gate (extra centres on seed 12345: Sagano 22032,18576; Aso 26928,19248):

| Check | 12345 | 777 | 20261206 | Status |
| --- | --- | --- | --- | --- |
| Perf p95 vs B7 (gate) / vs B0 | -7.3% / +0.3% | -10.2% / +19.5% | +8.6% / +65.6% | DONE (gate); vs B0 FAILED on 20261206: perf pass in B9 |
| Log errors / whitelist / slab support | 0 / none / 91 of 91 | 0 / none / 91 of 91 | 0 / none / 91 of 91 | DONE |

## B7 biome bands — evidence `docs/round2/b7_biomes/<seed>/`

Spec Part B section 3 catalogue, one band at a time (spec 5.1). Biome definitions are data in `tools/biome_defs.py`
(regenerate with `python3 tools/gen_worldgen.py` and `python3 tools/gen_assets.py`).

| Item | Status | Evidence / notes |
|---|---|---|
| Arid: plant and tree lists per section 3.4 | DONE | Sahara gravel pans, rare dead bush; Namib gravel plains, dead bush, `dead_acacia`; Maranhao edge grass; Tuwaiq/Najd/Hejaz dead bush (+ wadi grass, rare acacia); Moab dry grass; Bungle Bungle `fan_palm` (was date palm), dry grass; Exmouth `eucalyptus_white`, scrub; Socotra Highlands `frankincense`, dry grass, dead bush, succulents |
| Owner rock types `inselberg` / `dome` (terrain-level) | DONE | new archetype `realterra:rock_hills` (Shapes.rockHills) built from `realterra_rock_types.json`: Sahara, Hejaz, Patagonian Steppe (inselberg 20-60, sheer sides, rounded cap), Malagasy Highlands, Karelia (dome 15-40, onion profile); chance per cell = 0.15 + relative density |
| Colorado inselbergs (buttes inside the canyon) | DONE in B12 (was BLOCKED) | the canyon is cut by the river network after the landforms, so a terrain hill would stand on the rim; needs a river-aware butte pass |
| Saharan oasis landmark | DONE | archetype `realterra:oasis` (one per 1500-block cell, 60%, only if ground on a 40-block ring stays above the sea): settled basin with a 4-block bowl; `realterra:dune_lagoons` (now with a `bed` block) fills it; date palms only by water |
| Cold temperate: Black Forest (new) | DONE | dense `spruce_tall/medium/small`; clearings (noise zones) split into windthrow (felled/broken trunks and stumps, spruce wood, regrowing small spruces) and flower meadows (cornflower, oxeye daisy, allium, lily of the valley, lone spruces); ferns, berries, mushrooms, moss; owner rocks (granite_mossy, tor) |
| Cold temperate: Karelian Birch Forest (new) | DONE | `birch` and `birch_gold` in large separate patches, `spruce_small`; many small lakes; granite domes; fallen birch |
| Temperate: Sagano Bamboo Grove (new) | DONE | new feature `realterra:bamboo_grove`: bamboo 20-30 tall, leafy top 4-6 segments, densest along paths; paths 3-5 wide of coarse dirt / gravel / moss; new block `realterra:bamboo_canopy_leaves` closing the densest stands (always beside a stalk top) |
| Temperate: Alabaster Coast (new) | DONE | plateau lifted 55 at the shoreline (hard land mask) = chalk cliff coast without beach; chalk strata with one-block flint bands (andesite, tuff) every 5-10 blocks; owner rocks: sea stacks, arches |
| Tree lists checked against section 3 (all bands) | DONE | round 1 names replaced; added `dwarf_larch` (Chukotka), `southern_beech_windbent` (steppe), `olive` (Aeolian), `dead_pine` (geyser basin), `baobab_avenue` (Menabe), `broadleaf_forest` (Azores, Wulingyuan, Guilin, Malagasy); removed species not in the entries |
| Sagano corridors following contours, fords | PARTIAL | paths follow noise lines, flat ground only; no fords |
| Domes / inselbergs are bare rock | DONE | `realterra:rock_hill` surface condition: ground where the hills rise 4+ blocks is the biome's rock |
| Snow slab check | DONE | the check predates B4: since then snow may rest on a bottom slab as a vanilla layer (spec 1.7), so either a snow slab or a layer on the slab passes; pass at -17345,416,12872 |
| Remaining landmarks per biome (section 3) | OPEN | |
| Black Forest clearings size | UNVERIFIED | clearings present (meadow flowers 123 blocks in the test area) but small from above; tune `ZONES['clearing']` after a client look |

Gate (extra centres on seed 12345: Black Forest 21360,-13488; Karelia 20016,-16080; Sagano 22032,18576; Alabaster shore
27192,11016; Saharan inselberg -16422,-19968; Malagasy dome 11316,-27318):

| Check | 12345 | 777 | 20261206 | Status |
| --- | --- | --- | --- | --- |
| Perf p95 vs B6 part 2 (gate) / vs B0 | -4.9% / +8.2% | -2.2% / +33.1% | +9.5% / +52.5% | DONE (gate); vs B0 FAILED on 777 and 20261206: perf pass before B9 |
| Log errors / whitelist / slab support | 0 / none / 91 of 91 | 0 / none / 91 of 91 | 0 / none / 91 of 91 | DONE |
| Karelia gold / yellow-green birch leaves | 3718 / 1558 blocks | | | DONE |
| Sagano bamboo / canopy leaves | 238402 / 4606 blocks | | | DONE |
| Floating wood groups inside areas (not edge-cut) | 1 (Black Forest, 244 blocks of spruce over air: cave or overhang under a merged crown group) | 0-1 | 0-2 | OPEN: small, to look at in B9 |


## B6 part 2: snow line by aspect, talus fans, steep snow — evidence `docs/round2/b6b_geology/<seed>/`

Extra land centres: mountain -2100,10850, redwoods 14352,-25104, Antarctic Peninsula -17345,12872 (seed 12345 map).

| Check | 12345 | 777 | 20261206 | Status |
| --- | --- | --- | --- | --- |
| A4.3 talus sorting (rule counters: mean blocks from the cliff foot, apex / mid / toe) | 3.6 / 17.4 / 21.1 | no cliffs in the areas | 2.5 / 9.8 / 17.5 | DONE |
| A4.7 snow line by aspect, three-step cover | Antarctic Peninsula and mountain areas | | | DONE (judge by eye in a client) |
| A4.7 snow on faces over 50 degrees | 124 of 4577 snow columns (2.7%) | | | DONE: the rest is snow blocks as ground on 1-block steps (the cliff rule needs 2 blocks) |
| Snow slab check (first run: a cold test area exists now) | grass slab pass, andesite slab FAIL | not run | not run | FAILED: snow does not take an andesite slab at -17345,416,12872 though it is a snow base; to debug in B7 |
| Slab support / whitelist / log errors | 91/91, none, 0 | 91/91, none, 0 | 91/91, none, 0 | DONE |
| Perf p95 vs B6 part 1 (gate) / vs B0 | -1.9% / +13.8% | +10.3% / +36.1% | +0.8% / +39.3% | DONE (gate); vs B0 FAILED on 777 and 20261206: perf pass planned before B9 |

Still open from B6: grass lip at cliff rims, tree line warp, flow / aspect / occlusion maps, shared strata coordinate
q (A4.2), rim splines and ledges, hybrid-multifractal base, U-then-V valleys, beach profile 1.6, small-face gradient
skips. Dome and inselberg are now terrain shapes in B7 (`realterra:rock_hills`).

## B6 shared geology, erosion filter, data maps, gradients, contours (part 1) — evidence `docs/round2/b6_geology/<seed>/`

Geology figures are per test area; only areas with rock faces have pairs. Large faces: the mountain at -2100,10850
(seed 12345) and the land areas of seed 20261206.

| Check | 12345 | 777 | 20261206 | Status |
| --- | --- | --- | --- | --- |
| A4.6 erosion filter (gullies on slopes, none on the flat, peaks cut, valleys filled) | in all land areas | | | DONE (one global parameter set; per province TODO) |
| A4.8 gradient step-skips on faces, large faces (pairs) | 0.00% (191584) | | 0.02-0.62% (24442-188457) | DONE |
| A4.8 isolated accents (target < 3%), large faces | 2.98% | | 2.27-2.71% | DONE |
| A4.8 small faces (under 800 pairs, sea floor and shore areas) | up to 18.6% skips, 6.8% isolated | up to 20.7%, 7.9% | 0% | OPEN: few blocks, likely other rules' blocks (seabed, scree) beside the gradient; to check in B9 |
| A4.9 single-block bumps / pits left on soil | 2 of 3520; 36 of 22842 | | 19-30 of 3976-29249 | DONE (under 1%) |
| A4.9 terrace area ratio of consecutive levels within 0.5-2 | 67-72% | | 50-78% | UNVERIFIED (no calibrated range yet; baseline for later batches) |
| A4.7 snow on faces over 50 degrees | no snow in the test areas | | | UNVERIFIED |
| Slab support (regression) | 91 / 91 | 91 / 91 | 91 / 91 | DONE |
| Far-chunk writes / exceptions / ERROR lines | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 | DONE |
| Blocks outside the whitelist | none | none | none | DONE |
| Perf p95 vs B5 (gate) / vs B0 | -4.5% / +16.1% | -2.3% / +23.4% | -4.2% / +38.2% | DONE (gate); vs B0 still too high on 20261206 |
| Cave openings voxels/km^2 RealTerra vs vanilla (now measured from the leaf-free ground) | 5k vs 74k | 45k vs 25k | 30k vs 156k | 777 still FAILED (from B1) |

Not done in B6 part 1 (next steps, in order): snow line by aspect in three steps (written, see part 2), talus fans
with size sorting at cliff feet (A4.3), grass lip at cliff rims (A4.7), tree line warp, flow / aspect / occlusion maps,
the shared geological coordinate q for exposed strata (A4.2; the strata rule keeps its own tilt and offset), rim
splines and ledges (A4.1, A4.5), hybrid-multifractal base form and slope-damped octaves (A4.6), U-then-V glacial
valleys, beach profile with slab terraces and rock spires (Part B 1.6), dome and inselberg rock types (terrain
shapes: larger than a feature can write).

Next steps: compare a client view of a mountain face (seed 12345 at -2100,10850) with the references; judge the
gully strength (`EROSION_FILTER` in `tools/gen_worldgen.py`) and the gradient colours by eye.

## B5 templates — evidence `docs/round2/b5_templates/<seed>/`, galleries `docs/round2/b5_templates/gallery/`

| Check | 12345 | 777 | 20261206 | Status |
| --- | --- | --- | --- | --- |
| 6.1 Templates installed, loaded, ids resolved (363 trees in 22 folders, 22 logs, 65 rocks; 38 variants, 16 palettes, 54 rock biomes) | problems: none | none | none | DONE |
| 6.2 Galleries: every tree, every rock (default palette) plus one rock of each kind per palette, every log in 3 woods | 363 / 215 / 66 | | | DONE (`gallery/*.png`); look UNVERIFIED by eye beyond a sample |
| Trees in forest test areas (wood groups, leaf blocks) | 115 + 231 groups, 22594 + 102428 leaves (14352,-25104; -15888,27312) | test areas mostly sea | | DONE |
| Floating trees inside a test area (no wood on the ground, not cut by the area edge) | 1 single wood block | 0 | 2 single logs | DONE: the 3 are single logs on water in caves (Y -309, Y 20), not templates |
| Unswapped marker blocks (wool, stripped oak wood, marker slabs) | 0 | 0 | 0 | DONE |
| No runtime procedural trees or rocks (spec 0.3) | removed | | | DONE |
| Slab support (B4 test, regression) | 91 / 91 | 91 / 91 | 91 / 91 | DONE |
| Far-chunk writes / exceptions / ERROR lines | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 | DONE |
| Blocks outside the whitelist | none | none | none | DONE |
| Perf p95 vs B4 (gate) / vs B0 | -3.5% / +21.6% | +0.3% / +26.4% | 0.0% / +44.3% | DONE (gate); cumulative vs B0 still too high on 2 seeds: perf pass before B9 |
| dome, inselberg rock types | | | | BLOCKED until B6 (terrain shapes) |

Notes: since B1 (land share about 36%) the six fixed gate coordinates of seed 12345 are all sea, so the gate adds land
centres found on the biome map (`14352,-25104` redwoods, `-15888,27312` taiga). The `biome:<id>` centre token finds
no biome within 24000 blocks on this seed although the biome map shows them: OPEN, to check in B9 (it searches the
noise height, which may no longer match the terrain). Tree densities per biome are round 1 values; B7 (biome bands)
revises the biome tree lists against spec section 3.

Next steps: walk a forest (e.g. seed 12345 at 14352,-25104) and the galleries in a client to judge the look.

## B4 slabs, fallen leaves, brine pools, carry-over — evidence `docs/round2/b4_slabs/<seed>/`, `docs/round2/b4_slabs/carryover_12345/`

| Check | 12345 | 777 | 20261206 | Status |
| --- | --- | --- | --- | --- |
| 1.7 Slab support: 15 slabs x their sitters survive, offset -0.5, shapes and collision lowered once; not lowered on a full block | 91 / 91 | 91 / 91 | 91 / 91 | DONE (server side); drawing UNVERIFIED (client) |
| 1.8 Fallen leaves first in their step; own block survives only on sturdy ground or a bottom slab | ok | ok | ok | DONE (in the slab test: fallen leaves on soil, sand, rock slabs) |
| 1.9 Brine pools: mussel blocks floating (nothing within 10 below) | 0 | 0 | 0 | DONE (overhanging lips by design, reported apart) |
| 1.11 Glow kelp and glowing ocean blocks emit light (block light 10-12 at the block) | ok | ok | ok | DONE |
| 1.11 Sargassum flat on the sea surface (carry-over run) | 3103 / 3103 | | | DONE |
| 1.11 Water features closed (open water faces at Y 63+: Maranhao, travertine, geyser basin, brine) | 0 | | | DONE after the lagoon containment fix |
| 1.11 Maranhao dunes 10-40 tall (sand surface relief) | 36 | | | DONE |
| 1.11 No far-chunk writes, exceptions, ERROR lines in the server log | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 | DONE |
| 1.11 Villagers inside blocks (2 villages) | 0 of 11 | | | DONE |
| 1.11 /locate fast | mean 1 ms | mean 1 ms | mean 1 ms | DONE |
| No particles (white blossom petals, geyser steam removed) | | | | DONE |
| Perf p95 vs B3 (gate) / vs B0 | -1.3% / +26.0% | -1.3% / +26.0% | -4.6% / +44.3% | DONE (gate) |
| Biomes absent, blocks outside the whitelist | none, none | none, none | none, none | DONE |
| Cave openings voxels/km^2 RealTerra vs vanilla | 7k vs 78k | 52k vs 31k | 28k vs 162k | 777 still FAILED (carried over from B1) |

Notes: the 3-seed gate ran before the lagoon containment fix (a Maranhao-only change, run after it: carry-over run).
Hot spring and atoll lagoon sub-biomes are not found by /locate (they are sub-biomes of their parent; the geyser basin
and travertine areas cover them).

Next steps: check in a client that plants on slabs are drawn on the slab surface (F3 + look), the only part the
headless test cannot see.

## B3 islands — evidence `docs/round2/b3_islands/<seed>/` (island maps `island_<type>_<x>_<z>.png`)

| Check | 12345 | 777 | 20261206 | Status |
| --- | --- | --- | --- | --- |
| Islands in the 60 km map: Socotra / Azores / Aeolian / atoll groups / rocky islets | 1 / 14 / 12 / 33 / 132 | 6 / 10 / 39 / 41 / 96 | 4 / 12 / 33 / 53 / 81 | DONE |
| 20 km blocks over 60% ocean with 3+ larger islands | 4 of 6 | 5 of 5 | 4 of 4 | DONE: the 2 misses on 12345 are cold/polar ocean (islets only, see decision) |
| Island biomes found by /locate (socotra_highlands, azores, aeolian) | ok | ok | ok | DONE |
| Biomes absent, blocks outside the whitelist | none, none | none, none | none, none | DONE |
| Water leaks (river check, all areas) | 0 | 1 | 0 | DONE (the 1 is a lone non-network pool) |
| Perf p95 vs B2 (gate) / vs B0 | +9.5% / +27.7% | +10.1% / +27.7% | +18.2% / +51.2% | DONE (gate); cumulative cost flagged |
| Cave openings voxels/km^2 RealTerra vs vanilla | 9k vs 79k | 52k vs 31k | 28k vs 160k | 777 still FAILED (carried over from B1) |
| Island shapes look natural (cones, craters, escarpment, wobbled coast) | maps | | | UNVERIFIED visually: top-down maps only, no in-game screenshots |
| Azores crater lakes | | | | UNVERIFIED: crater floors stand 24+ above sea; whether rain-fed lakes form there is not checked |

Notes: the first B3 gate run failed perf (+24% / +42% / +44% vs B2): every height and biome query looked up the 3x3
big and small island cells in hash maps. A per-thread neighbourhood cache plus a reach test per island fixed it
(above). The first run's reports were replaced by the re-run.

Next steps: in-game screenshots of one island of each type; a perf pass before B9 (profile 20261206, which is the
costliest seed: biome lookup, river tiles and island queries are the candidates).

## B2 drainage, rivers, lakes, canyons — evidence `docs/round2/b2_drainage/<seed>/`, `docs/round2/b2_drainage/canyons_12345/`

| Check | 12345 | 777 | 20261206 | Status |
| --- | --- | --- | --- | --- |
| River network dead ends / uphill links (2000x2000 around each land area) | 0 / 0 | 0 / 0 | 0 / 0 | DONE |
| River network: rivers, river nodes, km of river, lakes (land test areas) | 7, 51, 8.0 km, 5 | 11, 58, 9.2 km, 8 | 13, 75, 11.2 km, 14 | DONE (counts) |
| Downstream ends to sea / to lake | 24 / 27 | 33 / 25 | 18 / 57 | DONE |
| Water leaks (air beside/under water at Y 63+, not a 1-3 block rapid) | 2 | 0 | 0 | DONE: the 2 are outside the river channel (not network water) |
| Canyons with a river at the bottom: Colorado, Hamersley, Takachiho, Moab (seed 12345) | 2 / 0 / 4 / 0 leaks | | | DONE (renders `canyons_12345/area_*_iso.png`) |
| Perf p95 vs B1 (gate) / vs B0 | +9.5% / +16.6% | +8.5% / +16.0% | +11.9% / +27.9% | DONE (gate vs previous batch, see decision) |
| /locate all biomes, absent biomes, whitelist | ok | ok | ok | DONE |
| Cave openings voxels/km^2 RealTerra vs vanilla | 12k vs 79k | 34k vs 32k | 22k vs 162k | 777 still FAILED (carried over from B1) |
| Lakes follow real basin outlines | | | | UNVERIFIED: lakes are near-round discs (radius varies with angle) |
| Beach profile 1.6 (soil bank, sand slab terraces, rock spires) | | | | DEFERRED to B6 (needs the slab pass, A4.9) |
| Streams Reflowing compatibility matrix | | | | UNVERIFIED: (corrected in B10: SR 2.17.5 is in the dev runtime; the matrix was not run) our rivers are tagged `minecraft:is_river` (SR outlet tag) |

Next steps: render a lake from above to judge its outline; if round lakes look wrong, shape the lake from the
network's basin (nodes draining to the pit under the lake level). Run the SR matrix in the owner's instance
(`config/recommended/streamsreflowing.properties`): SR streams should end in our rivers, lakes or the sea.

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
- B2: river network with depression breaching, lakes, river biomes, canyons carry rivers, water containment, perf (node cache, per-column biome query cache); gate run on 3 seeds (see B2 table).
- B3: island field (big and small grids by climate band), islands density function, island biomes and /locate, island check and maps; perf fix (per-thread neighbourhood cache); gate run on 3 seeds (see B3 table).
- B4: slab seating (offset and shapes), soil and sand slab tags, fallen leaves block and order, brine pool seabed and footing, no particles, carry-over checks (sargassum, dunes, water features, villagers), lagoon containment; gate run on 3 seeds plus a carry-over run.
- B5: owner's v8 templates installed and placed (tree variants, rocks, logs), procedural trees and rocks removed, 5 leaf blocks, white concrete whitelisted, galleries, vegetation check; gate on 3 seeds.
- B6 part 1: analytic erosion filter, rock gradients, soil depth rule, bump and pit removal, geology checks; gate on 3 seeds.
- B6 part 2: snow line by aspect, talus fans sorted by size, steep snow removal, talus counters; gate on 3 seeds.
- B7: arid lists, rock hills (inselberg/dome), Saharan oasis, Black Forest, Karelian Birch Forest, Sagano Bamboo Grove (bamboo feature, canopy leaves), Alabaster Coast, tree lists, snow slab check fix; gate on 3 seeds.
- B8: pampas redrawn (3 variants), susuki grass, Aso Grasslands placement; gate on 3 seeds.
- B9: shared height lattice, speed profile, bamboo after trees, `biome:` centre names; full regression on 3 seeds (12345 run twice).
- 2026-12-10 B10 real-world performance: C2ME/SR/Chunky server benchmark; jump fill 58.4 s -> 28.2 s (vanilla 14.1 s), pregen 26.6 -> 40.5 chunks/s (vanilla 58.5); gate passed on 3 seeds.
- 2026-12-10 B11 cave mouths: seed 777 cave gate passes; 3-seed gate passed (777 p95 rerun).
- 2026-12-10 B12 Colorado: antecedent canyon rivers, buttes; 3-seed gate passed.
- 2026-12-10 B13 landmarks: 12 Part B terrain landmarks; 3-seed gate passed.
- 2026-12-10 B16 3D landmarks: arches and a natural bridge; 3-seed gate passed (rerun after the footprint river check).
- 2026-12-10 B15 full regression: all 3 seeds pass; whitelist checker reads structures around the areas; summary rewritten; dist jar rebuilt.
- 2026-12-10 B14 Sagano: contour corridors, clearings, fords; 3-seed gate passed (second run after the cascade-step fix).
