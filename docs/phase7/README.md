# Phase 7: integration and polish

Spec phase 7: Cobblemon and structure tags, compatibility warnings, performance pass to the budget, config comments,
README. Test world: seed 12345, `tools/selftest.sh`. The final run (`report.txt`) had no exceptions, no blocks outside
the natural-block whitelist, 98–100% of one-block steps smoothed, and a passing snow slab check.

## Results against the acceptance criteria

| Criterion | Result |
| --- | --- |
| World loads without errors on a dedicated server with Cobblemon and Streams Reflowing | **Partly checked.** Loads without errors on a dedicated server with Streams Reflowing (every self-test run in this phase). Not tested with Cobblemon installed: it is not a dependency, and the spec says to ask before adding one. |
| Peaks reach about Y 900, deepest trench about Y −480 | **Pass.** The 64 km map spans Y −490 to 948 (`overview_64km_biome_legend.txt`, first line). |
| Main biomes 2,000–5,000 blocks across | **Partly.** See "Biome sizes" below. The 15 km ice sheet and 10 km polar ocean are fixed; 23 biomes are within the range, 3 slightly above (5.0–5.4 km), and several main biomes are still under 2 km. |
| No hard straight line in terrain or ground cover | **One case open.** Ground cover blends over a noisy 32–64 block band and the terrain shows no lines. One climate band runs nearly straight for about 8 km on the map: see "Straight temperature band". |
| No crafted or processed block in a 1,000-block radius | **Pass.** 9 areas of 43×43 chunks (16,641 chunks, x and z −1032..1031) scanned block by block: none outside the whitelist. Reports: `scan_1000_report_x*.txt`. |
| One-block steps on grass, sand and snow smoothed | **Pass.** 98.2–100% per area across the scan and the final run. |
| Every biome carries Cobblemon spawn tags; spawns appear in each | **Tags: pass.** Every biome has `cobblemon:` tags (`docs/biome_tags.md`). **Spawns: not tested** (Cobblemon not installed, as above). |
| Chunk generation within 3× vanilla | **Pass: 2.76×** (161.7 vs 58.6 ms/chunk, 1,089 chunks each), down from 7.30×. See "Performance". |
| Vanilla clouds at Y 300, configurable | **Pass** (since Phase 1): `cloudHeight` in `config/realterra.json`, client side. |

## Performance

`BENCH=3:5:1600 tools/selftest.sh` generates nine areas of 11×11 chunks twice in the same server: once in RealTerra's
Overworld, once in a vanilla dimension (vanilla noise settings and Overworld biomes, built into the self-test only).
Results: `benchmark.txt`.

| Step | RealTerra ms/chunk | Ratio to vanilla |
| --- | --- | --- |
| Start of Phase 7 | 434.7 | 7.30 |
| Column caches stop vanilla's per-chunk rebuild; fallback cliff rule gated | 279.4 | 4.78 |
| Open-air aquifer shortcut; one gate before the biome surface rules | **161.7** | **2.76** |

What the profiles (Java Flight Recorder, `JFR=file tools/selftest.sh ...`) showed, and the fixes:

1. **Density tree rebuilt per chunk (16%).** Vanilla rebuilds the whole density-function tree for every chunk and for
   every single-column height query, and Streams Reflowing makes many of those. The archetype chain is deep. A
   `column_cache` that is already wired to the world's seed now stops the rebuild instead of walking its argument
   (`ColumnCache.mapAll`). Searches of the router (`ColumnCache.walk`) still descend.
2. **Biome lookups for every stone block (about 8%).** The Phase 2 test cliff rule for vanilla biomes, which never
   generate now, checked the biome on every block of the 1,536-block column. It now runs only above the preliminary
   surface.
3. **Aquifer search for open sky (18%).** Vanilla's aquifer searches 12 nearby aquifer cells for every non-solid block.
   Here most of them are the 900 or so blocks of sky above the terrain. No aquifer's fluid level can be above sea level
   or the surface at its centre, so above the highest such level near the chunk, plus 16 blocks, the answer is always
   air (`mixin/AquiferAirMixin`). This applies only to RealTerra's generator.
