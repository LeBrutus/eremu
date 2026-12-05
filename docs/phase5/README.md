# Phase 5 report: Remaining land biomes

Test world: seed `12345`. One test area of 7 × 7 chunks (112 × 112 blocks) at the first inner point of every land biome
searching out from 0,0, plus a 64 × 64 km biome and height map. Command:

```
tools/selftest.sh 12345 3 "65536:64" "biome:realterra:chukotka_tundra;biome:realterra:norwegian_fjords;...(all 47 land biomes)"
```

Full scan: [report.txt](report.txt). Overview: [biome map](overview_64km_biome.png) ([legend](overview_64km_biome_legend.txt)),
[height map](overview_64km_height.png).

## Built

| Item | Where |
| --- | --- |
| Owner answers in the spec (dungeons, snow slab, lagoons, Guilin, Moab, names) | `docs/SPEC.md` |
| Snow slab: worldgen keeps snow layers; at runtime, snow falling on a smoothing slab swaps it for a snow slab that remembers the slab and turns back into it when it melts | `block/SnowSlabBlock.java`, `mixin/ServerLevelSnowMixin.java` |
| Dungeons kept; their chests and spawners count as structure blocks in the whitelist scan | `debug/SelfTest.java` |
| New blocks: 5 woods with logs, wood and bark slabs; 8 leaves (white blossom leaves drop petals); pampas, golden tall grass, red spider lily, tundra shrubs, spinifex, rice; gold and red fallen leaves | `tools/blocks.py`, `block/` |
| Tree generator for 19 species; 6 signature species from templates (8 rotations and mirrors); `/realterra tree` and `/realterra treefactory` | `worldgen/tree/`, `debug/TreeFactory.java`, `tools/trees.py` |
| Guilin Karst: valley floors squashed flat, then rounded, dome-topped towers with a flared foot | `Shapes.flatten`, `Shapes.pillars` (`dome`, `flare`) |
| Moab Red Rock Country: parallel sandstone fins in 3D, broken into staggered segments, with arches cut through some | `Shapes.fins` |
| Interdune lagoons (Maranhão): each hollow fills to its rim minus one, above sea level, never joined to the sea; white sand beds; only water and sand are placed | `feature/DuneLagoonsFeature.java` |
| 37 new land biomes, the 4 transition biomes and the hot spring sub-biome: ground, cliff rock, trees, plants, water and fog colours, tags | `tools/biome_defs.py` |
| Altitude zones per band (montane rock patches; alpine grass, moss and scree; nival snow, ice and rock); trees thin out through the montane zone and stop at the alpine line | `tools/biomes.py` `ZONE_*`, `placement/AltitudeFilter.java` |
| Clumped ground cover: plant patches follow a world-seeded noise, so pampas, lilies and golden grass form fields with clearings | `placement/NoiseMaskFilter.java` |
| Fallen logs with moss carpet in forest biomes | `feature/FallenLogFeature.java` |
| Waterfalls set into cliff and gorge faces, scaled by `waterfallDensity` | `feature/WaterfallFeature.java` |
| Hot springs (geyser basin): water, then light blue, yellow, orange and brown terracotta rings stepping up to calcite flats; each pool is a `rocky_mountain_hot_spring` sub-biome with vivid blue water; geysers have a magma vent and steam (client display ticks only) | `feature/HotSpringFeature.java`, `biome/HotSpring*.java`, `mixin/client/GeyserSteamMixin.java` |
| Travertine pools (Sichuan): chains of pools stepping down the valley, each held by a calcite dam, calcite beds | `feature/TravertinePoolsFeature.java` |
| Rice plants in the terrace paddies | `tools/biome_defs.py` (rice patches on paddy water) |

## Checks

| Check | Result |
| --- | --- |
| Loads, no errors | Pass (0 exceptions in the log) |
| Every land biome generates | All 47 found and generated. The hot spring sub-biome is too small for the biome search (pools are 8–40 blocks); its pool shows in the geyser basin area |
| Natural block whitelist | Pass: nothing outside it. Streams Reflowing's dry-climate river banks used packed mud; our bank styles now ship as a built-in data pack, because mod data loads before Streams Reflowing's and its files won |
| One-block steps smoothed | 98–100% in most areas. Lower: Redwoods 75%, Sichuan 80%, Scandinavian Taiga 85% (steps under big tree trunks, fallen logs and travertine dams) |
| Snow slab | Pass (slab turns into a snow slab and back) |
| Timing | 527 ms/chunk over 2,303 chunks in small areas; 455 ms/chunk in 81-chunk areas (Phase 4: 374). The extra time is the trees, plant patches and the new features |

