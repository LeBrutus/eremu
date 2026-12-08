# Test feedback round 1: report

Test worlds: dedicated server with Fabric API, Streams Reflowing 2.17.5 and RealTerra only (no C2ME), `tools/selftest.sh`.
Seed 12345 for the screenshots; seeds 777 and 20261206 for the extra maps. Full reports: [report_12345.txt](report_12345.txt),
[report_777.txt](report_777.txt), [report_20261206.txt](report_20261206.txt). Screenshots: `shots/` (`_iso` = 3D view of a
176x176 area, `_top` = top-down, 3 px per block). Coordinates are block x,z in seed 12345.

## Results

| # | Item | Result | Evidence |
| --- | --- | --- | --- |
| 1 | Biome placement | Cells replace the climate bands. 0 same-biome borders in 328k sampled (each seed). Every 3000-block walk crosses at least 5 biomes (4,000 walks per seed). All 59 cell biomes on every seed, found by /locate. | `maps/`, [coverage.md](coverage.md), reports |
| 1 | /locate | Mean 0.4–0.8 s, worst 2.9–5.4 s (radius 6400, from 0,0). Was 3–5 s per call. The worst are the rarest biomes; a biome lookup reads one cell, so a lookup that finds nothing scans the full radius. | reports |
| 2 | Beaches | Every land coast gets a beach 4–12 blocks wide, matched to the biome. Black sand by South Iceland now runs into Streams Reflowing's river mouths too (new bank styles). Aso has a sand beach. Saharan Erg ends in a smooth beach, no spits. | shots 06, 07, 08 |
| 3 | Streams Reflowing | Before: 0 channels and 130 stream columns per 1000x1000. After: 16 channels and about 6,900 stream columns. Empty `segs=0` plates are plates with almost no land. The "substituted climate sampler" line is harmless. | [streams.md](streams.md) |
| 4 | Colorado Plateau | Canyons 100–150 blocks deep with layered terracotta walls and stepped ledges. Flat floor at Y 80 with our own river (Y 79) and grass banks. Juniper and pinyon scrub, dry grass, dead bushes; grass, ferns and cottonwoods by the water. | shots 01, 02 |
| 5 | Socotra Coast | Rocky: stepped limestone benches, calcite and diorite outcrops, boulders. Dragon's blood and new frankincense trees (wood blocks and bark slabs only). Cactus, dead bushes, dry grass, succulent shrubs. | shot 03 |
| 6 | Sargasso Sea | New `realterra:sargassum` floating block in clumps and long lines. | shot 05 |
| 7 | Glow kelp | Kelp and stem emit light 10. Measured: light 10 at the kelp, 7 three blocks away. Glowing coral emits 10, tube worms 12. | report_12345 (`glow` lines) |
| 8 | Water features | Hot springs only in their biome, on flat ground, with a closed rim: 2 of the 11 nearest candidates pass. Travertine pools only in their biome, every water block held. Waterfalls only within one biome. | shots 10, 11 |
| 9 | Maranhao Dunes | Dune ridges 20–40 blocks tall on a plain just above sea level, with lagoons in the hollows. | shot 04 |
| 10 | Log errors | Vanilla large dripstone removed from the cavern biome; our cavern spikes stay inside their chunk window. Boulders, trees, slab smoothing, lakes and travertine pools are kept out of structure boxes (plus a margin). 3 villages, 25 villagers: 0 inside blocks. | shots 12, 13, reports |

## Open points

- C2ME was not in the test, so the far-chunk dripstone warning is fixed at its cause but not re-tested with C2ME.
- The villager deaths you reported were in your world (another seed). Here, three villages had no buried villagers.
- The Norwegian Fjords shot (09) is a low part of that coast. A thin strip of sand lies at the waterline, though fjords are meant to meet the sea as cliffs.
- /locate for the rarest biomes can still take 3–5 s when the nearest one is far away.
- Generation speed in the test areas is 80–250 ms per chunk. Performance work is paused as you asked.
