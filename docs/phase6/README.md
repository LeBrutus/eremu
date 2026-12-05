# Phase 6: oceans and caves

All twelve ocean biomes of the spec are built, plus the new ocean blocks, giant kelp, brine pools, hydrothermal vents,
the Great Blue Hole, and the giant cavern layer with its cave biome. Test world: seed 12345, `tools/selftest.sh` (see
`report.txt`). No exceptions; no blocks outside the natural-block whitelist; snow slab check passes.

## What was built

| Part | Where |
| --- | --- |
| Ocean blocks: glow kelp (light 6), glowing blue and violet coral block and fan (8), glowing tube worms (10), mussel bed, sargassum mat | `tools/blocks.py` `OCEAN`, `block/OceanBlocks.java`, `block/RealTerraBlocks.java` |
| Sea floors: new `seabed` archetype pulls each ocean's floor into its depth band, with options for reef terraces and channels, ridges, crag fields, a stepped trench, and a rift valley | `density/archetype/Shapes.java` `seabed`, `tools/archetypes.py` |
| Seamounts: the `cones` archetype on a −250 floor, flat-topped (guyots); about a third breach as islets | `tools/archetypes.py` |
| Great Blue Hole: `blue_hole` archetype, a round shaft from the reef flat (Y 44–52) down to Y −300, opening into a cavern chamber | `density/archetype/BlueHoles.java`, `Shapes.blueHole` |
| Giant cavern layer: chambers between Y −400 and −150, waisted stone pillar columns, giant dripstone stalactites and stalagmites | `density/GiantCaverns.java`, `feature/CavernSpikesFeature.java` |
| Cave biome `son_doong_caverns` (blue-grey fog) everywhere in the layer at least 50 blocks under the surface | `biome/SubBiomeSource.java` (`layer` rule) |
| Sub-biomes: brine pools (own water colour), atoll lagoons (turquoise inside, navy outside), hot springs (moved to the same source) | `biome/SubBiomeSource.java`, `biome/HotSprings.java` |
| Features: giant kelp, vents, brine pools, rock arches, pack ice, glowing life, blue hole stalactites | `feature/*.java`, `tools/biomes.py` `ocean_shared` |

## Biomes

| Biome | Floor (spec) | How | Life and blocks | Image |
| --- | --- | --- | --- | --- |
| Coral Triangle Shallows | 40 to 55 | seabed 40..55 | vanilla coral, seagrass, sea pickles; rock arches | `coral_triangle_*.png` |
| Maldivian Atolls | lagoon 50–60, outside −200 | seabed −215..−190, then atoll rings | coral on the reef, seagrass, white-sand islets with coconut palms; lagoon sub-biome | `maldivian_atolls_*.png` |
| Great Barrier Reef | 20 to 50 | seabed 22..50, 7-block terraces, 16-deep channels | dense coral (6 extra reef patches per chunk), glowing coral in the channel walls | `great_barrier_reef_*.png` |
| Monterey Kelp Forest | −40 to 20 | seabed −40..20 | giant kelp to the surface (avg ~38 tall, up to ~100); glow kelp where the edge drops below −50 | `monterey_*.png` |
| Sargasso Sea | −120 to −60 | seabed −120..−62, ridges | seagrass meadows, sargassum mats on the surface, short glow kelp | `sargasso_*.png` |
| Emperor Seamounts | peaks to 30, base −250 | seabed −262..−240 + cones (240–320 high) | coral above −15, kelp above −70, bare rock below, glowing coral below −50 | `emperor_seamounts_*.png` |
| Great Blue Hole | rim 50, shaft to −300 | seabed 44..52 + shaft | stalactites on the shaft walls below −50 | `great_blue_hole_*.png` |
| Mid-Atlantic Ridge | −250 to −150 | seabed −200..−150 with a 100-deep rift on the ridge line | basalt and blackstone, vent chimneys with magma, tube worms, glow lichen | `mid_atlantic_ridge_*.png` |
| Gulf of Mexico Brine Pools | −300 to −200 | seabed −290..−210 | brine pools: sunk basin, rim of mussel bed and tuff, glow lichen mats; some have an overhanging lip | `brine_pool_*.png` |
| Abyssal Plain | −300 to −250 | seabed −300..−255, crag fields | deepslate, tuff, gravel; rare glowing life | `abyssal_plain_*.png` |
| Mariana Trench | −480 to −300 | seabed −330..−300 with a 165-deep winding trench, 20-block steps | deepslate, blackstone; very rare glowing life | `mariana_trench_*.png` |
| Polar Ocean | −150 to −50 | seabed −150..−55 | gravel; kelp where the floor is above −90; pack ice floes, pressure ridges and vanilla icebergs | `polar_ocean_*.png` |

