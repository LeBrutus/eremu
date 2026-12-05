# RealTerra

A Fabric world-generation mod for Minecraft 1.21.1. It replaces the Overworld with a taller world (Y −512 to 1024, sea
level 63, clouds at Y 300) built from real-world landscapes: 47 land biomes, 12 ocean biomes and a giant cavern layer,
all made of natural blocks.

**For new worlds only.** Do not add RealTerra to an existing world: old chunks keep their shape and every border
between old and new terrain shows a seam. Changing a terrain setting in the config on an existing world does the same.

## Requirements

| | Version |
| --- | --- |
| Minecraft | 1.21.1 |
| Fabric Loader | 0.16.9 or newer |
| Fabric API | any 1.21.1 build (developed with 0.116.6) |
| Streams Reflowing | 2.17.0 or newer (required: it supplies all rivers and streams) |
| Java | 21 |

Works on dedicated servers and single player. The client needs the mod too (new blocks, clouds, particles). Sodium is
supported; shader packs are out of scope.

## Installing

1. Put `realterra-<version>.jar`, Fabric API and Streams Reflowing in `mods/`.
2. Optional: copy `config/recommended/streamsreflowing.properties` into your `config/` folder. It is the river
   setup RealTerra was tested with (frequency, width, meander, depth).
3. Create a new world with the default world type. The Overworld is RealTerra's.

## What it generates

- **Land:** 47 biomes in five climate bands (polar, cold, temperate, arid, tropical), from Antarctic ice shelves and
  Norwegian fjords to the Saharan erg, Wulingyuan pillars, Guilin karst, Moab fins and arches, Ha Long Bay, and rice
  terraces. Altitude zones (montane, alpine, nival) and transition biomes between bands. The list and the tags of every
  biome are in [docs/biome_tags.md](docs/biome_tags.md).
- **Landforms:** plateaus and canyons, dune seas, U-shaped valleys, volcanic cones, beehive domes, granite towers,
  contour terraces, slot gorges, atolls, ice shelves, sandstone pillars, fins and arches.
- **Surface:** slope-aware cliff painting, rock strata, scree, boulders, and slab smoothing of one-block steps (snow
  settles on the slabs as snow slabs).
- **Trees and plants:** generated and template trees per species (coast redwood, baobab, dragon's blood, date and
  coconut palms, Japanese maple, ginkgo and more), new leaves, woods and plants.
- **Water:** Streams Reflowing rivers; RealTerra's own fjords, waterfalls, interdune lagoons, rice paddies, hot
  springs, travertine pools, atoll lagoons and brine pools.
- **Oceans:** shallows, reefs, kelp forests, seamounts, the Great Blue Hole, the Mid-Atlantic Ridge with vents, brine
  pools, abyssal plain, Mariana Trench (to about Y −480) and polar ocean, with glowing life below Y −50.
- **Caves:** vanilla caves stretched over the deeper world, and a giant cavern layer (Y −400 to −150) of chambers up
  to about 180 blocks tall with stone columns and giant dripstone.

## Config

`config/realterra.json` is written on first start. Each key has a `_comment_<key>` entry explaining it.

| Key | Default | What it does |
| --- | --- | --- |
| `cloudHeight` | 300 | Y of the vanilla cloud layer (client side) |
| `verticalScale` | 2.5 | Terrain height multiplier above sea level |
| `horizontalScale` | 1.0 | Terrain stretch: larger means wider continents, ranges and valleys |
| `biomeScale` | 1.0 | Climate stretch: larger means bigger biomes |
| `slabSmoothing` | true | Smooth one-block steps with slabs (turn off only to test performance) |
| `boulderDensity` | 1.0 | Boulder multiplier, 0 for none |
| `waterfallDensity` | 1.0 | Cliff waterfall multiplier, 0 for none |

Every key except `cloudHeight` changes world generation and applies only to chunks generated afterwards.

## Compatibility

- **Cobblemon:** every biome carries Cobblemon, conventional (`c:`) and vanilla biome tags for spawns; see
  [docs/biome_tags.md](docs/biome_tags.md).
- **Vanilla structures** keep generating: villages, outposts, temples, mansions, shipwrecks, ocean ruins, ruined portals,
  mineshafts, strongholds, trial chambers. Ocean monuments generate only in the Monterey Kelp Forest, where the sea floor
  is near vanilla depth; elsewhere the floor is so deep they would stand on pillars hundreds of blocks tall.
- **Other world-generation mods** (Terralith, Tectonic, Lithostitched, TerraBlender-based biome mods and similar) are not
  supported alongside RealTerra. A warning is logged at startup if one is installed.
- **C2ME:** Streams Reflowing has had problems with parallel chunk generation. If rivers look wrong, test without it.

## Commands (operators)

| Command | What it does |
| --- | --- |
| `/realterra map <size> <step>` | Writes height and biome maps around you to the world folder |
| `/realterra tree <species> <seed>` | Places one tree of a species in front of you (tree tuning) |
| `/realterra treefactory <species> <count>` | Writes candidate trees and a contact sheet for a species |

## Building from source

```bash
./gradlew build
```

The jar is `build/libs/realterra-<version>.jar`. Most world-generation JSON (biomes, features, density functions,
tags) and the block assets are generated, not hand-written:

```bash
python3 tools/gen_assets.py
```

```bash
python3 tools/gen_worldgen.py
```

Edit the tables in `tools/` (`biome_defs.py`, `biome_layout.py`, `archetypes.py`, `blocks.py`, `trees.py`) and run
the generators again. Both read vanilla data straight from the Minecraft jar Loom downloads, so run `./gradlew build`
once first.

## Testing

`tools/selftest.sh` starts a headless dedicated server on a fresh world, generates test areas, scans every block
against the natural-block whitelist, renders maps, views and cross-sections, and writes a report:

```bash
tools/selftest.sh 12345 3 "65536:64" "biome:realterra:norwegian_fjords;bluehole;0,0"
```

Test points can be coordinates, `biome:<id>`, `peakof:<landform>`, `mask:<landform>`, `bluehole` or
`pool:<set>=<biome>`. `BENCH=3:5:1600` also times RealTerra against a plain vanilla generator on the same chunks. Each
build phase's report, with images, is in `docs/phase1` to `docs/phase7`; the build spec is [docs/SPEC.md](docs/SPEC.md).
