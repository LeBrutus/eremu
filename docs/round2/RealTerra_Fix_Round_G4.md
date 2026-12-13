# RealTerra — Fix Round G4 (owner review of gallery G5)

The owner reviewed every image in gallery G5 and all 9 maps (seed 12345, 777, 20261206). **The world is not close to the spec.** Your own problem list (13 items, most marked fixed or n/a) missed the biggest problems. Most of them are structural: base relief, landform identity, surfaces. They are not detail problems. Fix the foundations first, in the order below. Do not decorate broken geometry.

Keep working unattended, with the same rules: one branch per batch, gates, STATUS.md, PROGRESS.md, a gallery after each batch sent to me with SendUserFile (proactive), and never touching protected constraints. Speed is acceptable now (1.35x Chunky, 2.07x teleport fill). Do not regress it by more than 10%.

---

## 0. How you review images from now on (mandatory)

Your self-review was too lenient. Two examples: you "fixed" Alabaster by flooding the plateau, when the spec wants a raised chalk plateau, and you marked cave holes "n/a".

- For every biome, score each A9 dimension 0–5 against its **written** Part B and A7/A7.1 requirements: silhouette, geological coherence, face articulation, slope integration, water realism, ecology, material coherence, scale, repetition. Put the scores in the gallery. A biome is done only when every score is ≥ 3, and ≥ 4 for its signature feature.
- Fix causes, not symptoms. If the spec says "plateau 30–80 above sea", a fix that removes the plateau is a regression.
- Review the **maps** (height, biome, rivers) as carefully as the screenshots. Most of the problems below are visible on the maps.
- "n/a" and "camera issue" are allowed only with proof: a cutaway or block dump that shows the terrain is correct.
- Deep-sea biomes (Mariana Trench, Mid-Atlantic Ridge, Emperor Seamounts, Blue Hole, Abyssal Plain) currently render as flat grey water. Add **underwater renders** and **vertical cross-section images** (side view of a 1-block slice, coloured by block) so they can be judged.
- Wait until all chunks are drawn before taking a screenshot. White or black squares in images are not acceptable.

---

## 1. Random mountains everywhere (highest priority)

**Seen:** steep hills and peaks in biomes that should be flat or gentle: Chukotka and Siberian tundra (snowy mountains), Malagasy Highlands (a huge bare slope), Najd (brown mountains), Saharan Erg (a sand mountain), Northern Thai and Mù Cang Chải (stone mountains), Japanese Ginkgo Forest (bare stone mountain), Patagonian Forest, Redwoods (grey stone mountain), Geyser Basin (a snowy hill), Hokkaido "plain" (one big dome), Aso. The 20261206 height map is covered in small round bumps and isolated cones. Mountains also stand alone instead of forming ranges.

**Cause to fix:** a mountain or hill term is applied everywhere. Relief is not driven by the landform and biome plan.

**Required:**
1. Give every biome a **relief envelope** in the source tables: maximum local relief over 500 blocks, typical slope, and landform family. Starting values:
   - **Flat** (relief ≤ 25 blocks per 500, slopes mostly < 10°): Chukotka Tundra, Siberian Tundra, Patagonian Steppe, Menabe, Sahel, Great Rift Valley floor, Kimberley, Japanese Lily Fields, Exmouth tops, Polar coasts.
   - **Rolling** (≤ 60 per 500): Aso Grasslands, Malagasy Highlands (smooth green hills; steep only inside lavaka), Black Forest, Karelian Birch Forest, Japanese Ginkgo Forest, Sagano, Hokkaido Plain (except the single volcano), Najd, Saharan Erg and Namib (dune relief only, see §3), Scandinavian Taiga, Socotra Highlands.
   - **Hilly or dissected** (≤ 150): Redwoods (ravines), Northern Thai and Mù Cang Chải (hills for terraces), Takachiho (gorge cut into a plateau), Colorado, Moab, Hamersley, Tuwaiq, Bungle Bungle, Wulingyuan, Guilin.
   - **Mountain** (full height): Norwegian Fjords, Fiordland, Southern Alps, Patagonian Andes, Icelandic Highlands, Antarctic Peninsula, Rocky Mountain Lakes.
2. Mountains belong to **ranges**: long, connected chains along a structural direction from the continental plan, with foothills and passes. No isolated round cones outside volcano biomes. Volcanoes: one dominant cone per Hokkaido instance; Azores and Aeolian islands are asymmetric and eroded, not perfect polygons.
3. Use biome-weighted blending of the relief envelope, so a flat biome next to a mountain biome rises through foothills over 300–800 blocks instead of growing bumps.
4. QA gate: a slope and relief histogram per biome on 3 seeds. Fail if a flat or rolling biome exceeds its envelope in more than 5% of its area.

