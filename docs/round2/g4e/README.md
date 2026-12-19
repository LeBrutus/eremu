# G4e and G4f: biome identity, trees and water

Owner review `docs/round2/RealTerra_Fix_Round_G4.md` §7 (biome identity), §9 (trees) and §10 (water). G4f was done
on the same branch because the water seal and the tree fixes touch the same biomes.

## Biome identity (§7)

| Biome | What was wrong | Change |
| --- | --- | --- |
| Alabaster coast | flooded: the 60-block terrace step rounded coastal land under the sea, and the mesa tiers left patches unlifted | a single 55-block plateau (no tiers, 5-block steps), held to the coastline by its mask: grassy top, chalk cliff into the sea |
| Takachiho gorge | the gorge was ~20 blocks deep: the biome sat on low ground, so the 50-block cut was capped near the sea | the biome now stands on a 60-block plateau; the gorge is ~60 blocks deep with basalt-lined walls (`before_after/takachiho_section.png`) |
| Rice terraces (Mu Cang Chai, Northern Thai) | a square grid of dry strips along chunk edges ("waffle") | paddies follow a smooth value noise (curved cross-bunds); tread columns topped with gravel or rock now get grass; border columns are judged by their computed tread height (`before_after/terraces_mcc.png`: edge wet share 0.43 -> 0.56, inside 0.54 -> 0.57) |
| Norwegian fjords, Fiordland | the 300-block trough ended in a sheer underwater wall at the cell edge | the trough shallows over 500 blocks |
| Menabe | not red enough | red sand ground with coarse dirt patches |
| Siberian and Chukotka tundra | no ponds | lakes on Siberian tundra, Chukotka lakes twice as common |
| South Iceland | boulders on the black beach | boulders removed |
| Colorado, Moab | "Socotra trees": juniper leaves had the same dark teal as dragon's blood leaves | juniper leaves are sage green |
| Guilin | orange foliage everywhere | green broadleaf, a few autumn trees |

Checked and not changed: geyser basin (pools, sinter), Colorado canyon river. The "cyan blocks" in the Iceland and
Norway renders were the renderer's random colour for black sand, not a world problem (fixed in `tools/face_render.py`).

Deep sea (§7, `deep/`): sections and bathymetry from the seed 12345 world. Mariana trench reaches about Y -330; the
Emperor seamounts rise to near the surface; the Great Blue Hole is a shaft ~100 wide and ~300 deep through reef at Y 46,
with vertical walls. Open: the Mid-Atlantic Ridge is a flat floor near Y -250 with one scarp and no central rift.

## Trees (§9)

New gate `tools/tree_gate.py`: every tree feature placed in a biome is mapped to its species and checked against
`realterra_tree_species.json`. Fixed before it passed: cottonwood in Colorado, red pine in the Japanese lily fields,
the small jungle templates (they read as acacias) in Ha Long, Mu Cang Chai and the Northern Thai terraces.
Result (`tree_gate.txt`): 77 placements, 0 outside their species lists, PASS.

## Water (§10)

- Water faces: new gate `tools/water_gate.py` counts still water at Y >= 62 with air beside it (a standing water wall).
  New pass `WaterSeal` at the start of the light step, when all eight neighbours have their features: such a block
  becomes the bank material beside or under it; air on this chunk's edge with still water across the border is filled
  with that water's bed. The slab pass no longer removes a bump that holds water.
  20 areas of seed 12345, r240: 20,240 faces before, 811 after a first heightmap-based seal, 0 now (PASS).
- Lakes: an ellipse of the same area (1.3-2.2 times longer than wide, random axis) with six harmonics for bays and
  points, instead of near-circles; basins must be 14 deep (was 6) to hold a lake, so fewer lakes string along rivers.
- Rivers: every river edge now bends at least 7% of its length to one side (up to 20%). The self test reports
  `River bends`: river edges within 8000 blocks, and how many never leave their straight chord by 4% of their length.
  Straight-river gate on the final code (60k map self test, river edges within 8000 blocks): 12345: 818 edges,
  least bend 0.075, 0 straight; 777: 1022 edges, least 0.081, 0 straight; 20261206: 1440 edges, least 0.075,
  0 straight (PASS). A first version (minimum meander only) left 23 and 28 straight edges on 12345 and 777: the
  Hermite curve through the node tangents can bow against the meander and cancel it, so the meander now bends the
  same way as that bow.

## Regression (`docs/round2/g4e/`, 3 seeds, r6 areas, 60k maps)

0 far-chunk writes, 0 exceptions, 0 ERROR lines, no blocks outside the whitelist on all three seeds. The run
compiles per seed and the meander fix landed between seeds, so the River bends lines of 12345 and 777 in their
reports are from the first version; the figures above are the reruns on the final code.

Open: Mid-Atlantic Ridge has no central rift; Chukotka ponds are hard to see at this scale (above-sea water in
the test area 19,500 -> 28,700 columns).
