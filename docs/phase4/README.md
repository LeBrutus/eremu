# Phase 4 report: Landform archetypes

Test world: seed `12345`, chunk radius 4 (144 × 144 blocks) around one test point per archetype, plus a 3 km height map
(`AREAMAP=3072:6`) around each point. Command:

```
AREAMAP=3072:6 tools/selftest.sh 12345 4 "65536:64" "mask:00_plateau_canyon_colorado_plateau;mask:05_dunes_saharan_erg;mask:07_dunes_maranhao_dunes;peakof:09_u_valley_norwegian_fjords;peakof:10_cones_hokkaido_volcanic_plain;mask:13_domes_bungle_bungle_range;peakof:14_towers_patagonian_andes;mask:15_contour_terraces_northern_thai_rice_terraces;peakof:17_gorge_takachiho_gorge;mask:20_atoll_maldivian_atolls;mask:21_ice_shelf_antarctic_ice_shelf;mask:22_pillars_wulingyuan_pillars;mask:23_pillars_ha_long_bay"
```

Test point types: `mask:` is the first "mask core" found searching out from 0,0 (mask ≥ 0.9 there and ≥ 0.6 at 8
points 48 blocks out). `peakof:` is the point where that archetype changes the height most, within the mask.

Full scan: [report.txt](report.txt). Image kinds: `*_iso.png` isometric cut-away of the generated blocks,
`*_iso_seabed.png` the same with water removed, `*_section.png` a vertical slice through the middle of the area,
`*_map_height.png` a 3 × 3 km shaded height map (blue = below sea level).

## Built

| Item | Where |
| --- | --- |
| Climate masks: each archetype instance gets a 0..1 mask built from its biomes' climate slots, fading out over a small band at the slot edges. All landforms are gated by their mask, so they blend into neighbouring biomes instead of stopping at a line | `density/ClimateMask.java`, `tools/archetypes.py` |
| 11 landform kinds, 24 instances across the spec's archetype table (parameters per biome in one table) | `density/archetype/Shapes.java`, `tools/archetypes.py` `INSTANCES` |
| 2D landforms are chained onto the base height; 3D pillars are max-combined into the final density after caves, so caves never riddle a pillar | `tools/gen_worldgen.py` |
| Landform features, placed in every Overworld biome and gated by the archetype masks: gorge floor water, rice paddy water on terrace treads, basalt column clusters | `feature/GorgeWaterFeature.java`, `TerracePaddyFeature.java`, `BasaltColumnsFeature.java`, `placement/LandformMaskFilter.java` |
| Even climate spread: the climate noises are bell-shaped, so the climate extremes (polar, hot, very wet or dry) were rare. A `realterra:uniform` transform maps temperature and humidity to an even spread (5/50/95 percentiles now −0.89 / 0.07 / 0.92) | `density/Uniform.java` |
| Soft cap on height: peaks bend smoothly towards the top of the world (knee at Y 880, limit 990) instead of being clipped flat | `density/SoftCap.java` |
| Performance: column caches shared across the noise router (vanilla deduplicates them by equality), cell caches for the cellular landforms, warp computed once per point | `density/ColumnCache.java`, `WarpedNoise.java`, `archetype/Landform.java` |

| Kind | Instances (biomes) | Shape |
| --- | --- | --- |
| plateau_canyon | Colorado Plateau, Tuwaiq Escarpment, Hejaz Wadis, Hamersley Gorges, Exmouth | Terraced mesas and buttes with strata steps, canyons cut into the plateau |
| dunes | Sahara, Namib, Maranhão (base below sea level, so the hollows fill as lagoons), Socotra | Linear and crescent dunes: gentle upwind face, steep slip face; base terrain flattened first |
| u_valley | Norwegian Fjords, Fiordland | Flat-floored, steep-walled troughs flooded by the sea, land between them lifted (wall tops capped near Y 540) |
| cones | Hokkaido, Icelandic Highlands, Southern Alps | Volcanic cones with summit craters, one chance per ~2 km cell |
| domes | Bungle Bungle Range | Clusters of beehive domes |
| towers | Patagonian Andes | Granite towers rising from ridges |
| contour_terraces | Northern Thai and Mu Cang Chai rice terraces | Contour-following steps, with paddy water on the treads |
| gorge | Takachiho, Hamersley, Icelandic Highlands | Narrow winding slot gorges 30–120 blocks deep, with water on the floor |
| atoll | Maldives | Reef rings around lagoons |
| ice_shelf | Antarctic ice shelf | Flat shelf at ~Y 70 ending in a cliff over the sea |
| pillars (3D) | Wulingyuan, Ha Long Bay, Phang Nga Bay, South Iceland coast | Sandstone-pillar forests on land, undercut limestone stacks at sea |

## Checks