4. **Biome surface rules for deep stone.** The 60 or so biome rules now sit behind one test, `realterra:surface_gate`.
   It is true only where some rule can apply: at or above the preliminary surface, or within 8 blocks below the lowest
   of the column's own and its neighbours' surface.

What is left: the noise fill and the cave noises over the 900-block depth (a quarter of the time), Streams Reflowing's
river planning (about 14%), and vanilla's chunk scheduling. Areas differ: 2.1× on plains, up to 4.6× in one area
of tall mountains. The polar cell split below was added after the benchmark; it adds a hash per biome lookup in the ice
sheet only.

## Biome sizes

Measured with the new `tools/patch_sizes.py` on the 64 km biome map (64 blocks per pixel). For each biome it gives the
area-weighted mean diameter of its connected patches; the full table is in `patch_sizes.txt`.

**Polar fix.** The Antarctic ice sheet was one region about 15.7 km across, and the polar ocean about 10.9 km. Around
the poles every climate parameter sits near its extreme over the whole region. Narrowing the temperature band,
splitting by humidity, and splitting by ridge noise each failed the same way: one side of any threshold always joins
into a single region. Two changes fixed it:

- **Coldest seas:** split by ridge noise. Along the ridges (|W| < 0.22) the floor is abyssal plain, or cold kelp
  forest on the shelf. Polar ocean is now 1.7 km, abyssal plain 2.9 km.
- **Inland ice:** a new sub-biome rule, `cells`, splits it. It uses domain-warped hexagonal cells 2.6 km apart in three
  colours: ice sheet, peninsula and ice shelf. Cells of one colour never share an edge, so each patch is about one cell.
  Ice sheet is now 2.1 km, ice shelf 2.2 km and peninsula 3.0 km (`polar_cells.png`, top left of the overview).

**Where the sizes stand:**

| Range | Biomes |
| --- | --- |
| Over 5 km | Monterey kelp forest 5.4, Coral Triangle 5.1, Hamersley gorges 5.1 |
| 2–5 km | 23 biomes, including the Great Barrier Reef, Patagonian steppe, Siberian tundra, Saharan erg, abyssal plain and the three polar biomes |
| 1.5–2 km | Malagasy highlands, redwoods, Hokkaido, Menabe, Guilin, Mu Cang Chai, Socotra coast, polar ocean, Gulf brine pools, lily fields, Patagonian Andes |
| Under 1.5 km | Mountain and gorge biomes that follow the erosion and ridge noise (Norwegian fjords 0.76, Fiordland 0.79, Southern Alps 0.76, Colorado Plateau 1.3, Takachiho 1.1); the rare ones by design (Wulingyuan, Tuwaiq, Socotra highlands, geyser basin, Great Blue Hole); and the sub-biomes (lagoons, hot springs, brine pools) |

The mountain biomes are small because they follow thin bands of low erosion. Widening them changes where every
mountain stands, so it is left as a decision (below).

## Straight temperature band

`straight_temperature_band.png` is a crop of the 64 km map. Its temperate biomes (Japanese lily fields, Guilin karst,
Takachiho gorge) form a diagonal strip about 800 blocks wide that runs nearly straight for about 8 km. It was already
there in Phase 6.

The temperature field is smooth (`overview_64km_temperature.png`), but here its slope is steep and nearly constant, so
its −0.15 and 0.2 contours are almost straight and close together. Humidity and erosion contours cut the strip into
blocks.

On the ground, ground cover blends across the borders and the terrain has no line, but on a map the strip is clearly
straight. A fix is a second, larger-scale warp on temperature (about 3–5 km amplitude) to bend its contours. That
moves every biome in the world, so it was not done at the end of this phase without a decision.

## Structures and tags