## 2. Land and ocean layout

**Seen:** seeds 12345 and 777 are about 85% ocean within 10k of spawn. Ocean basins are visible polygons with raised ridges along the cell borders. The islands on seed 777 are three identical round blobs with identical plateau rings. Volcanic islands are perfect cones and polygons. Spawn is in the ocean.

**Required:** land should cover about 40–55% of a 60k map, with continents 10–25k across (spec §1.1). Spawn must be on land. No Voronoi seams or ridges between ocean biomes: blend sea-floor depth smoothly across cell borders. Islands: varied shapes and sizes, no two alike, with irregular coastlines.

## 3. Maranhão Dunes (owner's explicit complaint) and all dune biomes

**Seen:** the "dunes" are grey/white stone-like mountains with stair steps. The lagoons are a grid of rectangular cells at different water levels ("grid lock"), and some are the open sea.

**How it must work:**
1. **Dunes are sand.** Maranhão uses white sand (plus sandstone only below 3 blocks). No stone, calcite or concrete on dune surfaces.
2. **Dune shape:** wind-aligned transverse and barchanoid ridges from one regional wind direction per biome instance. Each crest is curved and broken by gaps and branches, never straight parallel stripes. Profile: a long gentle windward slope (5–12°) and a steep lee slip face near sand's angle of repose (about 30–34°, i.e. 3 blocks rise per 5 run). Crest height 8–30 blocks above the interdune floor. Spacing 60–200 blocks, varying.
3. **Water comes from below:** a smooth, low-frequency **water table** field sits a few blocks above the interdune floor. Every closed interdune hollow whose floor is below the water table becomes a freshwater lagoon. Its level is the lower of the water table (rounded) and the hollow's own spill height. Plan each lagoon as **one flood-filled basin with ONE flat water level**, planned in macrotile space so it is identical across chunk borders. Never per-cell or per-chunk levels: that is the cause of the grid.
4. Lagoons are long and curved, following the dune troughs. Sizes vary (5–150 blocks). They are separated by sand shoulders at least 2 blocks wide and stay 32+ blocks from the sea. They are turquoise and shallow at the edges (1–2 deep) and deeper in the middle (3–6). Sand shores, with no grass ring.
5. Apply the same dune model, without the lagoons, to **Saharan Erg** (star and crescent dunes, broad pans) and the **Namib Coast** (orange sand, taller crests that taper before the shore). The Saharan Erg is currently a sand mountain, and the Namib is flat orange and tan blotches.
6. QA: count lagoon water bodies; every one has a single water level. Water-level seams = 0. No flowing water anywhere in the biome.

## 4. Staircase contour lines (seen almost everywhere)

**Seen:** a dark line at every 1-block step on snow, sand and grass: Aso, Lily Fields, Siberian Tundra, both Antarctic biomes, the Saharan Erg, Exmouth, Namib, River Arid, Alabaster, Patagonian Steppe and the polar ocean ice.

**Required:** finish §4.9 of the spec properly.
- **Snow:** use snow layers (1–8) for half-steps and smooth slopes on snow-covered ground, the standard technique.
- **Sand and grass:** use the slab pass on smoothed contours, so each 1-block step gets a half step. The slab-type list must include sand, red sand, snow, grass and dirt equivalents.
- Smooth contours before surfacing: no 1-block zig-zags, and similar terrace widths between neighbouring levels.
- QA: in flat and rolling biomes, more than 60% of 1-block steps must have a half-step.

## 5. Vertical stripes and flat walls

**Seen:** ice shelf front (vertical comb), Fiordland walls (vertical grooves), Wulingyuan and Guilin towers (striped cylinders), Ha Long (striped cones), the Sahel slab (a vertical striped wall standing in the sea), the Tuwaiq face (a flat planar wall), and the Antarctic nunatak (a smooth black cylinder).

**Required:** remove every vertically stretched noise from palettes (A4.4, A4.8). Faces need horizontal structure: beds, ledges, notches and benches from the geological coordinate q, plus rounded lobes and promontories (A4.1). Karst and sandstone towers have varied necks, ledges and shoulders and a common base, and are never straight extrusions. Ice shelf fronts have horizontal blue compression bands, not vertical stripes.

## 6. Bare slopes with the wrong surface

**Seen:** Malagasy (all mud and terracotta, no grass), Black Forest (pink and grey speckle under the trees), Najd (brown and orange blotches), Redwoods, Patagonian Forest and Northern Thai (bare grey stone), Rocky Mountain Geyser Basin (pink and white blotches).

