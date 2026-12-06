# Round 1, item 3: Streams Reflowing stream counts

Seed 12345, no C2ME (dedicated test server: Fabric API, Streams Reflowing 2.17.5, RealTerra only), SR config as shipped.
Five fixed 400x400 areas (25x25 chunks) around 0,0; 3000,-2000; -4000,5000; 6000,6000; -7000,-3000.
Counted by `SelfTest.streamCheck`: water columns that SR marked as a stream or river biome (any height), and channels
(4-connected groups of at least 24 such columns). Before = commit 95b13d3 (climate bands), after = current build (cells).

| | land columns | stream columns | channels | stream columns per 1000x1000 | channels per 1000x1000 | SR plates planned | stream segments | empty plates |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| before | 423,138 | 104 | 0 | 130 | 0 | 21 | 22,920 | 11 |
| after | 660,970 | 5,556 | 13 | 6,945 | 16 | 21 | 37,702 | 1 |

Per area (after): 0,0: 6 channels per 1000x1000 / 15,000 stream columns; 3000,-2000: 50 / 11,569; -4000,5000: 0 / 0
(arid: Saharan-type biomes plan dry beds); 6000,6000: 13 / 5,094; -7000,-3000: 13 / 3,063.

Findings
- Plates logging `segs=0 lakes=0` (shape hash `cbf29ce484222325`, the hash of nothing) are plates with almost no land:
  their SR-D0055 land count is under 1,000 of ~37,000 cells. In the old layout many test areas were ocean or coast.
- SR planned streams in the old build too, but almost none of them ended as water. Likely cause (not proven, SR is closed source): the old climate router reported
  near-dry humidity over most land, and SR keeps only `wetnessDryFloor` (10%) of its water in dry climates. The new
  router reports each biome's own humidity (its downfall), so wet biomes get full streams and deserts few.
- "SubBiomeSource through a substituted climate sampler" (SR-D0302/0305) is a diagnostic: SR asks the biome source with
  shifted climate values to choose the river biome it marks streams with. Our biomes do not depend on those values, so
  it gets the same biome back and uses `minecraft:river`. Harmless.
- SR config knobs that matter: `wetnessMultiplier` (more and wider streams), `wetnessDryFloor` (water kept in dry
  biomes), `growDensity` (lower = more tributaries), `minStreamLength`. Defaults kept.