## Biomes

Height is the surface Y range in the test area; Steps is the share of one-block steps smoothed. The renderer colours
blocks by map colour, so all leaves show green (gold ginkgo and autumn leaves included).

| Biome | Test point | Height | Steps | Image |
| --- | --- | --- | --- | --- |
| **Polar** | | | | |
| Chukotka Tundra | -1440, -1440 | 70–105 | 98.9% | ![](chukotka_tundra.png) |
| Antarctic Ice Sheet | -4704, 96 | 66–97 | 100.0% | ![](antarctic_ice_sheet.png) |
| Antarctic Ice Shelf | -10272, 7104 | 62–112 | 100.0% | ![](antarctic_ice_shelf.png) |
| Antarctic Peninsula | -1440, -384 | 55–115 | 100.0% | ![](antarctic_peninsula.png) |
| Siberian Tundra | -960, -960 | 56–101 | 100.0% | ![](siberian_tundra.png) |
| **Cold** | | | | |
| Norwegian Fjords | -1056, 2400 | 246–294 | 100.0% | ![](norwegian_fjords.png) |
| South Iceland Coast | 16608, 2880 | 112–175 | 99.3% | ![](south_iceland_coast.png) |
| Icelandic Highlands | -192, -192 | 344–431 | 100.0% | ![](icelandic_highlands.png) |
| Patagonian Andes | 768, -192 | 153–347 | 100.0% | ![](patagonian_andes.png) |
| Patagonian Steppe | 3744, -3648 | 62–70 | 100.0% | ![](patagonian_steppe.png) |
| Fiordland | -1248, 1056 | 223–362 | 100.0% | ![](fiordland.png) |
| Southern Alps | -10752, 10752 | 43–219 | 99.9% | ![](southern_alps.png) |
| Hokkaido Volcanic Plain | -17184, -17088 | 527–595 | 100.0% | ![](hokkaido_volcanic_plain.png) |
| Scandinavian Taiga | -2880, 3744 | 57–105 | 84.9% | ![](scandinavian_taiga.png) |
| Patagonian Forest | 288, -288 | 154–262 | 98.9% | ![](patagonian_forest.png) |
| **Temperate** | | | | |
| Aso Grasslands | 768, 960 | 148–198 | 100.0% | ![](aso_grasslands.png) |
| Takachiho Gorge | -288, 3168 | 85–263 | 99.8% | ![](takachiho_gorge.png) |
| Japanese Ginkgo Forest | -960, 4608 | 94–183 | 93.7% | ![](japanese_ginkgo_forest.png) |
| Japanese Lily Fields | -288, 2304 | 26–107 | 99.8% | ![](japanese_lily_fields.png) |
| Rocky Mountain Geyser Basin | 384, 6432 | 104–136 | 100.0% | ![](rocky_mountain_geyser_basin.png) |
| Rocky Mountain Lakes | 1056, 576 | 147–334 | 99.9% | ![](rocky_mountain_lakes.png) |
| Northern California Redwoods | -3552, -10368 | 28–174 | 75.0% | ![](northern_california_redwoods.png) |
| Guilin Karst | -3072, -10656 | 39–87 | 96.1% | ![](guilin_karst.png) |
| Wulingyuan Pillars | -5760, -13632 | 82–397 | 99.6% | ![](wulingyuan_pillars.png) |
| Sichuan Travertine Lakes | -4320, 10848 | 66–99 | 80.1% | ![](sichuan_travertine_lakes.png) |
| **Arid** | | | | |
| Saharan Erg | 4512, 4704 | 38–113 | 100.0% | ![](saharan_erg.png) |
| Colorado Plateau | -2304, 12768 | 81–146 | 99.7% | ![](colorado_plateau.png) |
| Namib Coast | 3840, 2880 | 51–78 | 100.0% | ![](namib_coast.png) |
| Maranhão Dunes | 8352, -10080 | 18–86 | 100.0% | ![](maranhao_dunes.png) |
| Tuwaiq Escarpment | -960, -13056 | 14–74 | 96.7% | ![](tuwaiq_escarpment.png) |
| Najd Rocky Desert | 3936, 2112 | 2–121 | 98.5% | ![](najd_rocky_desert.png) |
| Hejaz Wadis | -9120, 12768 | 237–467 | 98.9% | ![](hejaz_wadis.png) |
| Moab Red Rock Country | -2016, 13440 | 141–229 | 99.3% | ![](moab_red_rock_country.png) |
| Bungle Bungle Range | 7488, 22656 | 111–204 | 99.9% | ![](bungle_bungle_range.png) |
| Hamersley Gorges | 1248, 15936 | 97–154 | 100.0% | ![](hamersley_gorges.png) |
| Exmouth Peninsula | -2016, 16704 | 86–111 | 100.0% | ![](exmouth_peninsula.png) |
| Socotra Highlands | 8160, 18432 | 163–236 | 100.0% | ![](socotra_highlands.png) |
| Socotra Coast | 7488, -10848 | 44–80 | 100.0% | ![](socotra_coast.png) |
| Sahel Scrub | -1344, -12576 | 71–108 | 100.0% | ![](sahel_scrub.png) |
| Kimberley Scrubland | -864, 15360 | 59–133 | 99.4% | ![](kimberley_scrubland.png) |
| **Tropical** | | | | |
| Great Rift Valley Savanna | -2592, -12576 | 59–109 | 98.9% | ![](great_rift_valley_savanna.png) |
| Menabe Baobab Plains | 7104, -13920 | 39–92 | 100.0% | ![](menabe_baobab_plains.png) |
| Malagasy Highlands | -8544, 12960 | 44–240 | 99.8% | ![](malagasy_highlands.png) |
| Northern Thai Rice Terraces | -4800, -13920 | 95–155 | 99.5% | ![](northern_thai_rice_terraces.png) |
| Mu Cang Chai Terraces | 15552, -15648 | 156–376 | 100.0% | ![](mu_cang_chai_terraces.png) |
| Ha Long Bay | -4608, 17760 | 55–189 | 99.2% | ![](ha_long_bay.png) |
| Phang Nga Bay | 11904, 14400 | 47–186 | 99.6% | ![](phang_nga_bay.png) |

