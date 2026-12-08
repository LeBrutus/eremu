# Terrain Generation Mod — Build Spec (Fabric 1.21.1)

Dec 5, 2026 · @Mothe

Updated with the owner's answers before Phase 5: dungeons, snow slab, interdune lagoons and the open questions (see the end).

## Overview

Build a Fabric 1.21.1 world-generation mod that replaces the Overworld with very large, realistic biomes based on real places, with exaggerated scale and a much taller world (Y −512 to 1024). The look stays as close to vanilla as possible: vanilla blocks first, new blocks only where vanilla has no natural equivalent.

| Item | Value |
| --- | --- |
| Minecraft | Java 1.21.1 |
| Loader | Fabric Loader (latest for 1.21.1) + Fabric API |
| Language | Java 21 |
| Hard dependency | Streams Reflowing (Fabric 1.21.1 build), for rivers and streams |
| Working mod id | `realterra` (placeholder, rename freely) |
| Target use | Fresh worlds only; must run on a dedicated server alongside Cobblemon |

### Design principles

1. **Realistic shapes, exaggerated scale.** Landforms follow real geology; height and stretch are turned up, proportions kept.
2. **Natural blocks only.** No crafted or processed blocks anywhere in generation (see the whitelist in Surface systems).
3. **Very large biomes.** Main biomes are 2,000–5,000 blocks across, with gradual transitions.
4. **Data-driven first.** Use JSON worldgen (dimension type, noise settings, density functions, biomes, features, surface rules) wherever it can express the design. Use Java only for custom density functions, surface rule conditions, features and blocks.
5. **Real names.** Biomes are named after real regions, islands, ranges and landforms. Never game titles, never national park names.

### Instructions for Claude Code

- Build in the phase order given in the last section. Each phase must load into a new world and pass its checks before the next starts.
- Every value marked as a starting value is a tuning target. Expose it in config or keep it in one constants class, so it can be tuned without hunting through files.
- Ask before adding any dependency other than Fabric API and Streams Reflowing.
- Reference images live with the project owner. When a biome's look is ambiguous, stop and ask rather than guess.

## World height, sea level and clouds

The Overworld runs from Y −512 to Y 1024 (1,536 blocks), keeps sea level at 63, and moves vanilla clouds to Y 300.

| Setting | Value | Notes |
| --- | --- | --- |
| `min_y` | −512 | Multiple of 16 |
| `height` | 1536 | Top build limit Y 1023 |
| `logical_height` | 1536 |  |
| Sea level | 63 | Kept for vanilla structures, Streams Reflowing and Cobblemon spawns |
| Highest peaks | about Y 900 | Major ranges only |
| Normal deep ocean floor | Y −150 to −250 |  |
| Trench floor | about Y −480 | Mariana Trench biome |
| Cloud layer | Y 300 (config, default) | Client-side mixin on the Overworld cloud height |

**Fallback:** if generation cost is too high, drop to Y −384 to 768 by changing the dimension type and rescaling the noise. Keep all heights in one constants class so this is a single change.

### Cloud height

- Vertical scale is about 1 block per 10 m of real height, so real cloud bases (1.5–2.5 km) land around Y 210–310. Y 300 keeps lowlands well below the clouds and lets major ranges break through.
- Implement as a small client mixin on the Overworld's dimension special effects cloud height, read from config.
- Sodium uses the same value. Shader packs draw their own clouds and are out of scope.

### Stone layers and ores

- Stone to deepslate transition: blend between Y −16 and Y 0, as vanilla, then deepslate to the floor.
- Bedrock floor: random bedrock between Y −512 and −508.
- Rescale vanilla ore placement over the new depth so mining stays balanced. For example, the diamond band becomes about Y −450 to 16, densest near the bottom. Override the vanilla placed features rather than adding duplicates.
- Ocean floor below Y 0 is deepslate, tuff and basalt; never exposed stone ores on the seabed.

## Terrain shaping

Terrain comes from one world-wide noise router with 3D density, so overhangs, arches and pillars are possible. Biomes add their own landforms on top through masks that fade with climate distance.

### Base layers

- **Continentalness:** very low frequency. Sets ocean, coast and inland. Ocean basins and continents span tens of thousands of blocks.
- **Erosion:** splits flat and rugged land. High erosion = plains and plateaus; low erosion = mountains.
- **Ridges / peaks-and-valleys:** ridged noise for mountain chains and valley floors.
- **Domain warp:** warp all of the above so ranges bend and coasts wander. No grid-aligned features.
- **3D detail density:** low-amplitude 3D noise added to the final density, scaled up on steep terrain to make overhangs and cliff texture in the shape itself.
- **Exaggeration:** one height multiplier and one horizontal stretch constant, starting at 2.5× vertical versus vanilla.

### Landform archetypes

Each archetype is a custom density function (Java, registered as a density function type) driven by its own mask. Masks come from the climate parameters, so an archetype fades out at its biome's edges.

