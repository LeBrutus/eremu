# Phase 2 report: Surface systems

Test world: seed `12345`, placeholder vanilla biomes. Command: `tools/selftest.sh 12345 6 "8192:16" "0,0;peak;-2600,1400"`.
Full scan: [report.txt](report.txt). `*_iso.png` are isometric cut-away renders of generated blocks (map colours) — the
headless stand-in for screenshots; `*_top.png` are top-down maps of the same areas.

## Built

| Item | Where |
| --- | --- |
| `realterra:slope` condition: slope from surface heights 2 blocks away on both axes (one-sided at chunk edges, no cross-chunk reads) | `worldgen/surface/SlopeCondition.java` |
| `realterra:exposed` condition: block is on a side face (any / north / south / east / west), or `self` = within N blocks of its own surface | `ExposedCondition.java` |
| `realterra:near_cliff` condition: scree zone at cliff bases, probability falling with distance | `NearCliffCondition.java` |
| `realterra:palette` rule: 3–6 weighted blocks picked by noise stretched 8× vertically (weathering streaks) | `PaletteRule.java` |
| `realterra:strata` rule: Y band table offset by low-frequency noise plus a gentle tilt | `StrataRule.java` |
| Cliff rule builder: rock on steep faces and tops, mossy cobblestone on north faces and moss on ledges in wet biomes, gravel/cobblestone/andesite scree | `tools/surface.py` `cliff_rules()` |
| 35 new slabs (grass, dirt family, moss, gravel/sand family, calcite, deepslate, basalts, dripstone, packed ice, 8 terracottas, 8 vanilla bark slabs) + black sand and white sand | `tools/blocks.py` → `realterra_blocks.json` → `block/RealTerraBlocks.java` |
| Grass slab: biome tint, snowy side, turns into dirt slab when covered; hoe on coarse/rooted dirt slab → dirt slab | `GrassSlabBlock.java`, `SlabInteractions.java`, `RealTerraClient.java` |
| Assets: blockstates, models (incl. custom tinted grass-slab models), recoloured sand textures, loot (double drops 2, grass needs silk touch, packed ice silk only), mineable/slab/sand tags, lang | `tools/gen_assets.py` |
| Slab smoothing (last generation step, chunk + 1-block border) with block→slab lookup table, snow grading 1–7, waterlogging at/below sea level next to water | `worldgen/feature/SlabSmoothingFeature.java` |
| Boulders (noise-deformed, sunk 30–50%, palette mix, moss on north top half), large rocks 10–20, small stones (data-only random patch) | `BoulderFeature.java`, `tools/features.py` |
| Generation whitelist tag + scan that skips structure pieces | `data/realterra/tags/block/generation_whitelist.json`, `debug/SelfTest.java` |

## Checks

| Check | Result |
| --- | --- |
| Loads, no errors | Pass |
| One-block steps on grass/sand/snow smoothed | 98.7% (spawn), 99.8% (lowland at −2600,1400). The remainder are steps whose higher neighbour is a non-full block (path, farmland) or a chunk-border column read before its neighbour was decorated |
| Cliff painting / strata | Visible on the spawn hillside and peak flanks (`area_0_0_top.png`, strata bands of stone/andesite/tuff/diorite/granite on the placeholder mountain palette) |
| Natural block whitelist | Only `chest` + `spawner` (vanilla dungeons, a feature) and a few `netherrack` blocks (ruined-portal spill outside its piece box) are outside the whitelist. See question below |
| Model/texture references | All 90+ model and blockstate references resolve (static check) |

## Questions for the owner

1. **Dungeons** (mossy cobblestone rooms with a spawner and chest) are a vanilla *feature*, not a structure, so they break the "no functional block" rule. Keep them, or remove `monster_room` from all biomes?
2. Snow layers cannot rest on a bottom slab in vanilla (they would float half a block up), so "grass slab supports snow layers" is implemented as the snowy grass-slab look under snow; slab smoothing grades snow layers instead of placing slabs on snowy ground.