| Check | Result |
| --- | --- |
| Loads, no errors | Pass (0 exceptions in the log) |
| Each archetype found and generated | 12 of 13 test points; Maranhão's mask is a small rare overlay and has no core within 40 km of 0,0 on this seed. Its dunes use the same code as the Sahara with different parameters |
| One-block steps smoothed | 87.3–100% per area. The lowest is Ha Long Bay, which has only 268 steps, mostly on the sand tops of the narrow sea stacks; the other areas are 97.5% or more |
| Natural block whitelist | Only `chest` and `spawner` (vanilla dungeons) remain outside it. `packed_mud` is now whitelisted: it is Streams Reflowing's stream bank block in dry climates. Mineshaft chains and village foundations were spilling just outside their piece boxes; the scan now counts 8 blocks below each piece and 16 above mineshaft corridors as part of the structure |
| Height range | Y −290..948 over the 64 km map; the soft cap keeps every peak below Y 990 |
| Timing | 374 ms/chunk average on this 4-core container (271–539 per area; includes Streams Reflowing). Phase 3 was 393 ms/chunk before the archetypes; the caches more than paid for the extra shapes |
| Memory | Heap 0.8–2.7 GB during the test (8 GB limit); one set of column caches per world |

| Archetype | Test point | Height in 3 km map | Images |
| --- | --- | --- | --- |
| Colorado Plateau (plateau/canyon) | −2880, 12864 | 60–939 | ![](colorado_plateau_iso.png) [map](colorado_plateau_map_height.png) [section](colorado_plateau_section.png) |
| Saharan Erg (dunes) | 4704, 4800 | −17–128 | ![](saharan_erg_iso.png) [map](saharan_erg_map_height.png) |
| Norwegian Fjords (U-valley) | −3392, 8800 | −265–911 | ![](norwegian_fjords_iso.png) [map](norwegian_fjords_map_height.png) [section](norwegian_fjords_section.png) |
| Hokkaido (cones) | −17264, −17120 | 64–591 | ![](hokkaido_cones_iso.png) [map](hokkaido_cones_map_height.png) [section](hokkaido_cones_section.png) |
| Bungle Bungle (domes) | 7680, 22944 | 64–926 | ![](bungle_bungle_domes_iso.png) [map](bungle_bungle_domes_map_height.png) |
| Patagonian Andes (towers) | 1312, −1424 | −136–849 | ![](patagonian_towers_iso.png) [map](patagonian_towers_map_height.png) [section](patagonian_towers_section.png) |
| Northern Thai rice terraces | −4704, −13920 | 43–827 | ![](thai_rice_terraces_iso.png) [map](thai_rice_terraces_map_height.png) |
| Takachiho (gorge) | −3920, 11008 | −226–931 | ![](takachiho_gorge_iso.png) [map](takachiho_gorge_map_height.png) [section](takachiho_gorge_section.png) |
| Maldives (atolls) | −3648, 17568 | −219–144 | ![](maldivian_atolls_iso_seabed.png) [map](maldivian_atolls_map_height.png) |
| Antarctic ice shelf | −10272, 7104 | −211–104 | ![](antarctic_ice_shelf_iso.png) [map](antarctic_ice_shelf_map_height.png) |
| Wulingyuan (pillars) | −5664, −13632 | 64–908 | ![](wulingyuan_pillars_iso.png) [section](wulingyuan_pillars_section.png) |
| Ha Long Bay (sea stacks) | −4512, 17856 | −217–162 | ![](ha_long_bay_iso_seabed.png) [map](ha_long_bay_map_height.png) [section](ha_long_bay_section.png) |

The 3 km maps take in neighbouring biomes too, so their height ranges include nearby mountains and ocean.

Overview: [biome map](biome_map_64km.png) ([legend and region sizes](biome_map_64km_legend.txt)) and
[height map](height_map_64km.png), 64 × 64 km around 0,0.

## Notes

- The isometric renderer shows thin vertical gaps in very tall, narrow shapes (the Wulingyuan pillars, the fjord
  walls). The sections show these are solid; the gaps are a drawing artefact.
- Several landforms are larger than the 144-block test area (a dune is ~250 blocks from crest to crest, a cone
  ~2 km across), so the iso images show part of one; the 3 km height maps show the pattern.
- Where the Sahara reaches the coast, the dune ridges carry on into the sea as long sandy spits. Dune fields
  normally lie inland, so this is rare; it can be tuned when the coast biomes are built in Phase 5.
- Fixed during this phase:
  - Fjord walls rose up to Y 990; the lift between troughs is now capped (wall tops near Y 540).
  - Hokkaido had no cones (cone centres landed outside the mask); each cell now picks its best point inside it.
  - Caves riddled the Wulingyuan pillars; pillars are now applied after the caves.
  - Basalt columns stood free on ridge tops in Takachiho; off the beach they now only fill up against higher ground.
- Not done yet: the archetype features are attached to the biomes built so far; the remaining biomes get theirs in
  Phase 5, when they are built. The Phase 3 biome sizes will be re-measured then, since the even climate spread
  changes them.