| Archetype | Used by | Shape |
| --- | --- | --- |
| Karst towers | Guilin Karst | Pillar field variant: rounded, dome-topped towers 60–200 blocks tall standing apart on flat valley floors |
| Fins and arches | Moab Red Rock Country | 3D density: parallel sandstone fins 20–80 blocks tall, with natural arches cut through some fins |
| Pillar field | Wulingyuan Pillars, Ha Long Bay, Phang Nga Bay, South Iceland Coast (sea stacks) | Voronoi cells raised as near-vertical columns, 40–300 blocks tall, flat or rounded tops; in sea biomes the base is underwater and undercut at sea level |
| Layered plateau and canyon | Colorado Plateau, Tuwaiq Escarpment, Hejaz Wadis, Hamersley Gorges, Exmouth Peninsula | Height snapped to terraces; canyons cut by a carving channel noise; cliff bands follow the terrace steps |
| Beehive domes | Bungle Bungle Range | Clusters of rounded domes 30–80 blocks tall with narrow slots between |
| Volcanic cone | Hokkaido Volcanic Plain, Icelandic Highlands, Southern Alps (variant) | Single isolated cone, about 600 blocks above its plain, smooth concave flanks, small crater |
| Basalt columns | South Iceland Coast, Takachiho Gorge | Feature, not density: hexagonal column clusters on cliffs and beaches |
| Dune field | Saharan Erg, Namib Coast, Maranhao Dunes, Socotra Coast | Crescent and ridge dunes 10–60 blocks tall from directional ridged noise; steep downwind face, gentle upwind face |
| Interdune lagoons | Maranhao Dunes | Feature after terrain, not density: the dunes keep their normal shape and height (the dune floor is not lowered below sea level). Each hollow between dunes fills with water up to its own level, the lowest point of its rim minus 1. Every lagoon is a separate pool at its own height above sea level, never connected to the ocean. Pool beds are white sand; the water uses the biome's turquoise water colour. The feature only places water and sand and never raises, lowers or reshapes the dunes |
| Flooded U-valley | Norwegian Fjords, Fiordland | Wide U-shaped troughs carved below sea level, walls up to about 500 blocks, floor down to about Y −300 |
| Contour terraces | Northern Thai Rice Terraces, Mu Cang Chai Terraces | Slope height quantised into 2–4 block steps along contours; done as a density modifier plus a terrace-paddy feature |
| Granite towers | Patagonian Andes | Steep horns and needles above glacier-filled valleys |
| Gorge | Takachiho Gorge, Hamersley Gorges, Icelandic Highlands | Narrow slot cut 30–120 blocks deep with a water channel floor |
| Atoll | Maldivian Atolls | Ring reef just below sea level, shallow lagoon inside, near-vertical drop to deep water outside |
| Ice shelf | Antarctic Ice Shelf | Flat ice plateau about 40 blocks above sea level ending in sheer ice cliffs |

### Caves

- Keep vanilla cave carvers and noise caves, stretched over the new depth.
- Add a giant cavern layer between Y −400 and −150: huge chambers up to 200 blocks tall with stalactite and pillar columns, blue-grey fog through a cave biome. This is the giant cave from the reference screenshots.

## Biome layout and transitions

*Changed in test feedback round 1: cells replace the climate bands.* Biomes are placed on irregular cells, one biome per cell, picked at random by weight. No climate grouping: any biome may sit next to any other, except the same biome. Source: `tools/biome_cells.py` (table) → `realterra_cells.json` → `worldgen/biome/CellLayout.java`.

### Cells

- Three jittered grids read through a domain warp, so cell borders are irregular curves: land cells about 300–600 blocks across (spacing 400), ocean cells 500–1,000 (spacing 450), rare cells 150–300 (spacing 200; a few of them replace part of a land or ocean cell).
- Land and sea come from the continent noise, unchanged by cells: continents 2–5k blocks, oceans 1–3k.
- **Terrain classes.** Each cell is classified from the base terrain at its centre and a ring around it: coast (touches the sea), lowland, highland (mean base height over Y 190), shelf (some of an ocean cell is shallower than Y −40), deep. Each biome lists the classes it accepts, so fjords and ice shelves land on coasts, mountain biomes on highland, kelp forests and reefs on shelves.
- **Weighted pick.** Each cell picks among the biomes of its class by weight. Neighbouring cells (exact Voronoi adjacency) never share a biome, and biomes already used nearby are avoided, so every biome appears in every region of a world.
- **Sea reach.** Coastal biomes whose landform reaches into the sea (fjords, karst bays, ice shelf, South Iceland) keep their cells over the shallow water beside them.
- **Climate.** The climate sampler reports each biome's own temperature and downfall, blended over 64 blocks across borders (Streams Reflowing reads these).
- **/locate.** A biome lookup reads one cell and the cheap base height; cave biomes are decided from depth under the base terrain. A /locate takes about 0.2 s.

### Transitions

1. **Shared terrain.** The base landscape comes from world-wide noise, so it continues across cell borders.
2. **Fading landforms.** Each archetype's mask is the distance from the cell edge, fading over 80 blocks, so dunes, canyons and peaks shrink to the shared base terrain at every border. Rare biomes with small cells fade over 40 blocks instead (Maranhao Dunes), so their landform reaches full size.
3. **Biome dither.** Biome cells (4×4 blocks) read the layout at a point jittered by up to 24 blocks, so sky, fog, water and grass colours (which vanilla averages) change gradually.
4. **Surface dithering.** Surface rules blend ground blocks across borders over 32–64 blocks with a noise-jittered border plus scatter, never a hard line.
5. **Transition biomes** (Sahel Scrub, Scandinavian Taiga, Patagonian Forest, Kimberley Scrubland) are ordinary cell biomes now.

### Coasts

- Every land-to-sea border gets a beach 4–12 blocks wide (varying along the coast), held 1 block above sea level and rising gently behind (`realterra:shore_shelf` in the terrain, `realterra:shore` in surface rules). The beach block matches the land biome: black sand by South Iceland Coast; white sand by Socotra Coast, Maranhao Dunes and Maldivian Atolls; sand or gravel elsewhere.
- Cliff coasts keep their walls into the sea: Norwegian Fjords, Fiordland, Ha Long Bay, Phang Nga Bay, Antarctic Ice Shelf, and South Iceland Coast's sea stacks.
- Landforms fade out before the shore, so dunes never continue into the sea as spits.
- Streams Reflowing paints its river mouths and deltas with bank styles. The mod ships styles for its sand coasts: black sand for South Iceland Coast, white sand for Socotra Coast, Maranhao Dunes and Maldivian Atolls (`resourcepacks/sr_banks`).
- Every land biome keeps the first 4 blocks of water depth beside its coast, so its beach block continues under the water.

### Altitude zones

Every land biome changes with height. Surface rules switch on absolute Y:

| Zone | Y range (starting values) | Surface |
| --- | --- | --- |
| Lowland | 63–220 | Biome's normal cover and trees |
| Montane | 220–420 | Thinner trees, more exposed rock |
| Alpine | 420–600 | Grass, moss, scree, no trees |
| Nival | 600+ | Snow, packed ice and bare rock |