**Required:** apply the soil-depth rule (A4.7). Grass, podzol or dirt goes on every slope below about 40° in vegetated biomes. Rock appears only on steep faces, ridges and wear zones. Black Forest floor: podzol, coarse dirt, moss and ferns, with granite only on tors. Malagasy: green grass hills, with red soil only inside lavaka and on fan surfaces. Fix §1 first, because many bare slopes come from slopes that are too steep.

## 7. Biome identity missing (signature features absent)

Each item below must be visible in that biome's overview and signature shots:

- **Alabaster Coast:** revert the flooding fix. Build a raised grassy plateau 30–80 blocks above the sea ending in white chalk cliffs (calcite and white tones with thin dark flint bands), arches and a shingle pocket beach. Remove the "wedding cake" stepped stacks.
- **Colorado Plateau:** a real canyon with a river at the bottom, stepped walls and buttes. It is currently a flat orange plain.
- **Takachiho Gorge:** a narrow curving gorge with green-blue water and column walls. It is currently only forest.
- **Northern Thai and Mù Cang Chải:** contour-following rice terraces with flat water-filled paddies and bunds on hillsides. They are currently stone mountains and a flooded sand plain.
- **Rocky Mountain Geyser Basin:** blue pools with orange and yellow mineral rings and a pale sinter apron in a flat basin.
- **Sagano Bamboo Grove:** dense bamboo stands on rolling ground with paths. It is currently a tall-grass field and a stone wall.
- **Menabe Baobab Plains:** dry flat red plain with baobab groups. It is currently flooded, with a giant stone pillar.
- **Siberian and Chukotka Tundra:** flat wet tundra with ponds and meandering rivers. They are currently snowy mountains.
- **Hokkaido Volcanic Plain:** a golden meadow plain with ONE dominant volcano.
- **Saharan Erg and Namib:** see §3.
- **South Iceland Coast:** a black beach, basalt column bundles at the headlands and sea stacks. It currently has black rock blobs scattered on flat grass and a single giant tower.
- **Norwegian Fjords:** a deep U-shaped sea trough between high walls. Fix the "water wall" (water standing above sea level as a vertical face).
- **Fiordland:** rounded shoulders over steep wet walls with waterfalls. Its overview is currently a rounded green hill.
- **Mariana Trench, Mid-Atlantic Ridge, Emperor Seamounts, Blue Hole:** prove them with underwater and cross-section renders.

## 8. Foreign objects and wrong neighbours

**Seen:**
- Giant spires and slabs dropped into unrelated biomes: the Sahel (a striped slab in the sea), the Azores (a polished rectangular tower), Socotra Coast (a spire), Menabe (a pillar), Coral Triangle (huge walls), Gulf of Mexico (a floating tower over the brine pools), the tropical river (tilted, overhanging towers).
- An Antarctic ice shelf directly beside Scandinavian Taiga.
- Karst towers next to many ocean biomes.

**Required:** tower, pillar and spire features may only spawn in their own biomes (Wulingyuan, Guilin, Ha Long, Phang Nga, South Iceland stacks), with a core-distance margin. No overhanging tilted towers. No floating features. Climate-compatible neighbours only (spec §1.1): polar ocean and ice shelves never touch temperate land.

## 9. Wrong trees per biome

**Seen:** Socotra-style dark trees with flat teal canopies in Colorado, Moab and Hejaz. Acacia-like trees in Mù Cang Chải and Northern Thai. Autumn multi-colour forests in Guilin and Ha Long.

**Required:** check the template-to-biome mapping table against `realterra_tree_species.json` biome lists, and add a gate that fails on any species placed outside its listed biomes.

## 10. Water

**Seen:**
- Rivers made of chained circular pools (beads) on the 20261206 map.
- Straight right-angle river segments (River Arid).
- Circular lakes.
- Water standing above sea level as walls (fjords).
- Lagoon seams (Maranhão).

**Required:** rivers are continuous channels of varying width that widen downstream, with lakes only where a real basin exists, and natural lake shapes. Add a gate: 0 water columns with an unsupported vertical water face.

---

## Order of work (one branch per batch, gates after each)

1. **G4a:** §1 relief envelopes and mountain ranges, and §2 land/ocean layout. Re-render the maps first; maps must pass before any screenshots.
2. **G4b:** §4 contour smoothing (snow layers, slabs) and §6 surfaces.
3. **G4c:** §3 dunes and Maranhão lagoons.
4. **G4d:** §5 faces, and §8 foreign objects and neighbours.
5. **G4e:** §7 biome identity, biome by biome, worst score first.
6. **G4f:** §9 trees and §10 water.
7. **G4g:** full regression and a new gallery with before/after at the same camera positions and scores for every biome.

After every batch, send me the updated gallery. When everything scores ≥ 3, continue with the lowest-scoring biomes until I'm back.