`*_seabed.png` shows each test area with the water removed; `*_surface.png` with it. `oceans_sheet.png` has all twelve.
`sections_full_depth.png` cuts six areas from bedrock to the surface (shaft into the cavern, seamount, trench, rift, two
land points with chambers). `caverns_y-275_4096.png` and `caverns_section_z0_4096.png` map the cavern layer over 4 km.

Cavern layer, open fraction over 4096×4096 blocks: Y −350 20%, −300 29%, −275 28%, −250 27%, −200 14%; none at −380 or
−170. Chambers are 100–300 blocks across and up to about 180 tall. Under oceans and trenches they keep at least 60 blocks
of rock below the sea floor, except under a blue hole shaft.

### Layout change

Deep ocean is only about a tenth of the world (continentalness below −0.455, mostly −0.47..−0.6), so the Phase 1 slots
for the trench (C below −0.85) almost never occurred. The deep biomes are now split by the ridge noise across the
whole deep band: trench (W below −0.36), brine pools (−0.36..−0.14, warm), ridge (|W| below 0.09, cool), seamounts
(above 0.28), abyssal plain for the rest. The Great Blue Hole moved to a small slot inside the warm reef band.

### Performance

686 chunks across 14 areas: 413 ms/chunk on average (ocean areas 210–550 ms, the two land areas 482 and 616 ms). Phase 5's
all-land run averaged 527 ms/chunk. The cavern layer adds 3D noise work between Y −400 and −150 everywhere; measuring it
against vanilla and trimming it is part of the Phase 7 performance pass.

## Decisions for the owner

1. **Sargassum mat**: the spec asks for floating seaweed mats in the Sargasso Sea but lists no block for them. I added
   one natural block, `realterra:sargassum_mat`: a lily-pad-like mat recoloured golden brown, placeable on water.
   Please confirm or name another look.
2. **Cave biome name**: the giant cavern layer's biome is `son_doong_caverns` (after Hang Son Doong, the world's largest
   cave chamber), following the real-world naming rule. Rename if you prefer.
3. **Ocean monuments**: vanilla puts monuments in every deep ocean. Here deep floors are 150–480 blocks below the
   monument, which would stand on prismarine pillars that tall (seen in the trench). Monuments now generate only in the
   Monterey Kelp Forest (floor −40..20). Shipwrecks, ocean ruins and ruined portals stay in all ocean biomes.
4. **Glowing coral on the Great Barrier Reef** sits in channel walls at Y 2–40, above the general "below −50" line,
   because the per-biome table puts it there.
5. **Great Blue Hole water colour** is dark navy across the whole biome, including the shallow reef flat around the
   shaft. A lagoon-style sub-biome could make the flat turquoise and only the shaft navy.
6. **Lava in the caverns**: vanilla aquifers fill some low cavern hollows with lava (and some with water). Kept as is.

## Not done or partial

- Coast types by neighbouring land biome use the Phase 2/5 beach rules (black sand by South Iceland, white sand by
  Socotra, fjord walls by the U-valley archetype); no new coast logic was added in this phase.
- Water from the blue hole shaft meets air in the chamber below, so it pours down when the chunk is first updated. This
  is a waterfall into the cavern, not a sealed shaft.
- Mussel beds appear only on brine pool rims and as wall patches near them, not as separate beds.