Landform close-ups: [Guilin towers](guilin_towers.png), [Moab fins and arches](moab_fins.png),
[Maranhão lagoons](maranhao_lagoons.png). Tree contact sheets: [baobab](trees_baobab.png), [date palm](trees_date_palm.png),
[coconut palm](trees_coconut_palm.png), [red pine](trees_red_pine.png).

## Needs your decision

- **Maranhão dune shape.** With the dunes as they were (parallel ridges with crest gaps), the hollows between them were
  open channels that drained, so almost no lagoon could form. I gave the Maranhão dunes the barchanoid network the real
  place has: a second, lower set of ridges crossing the first, flat floors between dunes and unbroken crests. Height
  range and base level are unchanged (nothing goes below sea level), and the lagoon feature itself still places only
  water and sand. If you want the original dune shape back, lagoons will be rare.
- **Hot spring layout.** Pool positions are a fixed position hash (the biome source has no world seed), so they sit at
  the same places in every world; the climate still decides where the geyser basin is.

## Notes

- Not done: Maranhão's "sparse grass at pool edges". Grass cannot grow on white sand, and the lagoon feature may only
  place water and sand; it needs a ground rule for pool edges, or your call on a plant that grows on sand.
- Surface lava lakes (a vanilla feature in many base biomes) are removed from all RealTerra biomes; underground lava
  lakes stay.
- Hejaz Wadis' first test point is high canyon country (Y 237–467) with little sand, so it shows few trees; acacias and
  date palms grow on the lower sandy floors.
- Several test points sit high on mountains (Hokkaido's volcano, Fiordland, Icelandic Highlands), so they show the
  alpine or nival zone rather than the lowland cover.
- The red pine still has no reference image (spec note); its shape follows the description.
- Oceans (including the Maldivian atoll islets and their coconut palms) are Phase 6.
