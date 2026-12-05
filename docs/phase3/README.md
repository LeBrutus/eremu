# Phase 3 report: First biome set

Test world: seed `12345`, chunk radius 4 around each biome. The test searched outward from 0,0 for each biome's first
"inner point": a point where that biome and its 8 neighbours 96 blocks out are all the same biome, and for land biomes
the ground is above sea level. Command:

```
tools/selftest.sh 12345 4 "65536:64" "biome:realterra:norwegian_fjords;biome:realterra:saharan_erg;biome:realterra:colorado_plateau;biome:realterra:aso_grasslands;biome:realterra:great_rift_valley_savanna;biome:realterra:chukotka_tundra;biome:realterra:monterey_kelp_forest;biome:realterra:abyssal_plain"
```

Full scan: [report.txt](report.txt). `*_iso.png` are isometric cut-away renders of the generated blocks, `*_top.png`
top-down maps of the same areas. `*_iso_seabed.png` is the same view with water and sea ice removed and a blue tint
that deepens with depth (made automatically when over 30% of the area is water).

## Built

| Item | Where |
| --- | --- |
| Climate layout for every spec biome (polar / cold / temperate / hot bands, arid vs tropical by humidity, coast vs inland by continentalness, mountains by erosion, rare biomes as small overlay slots) | `tools/biome_layout.py` |
| Overlap resolution: where two climate slots overlap, the one listed later wins, and the earlier slot is cut into boxes around it (67 slots become 132 boxes, with no overlaps in 200k random samples). Vanilla picks arbitrarily between overlapping slots, which would hide the rare overlays | `tools/gen_worldgen.py` `resolved_layout()` |
| Coast line: land biomes start at continentalness −0.13 (Y 46), and the shelf oceans own the band from −0.19 (Y 10) to −0.13. Before this, land biomes such as Chukotka and the fjords covered open sea | `biome_layout.py` |
| 8 biomes, data-driven: climate, colours, ground palette, cliff palette, strata, boulders, large rocks, small stones, water lakes, tags (vanilla `is_*`, `c:`, `cobblemon:`, structures) | `tools/biome_defs.py`, `tools/biomes.py` |
| Biome borders dithered in the ground cover: a ±40 block noise jitter on the biome lookup for surface rules, so ground blocks do not change along a straight line | `worldgen/surface/DitheredBiomeCondition.java` |
| Biomes not built yet use vanilla stand-ins in their climate slots (Phase 5) | `biome_layout.STAND_IN` |
| Feature order: biome feature lists are sorted by a topological order of all vanilla biomes, so there is no feature-order cycle | `biomes.vanilla_feature_rank()` |
| Removed from all built biomes: springs (Streams Reflowing owns surface water), desert well and fossils (not natural blocks) | `biomes.REMOVE` |
| Great Rift Valley: lone acacias, about one per three chunks, instead of vanilla savanna density | `realterra:sparse_acacia` |

| Biome | Ground | Cliffs / rock | Stand-in vegetation until Phase 5 |
| --- | --- | --- | --- |
| Chukotka Tundra | grass with moss, coarse dirt and podzol patches, water lakes | andesite, stone, cobblestone; moss on wet ledges | sweet berries, taiga grass |
| Norwegian Fjords | grass with podzol and moss patches | stone, andesite, tuff, mossy cobblestone (from 42°) | spruce, birch, large ferns |
| Aso Grasslands | grass | andesite, tuff, stone | tall grass, plains flowers |
| Saharan Erg | sand | sandstone, no scree | none |
| Colorado Plateau | red sand with coarse dirt patches | terracotta strata (red, orange, white, brown, …) | dead bushes, badlands trees |
| Great Rift Valley Savanna | grass with coarse dirt patches | granite, andesite, stone | lone acacias, tall grass |
| Monterey Kelp Forest | gravel with stone, andesite and sand patches | stone, andesite, tuff | kelp, seagrass |
| Abyssal Plain | deepslate with gravel and tuff patches | deepslate, tuff, basalt | none |

## Checks

| Check | Result |
| --- | --- |
| Loads, no errors | Pass (0 exceptions in the log) |
| Each biome found and generated | All 8, see table below |
| One-block steps smoothed | 98.6–99.7% on land areas |
| Natural block whitelist | Only `chest` and `spawner` (vanilla dungeons), `bee_nest` and `netherrack` (ruined portal) remain outside it, as in Phase 2. Fossils and desert wells are now removed. Village hay and mineshaft planks were spill just outside their structure piece boxes, so the scan now counts blocks within 2 blocks of a piece as part of the structure |
| Biome size (64 km map, 64-block pixels) | Median *extent* (bounding box) 2.1–4.7 km for the 8 built biomes, inside the 2,000–5,000 target. The median "across" (√ area) is 1.2–2.6 km, because regions are irregular and every fragment ≥ 64 px counts. `biomeScale` in config stretches all of them |
| Timing | 393 ms/chunk average on this 4-core container (spawn and test chunks together, includes Streams Reflowing). The performance budget is checked against vanilla in Phase 7 |

| Biome | Test point | Surface Y | Images |
| --- | --- | --- | --- |
| Norwegian Fjords | −3072, 768 | 68–127 | ![](norwegian_fjords_iso.png) |
| Saharan Erg | −17184, 16512 | 24–96 | ![](saharan_erg_iso.png) |
| Colorado Plateau | 7104, −7392 | 53–101 | ![](colorado_plateau_iso.png) |
| Aso Grasslands | 576, −480 | 65–166 | ![](aso_grasslands_iso.png) |
| Great Rift Valley Savanna | −3072, −14688 | 85–134 | ![](great_rift_valley_savanna_iso.png) |
| Chukotka Tundra | −12960, −7104 | 28–78 | ![](chukotka_tundra_iso.png) |
| Monterey Kelp Forest | 1056, −1728 | sea | ![](monterey_kelp_forest_iso_seabed.png) |
| Abyssal Plain | −4992, 2688 | sea | ![](abyssal_plain_iso_seabed.png) |

Overview: [biome map](biome_map_64km.png) ([legend and region sizes](biome_map_64km_legend.txt)) and
[height map](height_map_64km.png), 64 × 64 km around 0,0.

## Notes

- The landforms (fjord troughs, mesas and canyons, dunes) are Phase 4 archetypes. These Phase 3 images show the
  base terrain only, so the fjords are forested hills and the Colorado Plateau and Sahara are fairly flat.
- Vegetation is vanilla stand-ins until the new plants and tree templates in Phase 5.
- Fixed during this phase:
  - Vanilla's water-lake feature reads biomes up to 2 chunks away when its origin is offset inside the chunk, which
    crashes generation. Vanilla only places lava lakes, so it never hits this. Chukotka's water lakes are now placed
    at the chunk corner.
  - The self-test now searches for dry land for land biomes, and renders the seabed for water areas.
- The climate layout has small gaps (mostly in the hot band). Vanilla's multi-noise picks the nearest slot there, so
  no area is left without a biome. The gaps are closed as the remaining biomes are built in Phase 5.