- **Vanilla structures** now generate in matching new biomes:
  - plains, taiga, snowy, savanna and desert villages, each with pillager outposts;
  - desert pyramids;
  - woodland mansions in the redwoods and ginkgo forest;
  - trail ruins;
  - igloos on the ice sheet;
  - a swamp hut in Phang Nga Bay;
  - buried treasure and beached shipwrecks on six sandy coasts.

  The list is `EXTRA_STRUCTURES` in `tools/biome_defs.py`.
- **Ocean monuments:** the tag is now `replace: true` and lists only Monterey Kelp Forest, whose floor is near vanilla
  depth. Phase 6 found monuments standing on prismarine pillars 360 blocks tall over the trench.
- **Biome tags:** `docs/biome_tags.md` is generated from `tools/biome_defs.py` and lists every biome's Cobblemon,
  conventional (`c:`), vanilla and structure tags.
- **Self-test scan:** jigsaw pieces that follow the terrain (village paths) are exempt over their footprint's full
  column. On these slopes, paths run far above and below their piece's box.

## Compatibility, config, README

- **Compatibility warnings:** at startup the mod logs a warning if another world-generation mod is installed
  (Terralith, Tectonic, Lithostitched, TerraBlender and others). C2ME gets its own note about rivers. These were added
  in Phase 1 and checked again in this phase.
- **Config comments:** every key in `config/realterra.json` has a `_comment_<key>` entry.
- **README:** the new top-level `README.md` covers requirements, installation, what the mod generates, the config
  table, compatibility, commands, building from source, and the self-test (including `BENCH` and `JFR`).

## Other self-test additions

- **Benchmark:** `BENCH=GRID:R:SPACING`, run against the built-in `selftest_vanilla` pack. That pack is registered only
  when the self-test runs.
- **Profiling:** `JFR=path` records the run with Java Flight Recorder, keeping 512 stack frames.
- **Climate maps:** grayscale maps of each climate parameter, written with every biome map.
- **Patch sizes:** `tools/patch_sizes.py`.

## Images

| File | What |
| --- | --- |
| `overview_64km_biome.png`, `overview_64km_height.png` | 64 km maps after the polar change (legend in `overview_64km_biome_legend.txt`) |
| `polar_cells.png` | Top-left quarter of the biome map: ice sheet, peninsula and ice shelf cells; polar ocean and abyssal plain |
| `antarctic_ice_sheet.png`, `antarctic_peninsula.png`, `polar_ocean.png`, `polar_ocean_seabed.png` | Test areas in the reworked polar biomes |
| `siberian_tundra.png`, `great_rift_valley_savanna.png` | Two land areas as a check after the speed changes |
| `straight_temperature_band.png`, `overview_64km_temperature.png` | The open straight-border case |

## Decisions for the owner

1. **Cobblemon.** Should Cobblemon be added as a test-only dependency (it would not ship with the mod), so that spawns
   can be checked in every biome? Only the tags are checked now.
2. **Inland ice shelf patches.** The ice sheet split uses the ice shelf biome inland as its third colour. Its packed-ice
   ground looks close to the ice sheet's. Alternatives: a new "blue ice field" biome, or accepting a larger ice sheet.
3. **Cold kelp forest.** Along the ridges of the coldest seas the shelf is now Monterey Kelp Forest (giant kelp, ocean
   monuments). Is kelp under polar water acceptable, or should it be bare polar shelf?
4. **Small mountain biomes.** Norwegian fjords, Fiordland and the Southern Alps measure about 0.8 km across because they
   follow thin erosion bands. Widen them (this moves the mountains) or accept them as narrow ranges?
5. **Temperature warp** for the straight band (above): it moves every biome in the world.
6. **Carried over and still open:**
   - from Phase 5: the Maranhão dune network shape, grass at the Maranhão pool edges, the fixed hot spring layout;
   - from Phase 6: the sargassum mat block, the `son_doong_caverns` name, monuments only in Monterey, glowing coral on
     the reef above −50, the Great Blue Hole water colour, lava in the caverns.