Cold bands shift these zones down; tropical bands shift them up.

## Surface systems

Four systems give the terrain its texture: cliff painting, the natural block whitelist, slab smoothing, and rocks.

### Natural block whitelist

Generation may only place these blocks, plus the mod's own new blocks.

- **Rock:** stone, cobblestone, mossy cobblestone, andesite, diorite, granite, tuff, calcite, deepslate, dripstone block, pointed dripstone, basalt, smooth basalt, blackstone, sandstone, red sandstone, all 16 terracotta colours plus plain terracotta, obsidian (volcanic only), magma block (vents only)
- **Loose:** gravel, sand, red sand, clay, mud, dirt, coarse dirt, rooted dirt, podzol, grass block, moss block, moss carpet, mycelium (none planned), snow, snow layers, powder snow, ice, packed ice, blue ice
- **Structures:** blocks inside vanilla structures (villages, mineshafts, ruins) and the chests and spawners of vanilla dungeons are allowed; dungeons stay.
- **Life:** vanilla logs, leaves, plants, flowers, kelp, seagrass, coral blocks and fans, sea pickles, glow lichen, vines, hanging roots
- **Slabs and stairs:** natural-stone slabs only (stone, cobblestone, mossy cobblestone, andesite, diorite, granite, tuff, blackstone, sandstone, red sandstone)

Never placed: anything crafted or processed (polished or brick variants, smooth stone, cut sandstone, packed mud, concrete, concrete powder, wool, hay bales, any functional block).

### Cliff painting

A custom surface rule condition computes slope from the surface height of neighbours 2 blocks away on both axes (vanilla's built-in steepness check is too crude). Each biome defines a cliff palette of 3–6 weighted blocks.

- **Slope:** below about 45° keeps the soil cover; above it uses the rock palette.
- **Vertical streaks:** pick the palette block with noise stretched about 8× vertically, so faces show weathering streaks.
- **Strata:** biomes with bands use a Y-based band table offset by low-frequency noise, so bands tilt and wander gently.
- **Weathering:** moss and mossy cobblestone on flat ledges and north faces in wet biomes; gravel and cobblestone collect at cliff bases (scree).

Example cliff palettes: Patagonian Andes = granite, stone, diorite; Norwegian Fjords = stone, andesite, tuff, mossy cobblestone; Colorado Plateau = red, orange, white and brown terracotta bands; South Iceland Coast = basalt, smooth basalt, blackstone, deepslate.

### Slab smoothing

A feature in the last generation step reads the surface height grid of each chunk plus a 1-block border and smooths one-block steps.

1. For each surface column, compare with the four neighbours.
2. Where a neighbour is exactly 1 block higher, place the matching slab on top of this column.
3. Where the surface is snow, add snow layers (1–7) instead, graded by neighbour height.
   At runtime, vanilla snow layers cannot sit on a bottom slab, so a snow slab block exists: when snow would fall on a smoothing slab it is swapped for a snow slab, and when that snow melts it turns back into the original slab. Worldgen keeps using snow layers in snowy areas.
4. Skip columns with a plant, tree trunk or water on top. Slabs at or below sea level next to water are waterlogged.
   Never inside a structure's bounding box (villages): slab smoothing, boulders, trees and the mod's other placed features keep out of every structure start's box plus a margin (`realterra:outside_structures`).
5. On dunes, place slabs along ridge lines and the steep downwind face.

The matching slab comes from a lookup table of block to slab, using vanilla slabs where they exist and the mod's new slabs otherwise. Blocks with no entry are left unsmoothed.

### Rocks and boulders

- **Boulders:** noise-deformed blobs, 2–8 blocks across, sunk 30–50% into the ground. Mixed from the biome's rock palette; moss on the north-facing top half in wet biomes. Density per biome from 0 (dunes) to high (Patagonian Steppe, Icelandic Highlands).
- **Large rocks:** rare 10–20 block outcrops in hilly biomes.
- **Rock fields and scree:** gravel, cobblestone and andesite patches at cliff bases and in dry river beds, density falling off with distance from the cliff.
- **Small stones:** single natural-stone slabs in grass at very low density.

## Land biomes

There are 43 land biomes plus 4 transition biomes (41 originally, plus Guilin Karst and Moab Red Rock Country from the answered open questions). Biome ids are the name in snake\_case without diacritics (Mu Cang Chai Terraces = `realterra:mu_cang_chai_terraces`). Water colour, fog colour and foliage tint are set per biome in its JSON.

| Biome | Landform | Ground cover | Cliff and rock palette | Vegetation | Water and atmosphere |
| --- | --- | --- | --- | --- | --- |
| Antarctic Ice Sheet | Flat to gently domed ice, rare rock peaks | Snow, packed ice, blue ice patches | Deepslate, blackstone | None | White-blue fog |
| Antarctic Ice Shelf | Ice shelf ending in sea cliffs; tabular icebergs offshore | Snow, packed ice | Packed ice, blue ice cliffs | None | Dark navy water |
| Antarctic Peninsula | Glaciated peaks running into the sea | Snow, ice, gravel shores | Deepslate, stone, blackstone | None | Cold blue fog |
| Chukotka Tundra | Flat coastal plain, many small lakes | Grass (rust and olive tint), moss, coarse dirt | Andesite, stone | Tundra shrubs (rust, red), low berry bushes | Grey-blue water |
| Siberian Tundra | Flat plain, winding rivers with snowbanks | Grass (olive), moss, snow patches | Stone, gravel | Tundra shrubs, rare dwarf larch | Grey water |
| South Iceland Coast | Black beaches, basalt column cliffs, sea stacks | Black sand, moss on clifftops | Basalt, smooth basalt, blackstone, deepslate | Moss, short grass | Grey-green sea, low fog |
| Icelandic Highlands | Mossy lava plains, gorges with waterfalls, volcano cones | Moss block, moss carpet, coarse dirt, gravel | Basalt, tuff, blackstone | Moss only, no trees | Glacier-blue rivers |
| Norwegian Fjords | Flooded U-valleys, ribbon waterfalls, green ledges | Grass, podzol, moss | Stone, andesite, tuff, mossy cobblestone | Spruce and birch on ledges | Deep green-blue water |
| Patagonian Andes | Granite horns and needles, glacier valleys | Gravel, snow, sparse grass | Granite, stone, diorite | Southern beech (low) in valleys | Milky turquoise glacial lakes |
| Patagonian Steppe | Rolling golden plain, low mesas | Grass (golden tint), coarse dirt | Andesite, sandstone | Golden tall grass, wind-bent shrubs | Pale turquoise lakes |
| Fiordland | Near-vertical rock walls into dark sounds | Moss, podzol | Stone, andesite, mossy cobblestone | Dense moss-covered southern beech rainforest | Very dark water, heavy mist |
| Southern Alps | Snowy ridges, braided valleys | Grass (tussock tint), gravel | Stone, andesite, diorite | Tussock grass, beech on lower slopes | Glacier blue |
| Hokkaido Volcanic Plain | Single huge cone over a golden plain | Grass (golden), podzol | Tuff, basalt, stone | White blossom trees, pines, golden tall grass | Clear blue lakes |
| Aso Grasslands | Rolling green hills | Grass | Andesite, tuff | White pampas grass fields | Light haze |
| Takachiho Gorge | Narrow basalt gorge | Grass, moss | Basalt, smooth basalt, andesite | Red Japanese maples, cedar | Emerald water |
| Japanese Ginkgo Forest | Gentle hills | Fallen-leaf ground cover (gold), podzol | Stone, andesite | Gold ginkgo trees | Warm golden fog |
| Japanese Lily Fields | Hillsides and terraces | Grass | Stone, tuff | Red spider lily carpets, scattered red maples | Grey mist |
| Rocky Mountain Geyser Basin | Mineral flats, hot springs, geysers | Calcite, white terracotta, coarse dirt | Calcite, diorite, tuff | Lodgepole pines at edges | Hot spring rings (see below), steam |
| Rocky Mountain Lakes | Alpine lakes under peaks | Grass, podzol, gravel shores | Granite, stone, andesite | Spruce, pine, fallen logs | Clear blue water |
| Northern California Redwoods | Rolling coastal hills | Podzol, red-brown dirt, ferns | Stone, andesite | Giant redwoods, ferns | Soft gold light fog |
| Guilin Karst | Rounded karst towers over flat valley floors, slow green rivers | Grass, moss on tower tops | Stone, calcite, diorite | Autumn mixed forest (red, orange, gold) | Slow green river water, light mist |
| Moab Red Rock Country | Red sandstone fins and natural arches (3D density) | Red sand, coarse dirt | Red sandstone, orange and red terracotta, sandstone | Juniper scrub, sparse grass | Clear sky, warm haze |
| Wulingyuan Pillars | Sandstone pillar field | Grass, moss | Stone, andesite, sandstone streaks | Pines on pillar tops, dense forest floor | Heavy white mist |
| Sichuan Travertine Lakes | Terraced lakes in forested valleys | Grass, calcite lake beds | Calcite, diorite | Autumn mixed forest (red, orange, gold) | Bright turquoise water |
| Saharan Erg | Huge dune sea | Sand | Sandstone | None | Warm orange haze |
| Namib Coast | Dunes running into the ocean | Red sand, sand | Red sandstone | None | Cold sea, coastal fog |
| Maranhao Dunes | White dunes 10–40 blocks tall right behind the beach, turquoise lagoons filling the hollows | White sand | Calcite | Sparse grass at pool edges | Vivid turquoise water |
| Tuwaiq Escarpment | Long layered cliff edges over plains | Sand, coarse dirt, gravel | Orange, yellow, white terracotta bands, sandstone | None | Dusty haze |
| Najd Rocky Desert | Gravel plains, wind-carved rocks | Gravel, coarse dirt, red sand | Granite, red sandstone | Rare acacia | Dusty haze |
| Hejaz Wadis | Sandstone towers, dry riverbeds | Sand, coarse dirt | Red sandstone, orange terracotta | Acacias, date palms in wadis | Clear sky |
| Colorado Plateau | Deep layered canyons with stepped ledges, a river (ours) at the bottom held at Y 79 | Red sand, coarse dirt; grass banks along the river | Red, orange, white, brown terracotta bands | Juniper and pinyon scrub, dry grass, dead bushes; green strips of grass, ferns and cottonwoods along the river | Green river water |
| Bungle Bungle Range | Striped beehive domes | Red sand, grass (dry tint) | Orange and black terracotta bands | Spinifex grass, rare fan palms | Hot haze |
| Hamersley Gorges | Red layered rock, narrow gorges with pools | Red sand, coarse dirt | Red, brown terracotta thin bands, granite | Spinifex, white-trunk eucalyptus | Turquoise pools |
| Exmouth Peninsula | Pale limestone canyons by a reef coast | Sand, coarse dirt | Calcite, orange terracotta | Scrub | Turquoise reef sea |
| Socotra Highlands | Dry plateaus and escarpments | Coarse dirt, gravel | Diorite, calcite, stone | Dragon's blood trees | Pale lilac haze |
| Socotra Coast | Rocky coast: low stepped limestone benches, rounded calcite and diorite outcrops, boulders, white sand beach | Coarse dirt, gravel, calcite, diorite, white sand patches | Calcite, diorite, stone | Dragon's blood trees, small twisted frankincense trees (wood blocks and bark slabs only), cactus clusters, dead bushes, dry grass tufts, low succulent shrubs | Turquoise water |
| Great Rift Valley Savanna | Flat golden grassland, low ridges | Grass (golden) | Granite, andesite | Umbrella acacias, tall golden grass | Warm haze |
| Menabe Baobab Plains | Flat red plain | Red dirt (coarse dirt tint), grass | Red sandstone | Baobabs, dry scrub | Warm haze |
| Malagasy Highlands | Smooth rolling green hills | Grass | Granite | Grass, rare trees in folds | Clear |
| Northern Thai Rice Terraces | Contour terraces on forested slopes | Grass, mud, paddy water | Stone | Rice plants, jungle on slopes | Light mist |
| Mu Cang Chai Terraces | Steeper, curved terrace bowls | Grass, mud, paddy water | Stone | Rice plants | Light mist |
| Ha Long Bay | Limestone islands rising from the sea | Grass, moss on tops | Stone, calcite, diorite | Jungle on tops and ledges | Emerald water |
| Phang Nga Bay | Undercut karst towers, mangrove shores | Mud, grass | Stone, calcite | Mangroves, jungle | Green water |
| Maldivian Atolls | See Ocean biomes |  |  |  |  |

Transition biomes: Sahel Scrub (sparse grass, acacia, sand patches), Scandinavian Taiga (spruce, podzol, boulders), Patagonian Forest (southern beech, moss), Kimberley Scrubland (red sand, spinifex, eucalyptus).

### Hot springs (Rocky Mountain Geyser Basin)

- A feature places pools 8–40 blocks across: water in the centre, then concentric rings of light blue, yellow, orange and brown terracotta stepping up to calcite flats.
- Each pool is a 16-block-radius sub-biome (`rocky_mountain_hot_spring`) with vivid blue water colour.
- Geysers: a small vent block (magma block under water) with steam particles on the client. No new mechanics.

## Ocean biomes

Oceans are large underwater biomes inspired by Subnautica, one per ocean cell (500–1,000 blocks across, see Biome layout), chosen by depth class: shelf biomes where the sea is shallow, deep biomes beyond. Real-world names throughout.

| Biome | Floor depth (Y) | Terrain | Life and blocks | Water colour and fog |
| --- | --- | --- | --- | --- |
| Coral Triangle Shallows | 40 to 55 | Sandy flats, rock arches, coral mounds | All vanilla coral, seagrass, sea pickles | Bright turquoise |
| Maldivian Atolls | Lagoon 50 to 60; outside drops to −200 | Ring reefs, inner reef rings, white sand islets, sheer outer wall | Coral on the reef crest, seagrass in lagoons | Turquoise inside, navy outside |
| Great Barrier Reef | 20 to 50 | Large reef plateaus with channels, fish-rich | Dense coral, glowing coral variants in cracks | Clear blue |
| Monterey Kelp Forest | −40 to 20 | Rocky floor, gentle hills | Giant kelp columns up to sea level, about 80 blocks tall | Green-blue, medium fog |
| Sargasso Sea | −120 to −60 | Rolling grassy plateaus with ridges | Seagrass meadows, floating seaweed mats at the surface | Deep blue, clear |
| Emperor Seamounts | Peaks to 30, base −250 | Isolated undersea mountains, some breaching as islets | Coral and kelp on summits, bare rock below | Blue to navy with depth |
| Great Blue Hole | Rim 50, shaft to −300 | Circular vertical shaft opening into the giant cavern layer | Stalactites on the walls below −50 | Dark navy shaft |
| Mid-Atlantic Ridge | −250 to −150 | Rift valley with basalt walls and vent chimneys | Basalt, blackstone, magma blocks at vents, glow lichen, glowing tube worms | Dark with orange glow near vents |
| Gulf of Mexico Brine Pools | −300 to −200 | Cave-like basins holding dense brine lakes | Brine (see below), glowing mats, mussel beds (new block) | Greenish dark |
| Abyssal Plain | −300 to −250 | Wide plain with dunes and crag fields | Deepslate, tuff, gravel, rare glowing life | Near black, heavy fog |
| Mariana Trench | −480 to −300 | Long narrow trench with stepped walls | Deepslate, blackstone, very rare glowing life | Black, maximum fog |
| Polar Ocean | −150 to −50 | Plain shelf under pack ice | Gravel, kelp at the edges; pack ice and icebergs at the surface | Cold dark blue |

### Deep ocean systems

- **Darkness:** vanilla water already dims light block by block, so depth is dark without changes. Do not add global lighting.
- **Bioluminescence:** new glowing blocks emit light: glow kelp (head and stem) 10, glowing coral blocks and fans 10, glowing tube worms 12 (measured in round 1: light 10 at a kelp, 7 three blocks away). Placed sparingly below Y −50.
- **Sargassum (Sargasso Sea):** a floating `realterra:sargassum` block (fallen-leaves art in golden brown and olive, lily-pad rules: sits on still water, boats break it) laid at the surface in noise clumps and long drifting lines.
- **Giant kelp:** a custom feature places kelp columns of any height, up to sea level. Vanilla kelp tops out at about 25 blocks.
- **Brine pools:** use vanilla water with a sub-biome water colour; the "lake" edge is a raised ring of mussel-bed and tuff. No new fluid.
- **Underwater fog:** each ocean biome sets `water_fog_color`, darker with depth.
- **Coasts:** see Biome layout → Coasts.

## Water and Streams Reflowing

Streams Reflowing owns rivers and streams; this mod owns every other water body and the terrain the rivers flow through.

| Water feature | Owner | Notes |
| --- | --- | --- |
| Streams, rivers, where they join, downstream flow | Streams Reflowing | Uses plain `minecraft:water`; marks its streams and lakes as river for spawns |
| Oceans, sea level, coasts | This mod |  |
| Fjords and flooded valleys | This mod | Carved below sea level by terrain |
| Interdune lagoons (Maranhao Dunes) | This mod | Feature after terrain |
| Rice paddies | This mod | Terrace feature, 1-block-deep water |
| Hot springs, travertine lakes | This mod | Features with sub-biome water colour |
| Atoll lagoons | This mod | Part of ocean terrain |
| Waterfalls on cliff and gorge walls | This mod | Streams Reflowing disables vanilla Overworld springs, so add a waterfall feature: a water source set into a cliff face, at controlled density per biome |
| Canyon rivers (Colorado Plateau) | This mod | The canyon floor is held at one level (Y 80) with a channel down its middle; `realterra:canyon_river` fills it to Y 79 and greens the banks. Decided from the 2D terrain height, so every chunk agrees and it cannot leak |
| Gorge water (Hamersley Gorges, Takachiho Gorge, Icelandic Highlands) | This mod | `realterra:gorge_water` on gorge floors |

### Integration rules

1. Turn vanilla river carving off. Do not place `minecraft:river` from the biome source; Streams Reflowing supplies rivers.
2. Declare Streams Reflowing as a required dependency in `fabric.mod.json`.
3. Use its config, not code, for stream frequency, width, meander and depth. Ship a recommended config file with the mod.
4. Check that its terrain sampling copes with Y −512 to 1024 and the custom density functions in Phase 1. Report any problems before building biomes on top.
5. Test with C2ME absent first. Streams Reflowing notes past issues with parallel chunk generation mods.

## New blocks

Every new block is a recolour or a reshaped variant of vanilla art, so the mod still reads as vanilla. Textures are 16×16, derived from the vanilla texture with a palette shift. Each block gets a loot table, item, tags (mineable, sound group) and English lang entries.

### Slabs

| Slab | Base block | Special behaviour |
| --- | --- | --- |
| Grass slab | Grass block | Biome tint via colour provider; turns to dirt slab when a solid block is on top; supports snow layers |
| Dirt, coarse dirt, rooted dirt, podzol, mud slabs | Vanilla blocks | Hoe and shovel interactions as their base block |
| Moss slab | Moss block |  |
| Gravel, sand, red sand slabs | Vanilla blocks | Do not fall |
| Black sand slab, white sand slab | New sands below | Do not fall |
| Calcite, deepslate, basalt, smooth basalt, dripstone slabs | Vanilla blocks |  |
| Packed ice slab | Packed ice |  |
| Snow slab | Snow block on the bottom half of a smoothing slab | Runtime only: replaces a smoothing slab when snow falls on it, remembers the slab underneath and turns back into it when the snow melts |
| Terracotta slabs | Plain terracotta + the colours used in banding (red, orange, yellow, white, brown, black, light blue) |  |

All slabs are waterloggable, as vanilla slabs are.

### Bark slabs and trunk blocks

Tree trunks use wood blocks (bark on all faces) plus a slab with the identical bark texture. Vanilla has no bark slabs, so add one for every wood used in trees: oak, spruce, birch, jungle, acacia, dark oak, mangrove and cherry, plus the new redwood, baobab, dragon's blood, palm (ringed bark) and red pine woods. Bark slabs behave like wooden slabs (axe, burnable, waterloggable).

### Ground

| Block | Based on | Use |
| --- | --- | --- |
| Black sand | Sand, recoloured dark grey | South Iceland Coast beaches; falls like sand |
| White sand | Sand, near white | Maranhao Dunes, Socotra Coast, Maldivian Atolls |
| Fallen leaves (gold, red) | Thin carpet layer | Japanese Ginkgo Forest, autumn forests |
| Mussel bed | Recoloured blackstone | Brine pool rims |

### Leaves (all decay and drop saplings or nothing, like vanilla)

| Leaves | Colour | Biomes |
| --- | --- | --- |
| Japanese maple leaves | Deep red | Takachiho Gorge, Japanese Lily Fields |
| Ginkgo leaves | Gold | Japanese Ginkgo Forest |
| White blossom leaves | White (recolour of cherry leaves, with falling petal particles) | Hokkaido Volcanic Plain |
| Dragon's blood leaves | Dark grey-green | Socotra Highlands |
| Larch leaves | Yellow | Patagonian Forest, Sichuan Travertine Lakes, Scandinavian Taiga |
| Autumn leaves | Red, orange, yellow (three blocks) | Sichuan Travertine Lakes, autumn forests |

### Wood

| Block | Note |
| --- | --- |
| Redwood log, wood | Red-brown bark |
| Baobab log, wood | Smooth grey-brown bark |
| Dragon's blood log | Pale grey bark |
| Palm log, wood | Ringed grey-brown bark |
| Red pine log, wood | Red-orange flaky bark |

No planks, stairs, doors or other wood sets at first. Logs drop themselves and can be crafted into vanilla planks of the nearest colour.

### Plants

| Plant | Shape | Biomes |
| --- | --- | --- |
| Pampas grass | Two-block tall grass, white plume | Aso Grasslands |
| Red spider lily | Flower | Japanese Lily Fields |
| Golden tall grass | Two-block tall grass, tinted gold | Hokkaido Volcanic Plain, Patagonian Steppe, Great Rift Valley Savanna |
| Rice plant | Crop-like, grows in shallow water | Rice terraces |
| Tundra shrub (rust, red) | Small bush | Tundra biomes |
| Spinifex | Spiky grass tuft | Australian biomes |

### Ocean

| Block | Light level | Biomes |
| --- | --- | --- |
| Glow kelp | 6 | Deep kelp edges, Sargasso Sea |
| Glowing coral block and fan (blue, violet) | 8 | Great Barrier Reef cracks, deep seamounts |
| Glowing tube worms | 10 | Mid-Atlantic Ridge |

## Trees and vegetation

Common species are generated in code as the world builds; signature species come from a curated library of templates. Every tree follows the build rules below without exception.

### Build rules

1. **One trunk block per tree.** Trunk and branches use a single block type: the species' wood block (bark on all six faces), never the log with end grain showing.
2. **Slabs only as bark slabs.** Slabs are allowed in trunks and branches only if they carry the identical bark texture (see Bark slabs in New blocks). Use them for tapering, ridges, buttresses and smoothing curves.
3. **Full blocks and slabs only.** No stairs, fences, walls, trapdoors, buttons or any other shape.
4. **Leaves are full blocks only.** No leaf slabs, carpets or partial shapes in crowns.
5. **Two leaf blocks per crown are allowed** (a main colour plus a darker or lighter accent) for depth.
6. **Leaf decay:** every leaf block must be within 6 blocks of a trunk block. Large crowns get hidden branches of the same wood block running inside the canopy.

### Generation approach

- **Generated species:** a rule-based generator places trees at runtime. Rules per species: trunk height range, lean, taper, branch split count and angle, branch length, and leaf clusters shaped by noise around branch tips. Each tree gets its own seed, so forests never repeat.
- **Signature species:** a tree factory tool (offline, same rule system) produces hundreds of candidates; the owner keeps the best 6–10 per size class and hand-fixes any as needed. Kept trees are saved as `.nbt` under `data/realterra/structure/trees/<species>/`. Placement rotates and mirrors them (8 variants each).
- **Preview command:** `/realterra tree <species> <seed>` places a tree in front of the player for tuning.
- Placement anchors the trunk base 1–2 blocks into the ground and skips spots where the footprint slope exceeds the species limit.

### Signature species (references supplied)

| Species | Size | Trunk | Branches and crown | Blocks | Biomes |
| --- | --- | --- | --- | --- | --- |
| Coast redwood | 45–110 blocks tall | 4×4 to 7×7 at the base, tapering to 2×2 near the top; wide buttress flare at the ground; vertical bark ridges made from bark slabs and offset full blocks | Bare for the lower 55–65%; short thick branches above ending in flat pads of leaves 2–3 thick; narrow, irregular crown with a rounded or broken top | Redwood wood + slab; spruce leaves with jungle leaves accent | Northern California Redwoods |
| Dragon's blood tree | 10–18 tall, crown 15–25 wide | Short thick trunk, 2×2 to 3×3, 4–8 blocks before the first fork | Forks repeatedly (2, 4, 8 limbs) at about 45° upward, forming an upturned umbrella; dense crown 3–4 thick with a flat underside and a gently domed top | Dragon's blood wood + slab (pale grey); dragon's blood leaves | Socotra Highlands |
| Baobab | 12–25 tall, trunk 4–8 wide | Four trunk forms: swollen bottle, straight cylinder, flared base with deep ridges, and tall avenue form; ridges from bark slabs | Short stubby limbs at the very top. Full-crown form: flat-bottomed dome 10–18 wide, 3–5 thick. Avenue form (Menabe): tall trunk, small tight crown | Baobab wood + slab (grey); jungle leaves with oak leaves accent | Menabe Baobab Plains |
| Palm | 10–20 tall | 1×1, leaning or gently curved; curve smoothed with bark slabs | 6–10 fronds, each 1 block thick, rising briefly from the crown then arching and drooping 6–10 blocks; fronds 2 blocks wide near the crown, 1 wide at the tip | Palm wood + slab (ringed bark, new); jungle leaves | Hejaz Wadis (date palm), Maldivian Atolls islets, tropical coasts (coconut form) |
| Japanese red pine | 12–22 tall | 1×1 to 2×2, leaning and twisting, red-orange bark | Few long sideways branches ending in flat, cloud-like leaf pads 2 thick | Red pine wood + slab (new); spruce leaves | Hokkaido Volcanic Plain, Japanese biomes |

Reference notes: the supplied palm and dragon's blood builds use mixed trunk blocks and stairs. Take only their shapes; rebuild them under the build rules. The Japanese red pine still needs a reference image.

### Generated species

| Species | Shape | Blocks | Biomes |
| --- | --- | --- | --- |
| Spruce and fir | Tall narrow cones, some dead tops | Spruce wood; spruce leaves | Norwegian Fjords, Scandinavian Taiga, Rocky Mountain Lakes |
| Lodgepole pine | Very straight, thin, crown in the top third | Spruce wood; spruce leaves | Rocky Mountain Geyser Basin |
| Larch | Sparse cone; dwarf form in tundra | Spruce wood; larch leaves | Patagonian Forest, Sichuan Travertine Lakes, Siberian Tundra |
| Japanese cedar | Tall straight trunk, dense narrow cone | Spruce wood; spruce leaves | Takachiho Gorge |
| Japanese maple | Wide, low, layered dome on a thin dark trunk | Dark oak wood; Japanese maple leaves | Takachiho Gorge, Japanese Lily Fields |
| Ginkgo | Upright, open crown | Oak wood; ginkgo leaves | Japanese Ginkgo Forest |
| White blossom tree | Spreading, twisted trunk | Cherry wood; white blossom leaves | Hokkaido Volcanic Plain |
| Southern beech | Low, wind-bent, flattened crown | Oak wood; dark oak leaves | Patagonian Forest, Southern Alps, Fiordland |
| Autumn broadleaf | Round dense crown on a thin dark trunk | Dark oak wood; autumn leaves (red, orange, gold) | Sichuan Travertine Lakes |
| Birch | Slim, small crown | Birch wood; birch leaves | Norwegian Fjords, Scandinavian Taiga |
| Umbrella acacia | Flat wide crown on a thin forked trunk | Acacia wood; acacia leaves | Great Rift Valley Savanna, Hejaz Wadis, Sahel Scrub |
| Eucalyptus | White trunk, open irregular crown | Birch wood; jungle leaves | Hamersley Gorges, Kimberley Scrubland |
| Juniper | Low, twisted, shrubby | Spruce wood; dark oak leaves | Colorado Plateau |
| Mangrove | Arched prop roots above water, low crown | Mangrove wood; mangrove leaves | Phang Nga Bay |
| Tropical jungle tree | Tall trunk, broad layered crown | Jungle wood; jungle leaves | Ha Long Bay, Phang Nga Bay, rice terraces |

The supplied red round-crowned tree reference guides the Japanese maple and autumn broadleaf crowns.

### Excluded species

Tree ferns and bottle trees are not built. Fiordland uses southern beech rainforest; Socotra Coast uses low scrub and scattered dragon's blood trees.

### Ground cover

- Plant patches use noise-masked placement, so cover comes in natural clumps and clearings instead of even spread.
- Each biome defines grass, flower and shrub weights. Pampas, lilies and golden grass form large continuous fields.
- Fallen logs: a feature places 4–12 block horizontal trunks of the local wood block, with moss carpet on top, in forest biomes.

## Compatibility, performance and config

The mod must run on a dedicated server with Cobblemon, generate chunks at acceptable speed in a 1,536-block-tall world, and expose its tuning values in one config file.

### Compatibility

- **Cobblemon:** tag every biome with the right vanilla, `c:` (conventional) and Cobblemon biome tags, for example `#cobblemon:is_ocean`, `#cobblemon:is_mountain`, `#c:is_desert`, `#minecraft:is_forest`. Keep one tag mapping table in a single data folder so it's easy to review.
- **Vanilla structures:** villages, shipwrecks, ruins and so on must still place. Add the new biomes to the right `has_structure` tags and check that ocean monuments and shipwrecks place sensibly in deep water.
- **Other worldgen mods:** not supported alongside (Terralith, Tectonic, Lithostitched and similar). Log a clear warning at startup if one is detected.
- **Client:** Sodium compatible. Shader packs are out of scope.
- **Existing worlds:** not supported. Document that the mod is for new worlds only.

### Performance budget

- Target: chunk generation no more than 3× slower than vanilla 1.21.1 on the same machine, measured with a pre-generation run of a 2,000-block radius.
- Density functions must be cacheable (`flat_cache`, `cache_2d`, `interpolated`) wherever the value does not change with Y.
- Slab smoothing and cliff painting read only the current chunk plus a 1-block border. No cross-chunk loading.
- No per-tick systems. Geysers and petal particles are client-side display ticks only.

### Config (`config/realterra.json`)

| Key | Default | Purpose |
| --- | --- | --- |
| `cloudHeight` | 300 | Vanilla cloud layer Y |
| `verticalScale` | 2.5 | Terrain height multiplier |
| `horizontalScale` | 1.0 | Terrain stretch multiplier |
| `biomeScale` | 1.0 | Climate noise stretch multiplier |
| `slabSmoothing` | true | Turn the slab pass off for performance testing |
| `boulderDensity` | 1.0 | Global boulder multiplier |
| `waterfallDensity` | 1.0 | Cliff waterfall multiplier |

Worldgen-affecting keys apply only to newly generated chunks. Changing them on an existing world will cause seams; say so in the config comments.

## Project structure and build phases

Build in seven phases. Each phase ends with a new test world and a short report listing what was checked, with screenshots from fixed seeds and coordinates.

### Project layout

```
realterra/
  build.gradle, gradle.properties        Fabric Loom, MC 1.21.1, Java 21
  src/main/java/.../realterra/
    RealTerra.java                       Main entry point, registries
    RealTerraClient.java                 Colour providers, render layers, cloud mixin
    config/                              Config load and save
    block/                               Slabs, sands, leaves, logs, plants, glowing blocks
    worldgen/density/                    Custom density function types (archetypes)
    worldgen/surface/                    Custom surface rule conditions (slope, strata)
    worldgen/feature/                    Slab smoothing, boulders, tree templates, waterfalls, hot springs, kelp, terraces
    mixin/                               Cloud height
  src/main/resources/
    fabric.mod.json, realterra.mixins.json
    assets/realterra/                    Blockstates, models, textures, lang
    data/realterra/worldgen/             biome, density_function, noise_settings, configured_feature, placed_feature
    data/realterra/structure/trees/      Tree templates
    data/minecraft/dimension_type/overworld.json
    data/minecraft/worldgen/world_preset/normal.json
    data/*/tags/worldgen/biome/          Biome tags (vanilla, c, cobblemon)
```

### Phases

1. **Foundation.** Project setup, config, dimension type (Y −512 to 1024), cloud mixin, rescaled stone layers and ores, base noise router (continents, erosion, ridges, warp) with placeholder vanilla biomes. Streams Reflowing installed and checked against the new height.
2. **Surface systems.** Slope condition, cliff painting, strata bands, all new slabs, slab smoothing, boulders and scree. Test on placeholder biomes.
3. **First biome set.** One biome per band to prove the pipeline: Norwegian Fjords, Saharan Erg, Colorado Plateau, Aso Grasslands, Great Rift Valley Savanna, Chukotka Tundra, plus Monterey Kelp Forest and Abyssal Plain.
4. **Landform archetypes.** All custom density functions from the Terrain shaping table, each with its biome.
5. **Remaining land biomes.** All biomes from the Land biomes table (including Guilin Karst and Moab Red Rock Country), the interdune lagoon feature, the snow slab, transition biomes, altitude zones, blocks and tree templates per biome.
6. **Oceans and caves.** All ocean biomes, bioluminescent blocks, giant kelp, brine pools, vents, giant cavern layer, Great Blue Hole.
7. **Integration and polish.** Cobblemon and structure tags, compatibility warnings, performance pass to the budget, config comments, README.

### Acceptance criteria

- [ ] A new world loads without errors on a dedicated server with Cobblemon and Streams Reflowing.
- [ ] Peaks reach about Y 900 and the deepest trench about Y −480.
- [ ] Main biomes measure 2,000–5,000 blocks across when mapped with a biome-map tool.
- [ ] No border shows a hard straight line in terrain or ground cover.
- [ ] No crafted or processed block appears anywhere in generated terrain (automated scan of a 1,000-block radius).
- [ ] One-block steps on grass, sand and snow are smoothed by slabs or snow layers.
- [ ] Every biome carries Cobblemon spawn tags; Cobblemon spawns appear in each.
- [ ] Chunk generation stays within 3× vanilla time.
- [ ] Vanilla clouds sit at Y 300 and the value can be changed in config.

### Open questions (answered)

- ~~Should the fantasy screenshots (misty gorge, red arches, autumn karst) become extra biomes, such as Guilin karst or Utah arch country?~~ Yes: add Guilin Karst (rounded karst towers, autumn mixed forest, slow green rivers) and Moab Red Rock Country (red sandstone fins and natural arches, from the 3D density). No separate misty gorge biome.
- ~~Should China get more biomes (Guilin karst, Zhangye rainbow mountains, Gobi, Tibetan Plateau)?~~ No extra biomes beyond Wulingyuan Pillars, Sichuan Travertine Lakes and Guilin Karst.
- ~~Grand Canyon and Yellowstone are named Colorado Plateau and Rocky Mountain Geyser Basin to avoid national park names. Confirm or rename.~~ Keep Colorado Plateau and Rocky Mountain Geyser Basin.
- ~~Final mod name and id.~~ Keep `realterra` for now.
