# RealTerra — Unified World Generation and Terrain Art Specification

**Status:** proposed Round 2 implementation contract, revision 3 (8 December 2026; revision 2 plus terrain-art techniques review: new A4.6–A4.9, corrected talus sorting, owner leaf-accent rule restored, change log in A11). Target: Fabric / Minecraft 1.21.1. Audience: implementation agent and terrain QA reviewer.

## A. Authority and implementation mandate

This single document combines the owner’s Round 2 Brief and template contract with a research-informed terrain architecture and visual acceptance standard. Part A supplies new proposed implementation requirements; Parts B and C retain the owner’s detailed catalogue and asset contract. Where Part A explicitly clarifies a conflict, use that clarification provisionally and record it in PROGRESS.md; otherwise Part B wins over Part C. Do not silently remove features. Numeric parameters newly introduced here are calibration starting points, not claims of measured production performance. Preserve world height Y -512 to 1024, sea level 63, mod id, natural whitelist, structure compatibility, and new-world-only policy. No runtime procedural trees or discrete rock meshes; terrain-scale density shapes and sediment/pebble assemblages remain permitted as in the brief. Do not introduce sounds or ambient particles. No need for the owner to play-test each batch: run automated gates, retain evidence, and mark subjective visual approval pending. If a hard blocker occurs, isolate the affected work and document it; do not pretend it passed or alter protected constraints. Continue independent safe work in a separate branch if possible. No unapproved destructive migrations.

## A1. Research and visual target

Professional terrain workflow: establish mass and silhouette; shape valleys and ridges; carve erosion; rebuild resistant rock; deposit sediment; paint coherent geological materials; add ecological layers; inspect from multiple distances. Minecraft's official interview with terraformer Consue emphasizes observing natural patterns, talus, scale exaggeration and legible palettes. WorldPainter documents custom grayscale brushes, material mixtures and layers. Gaea separates primary forms from surface treatment; World Machine links erosion to flow, wear, deposition and soil masks. Hydrology-based research builds drainage graphs before carving terrain. These are principles to translate to a deterministic live world generator, not a requirement to install proprietary tools or copy anyone's assets.

Research links:
- https://www.minecraft.net/fi-fi/article/terraforming-minecraft
- https://www.worldpainter.net/trac/wiki/CustomBrushes
- https://www.worldpainter.net/trac/wiki/Manual/Concepts
- https://docs.gaea.app/using/using-gaea/crafting-the-surface/index.html
- https://help.world-machine.com/topic/device-erosion/
- https://help.world-machine.com/topic/device-strata/
- https://doi.org/10.1145/2461912.2461996 — Génevaux et al., hydrology-first terrain
- https://doi.org/10.1111/cgf.12820 — uplift and fluvial erosion
- https://doi.org/10.1111/cgf.13814 — procedural riverscapes
- https://doi.org/10.1111/cgf.15033 — analytical erosion
- https://blog.runevision.com/2026/03/ — runevision, analytic slope-aligned erosion filter (Phacelle noise); C# reference gist linked from the post
- https://help.world-machine.com/topic/device-erosion/ — flow, wear, deposition and soil masks for texturing
- https://docs.quadspinner.com/Guide/Using-Gaea/Erosion.html — layered erosion passes, selective processing, why flow must not drive texture alone
- https://westeroscraft.com/docs/building/fundamentals/gradients — block gradient ordering and failure modes
- https://www.mcmiddleearth.com/community/goto/post?id=17453 — MCME Misty Mountains build guide (valleys, glaciers, snow and grass lines, brush workflow)
- https://iquilezles.org/articles/morenoise — derivative-based fbm (slope-damped octaves)

### Reference index (ZIP order; filenames are authoritative)

| ID | Filename | Required observable quality |
|---|---|---|
| R01 | 7dfc25702545aa9eced957f5a96fded8.jpg | Dense conifer canopy; ragged clearing edge; rolling flower meadow; sparse solitary trees |
| R02 | a2fef1fc8423754769502f02b981210b.jpg | Rounded coastal headlands, irregular cliff faces, grassy shelves, cave mouth, narrow inlets |
| R03 | c149b03a56f2d12b40f8d8860928f7e5.jpg | Rock ribs crossing grassy mountainside, branching gullies, low valley and continuous distant ridges |
| R04 | a525af2b2984d328f11b22a6d54f23a0.jpg | Broad vegetated hills interrupted by exposed rock bands, embedded boulders and patchy soil |
| R05 | a7098e7ce6f9c26c11b3200009f2637c.jpg | Irregular wetland mosaic, low islands, shallow water margins and plant clumps |
| R06 | 576282ad55406138500da4563dd5ff2f.jpg | Deep dissected plateau, branching rock ribs, irregular cliff benches, forested basin |
| R07 | b86fbb6d25ef13b3dcc6193074f5197c.jpg | Mixed tree heights and individual crown colours, layered forest floor, stream and mountain backdrop |
| R08 | 610fb8931024694fa511d8ee6686f22e.jpg | Irregular concentric mineral bands, dark pool, broad pale sinter apron, forest edge |
| R09 | 6d06ebf7327bf6eae8522e44e4ce8074.jpg | Alpine lake, terraced rock faces and talus, clear tree line, distant snowy massif |
| R10 | 9b65a5e09648e1f4142981453a243abd.jpg | Continuous red strata on dissected mesas, sandy aprons, isolated remnants and branching channels |

Judge geometry and placement in unshaded vanilla first; shaders may be supplementary but cannot conceal defects. Do not assume the reference images identify actual geographic locations. Preserve the visual hierarchy: calm spaces make dramatic features readable.

## A1.1 Geographical and artistic reference contract (revision 2)

The second owner archive, `Archive (1)(1).zip`, contains 38 images (excluding macOS metadata). G01–G38 use archive order; exact filenames below are authoritative. These include real-world photographs, game art and images of unverified provenance. An inferred association is a visual design mapping, not a verified geographic identification. Preserve the existing R01–R10 Minecraft reference set. The G set defines recognizable landform identity and composition; the R set defines block-scale execution. Neither overrides the natural-block whitelist, existing asset contract, world height, climate compatibility or sea level. No copying game assets, buildings, characters, roads, lighting effects or shader-dependent appearance.

| ID | Original filename | Target / visual analogue | Observable requirement |
|---|---|---|---|
| G01 | `1_tianzishan_wulingyuan_zhangjiajie_2012.jpg` | Wulingyuan Pillars | Connected forested massif breaking into slender pillars; uneven summit elevations, deep shadowed corridors and distant layered ridges. |
| G02 | `779 Russian Bering tundra - ╨ÿ╨│╨╛╤Ç╤î ╨¿╨┐╨╕╨╗╨╡╨╜╨╛╨║.avif` | Chukotka Tundra | Low coastal terraces, broad rust/olive vegetation communities, sinuous water and distant ridges; no uniform shrub carpet. |
| G03 | `250e716ee776b6772a78669422a01b75.jpg` | Norwegian Fjords / rocky uplands (visual analogue) | Oblique exposed rock ribs separated by grassy benches; rock follows coherent ridge structure, not scattered vertical panels. |
| G04 | `7335d9_60e007f9e4974194a6beed1e898668d5~mv2.avif` | Socotra Highlands (illustrative) | Umbrella crowns separated into groves across rocky slopes; retain open sightlines and uneven canopy heights. |
| G05 | `amazing-rock-pillar-azure-water-ha-long-bay-descending-dragon-bay-gulf-tonkin-south-china-sea-vietnam-118408527.webp` | Ha Long Bay / Phang Nga Bay | Pale steep-sided island and narrow offshore tower, vegetated shoulders, sheltered turquoise channels and waterline notches. |
| G06 | `d59ae-ghost-of-tsushima_20200809204251-scaled-1.webp` | Aso Grasslands (game art) | Dense white plume patches following rolling slopes; sparse bare rock and green breaks; do not copy game textures. |
| G07 | `FO_rgJLVIAAQBO0.jpeg` | Siberian Tundra / braided floodplain (visual analogue) | Branching water and elongated sediment islands, irregular vegetation margins and broad open valley floor. |
| G08 | `G-6JMsVW4AADrdx.jpeg` | Guilin Karst / Takachiho Gorge (visual analogue) | Vegetated limestone-like walls surrounding enclosed green valley; wet recesses, layered depth and low open foreground. |
| G09 | `ghost-of-yotei-mount-yotei-landscape.avif` | Hokkaido Volcanic Plain (game art) | One dominating volcano with concave flanks and snow cap; broad golden meadow foreground, dark wooded foothill belts. |
| G10 | `guano-point.jpg` | Colorado Plateau | Continuous resistant beds, branching canyon network and broad stepped benches above a deeply incised river. |
| G11 | `images (2).jpeg` | Wulingyuan Pillars (inferred) | Tall tabular sandstone pillars with different widths, horizontal discontinuities, connected upper mass and green tops. |
| G12 | `images (3).jpeg` | Takachiho Gorge / autumn gorge (inferred) | Enclosed curving channel, irregular exposed walls, autumn canopy overhang and green-blue water; distinguish from giant dry canyons. |
| G13 | `images (4).jpeg` | Japanese Ginkgo Forest (art reference) | Gold canopy and leaf litter, dark trunks, sunlit gaps and coherent colour community; no unrelated colour mixes on one tree (species accent allowed, see A8). |
| G14 | `images (5).jpeg` | Japanese Lily Fields / autumn broadleaf (game art) | Red-orange hillside vegetation concentrated in coherent patches, contrasting open grass and distant misty ridges; not a mandate for buildings. |
| G15 | `images (6).jpeg` | Hokkaido / Japanese blossom landscape (game art) | White blossom grove near water, mossy banks, mountain backdrop and open gaps; do not add decorative structures or characters. |
| G16 | `images (7).jpeg` | Siberian Tundra (inferred) | Dark winding river in flat tundra, persistent snow bands on banks and subdued surrounding ground; no deep mountainous gorge. |
| G17 | `images (13).jpeg` | Rocky Mountain Geyser Basin (inferred) | Deep blue pool with irregular orange/yellow mineral fringe and pale apron; runoff follows gravity, not radial symmetry. |
| G18 | `images (12).jpeg` | Hejaz Wadis (inferred) | Dry sandy corridor between weathered sandstone masses, isolated trees at sheltered foot slopes and sediment ramps. |
| G19 | `images (11).jpeg` | Tuwaiq Escarpment (inferred) | Long caprock edge over broad desert plain, projecting promontories, stepped ribs and recessed erosion channels. |
| G20 | `images (10).jpeg` | Maranhão Dunes (inferred) | Curved pale dune crests enclosing elongated turquoise basins; linked visual pattern but separate hydraulic basins. |
| G21 | `images (9).jpeg` | Maranhão Dunes (inferred) | Open white sand sea, irregularly interlocking curved ridges, green-blue lagoons of varying sizes and depths. |
| G22 | `images (8).jpeg` | Northern California Redwoods (inferred) | Massive vertical trunks, shaded understory, irregular spacing and warm exposed forest floor; reference tree scale via existing assets. |
| G23 | `images (14).jpeg` | South Iceland Coast (inferred) | Jointed basalt bundles with broken steps, black beach and sea stacks; dark palette without uniform pillar heights. |
| G24 | `istockphoto-1471795582-612x612.jpg` | Namib Coast (inferred) | Orange dune sea approaches narrow dark coastal strip, wind-aligned crests and strong land/ocean contrast; omit road. |
| G25 | `images (15).jpeg` | South Iceland Coast (inferred) | Black open beach with isolated offshore needles, asymmetric stacks and natural surf-zone profile. |
| G26 | `Jiuzhaigou-National-Park-Five-FLower-Lake-with-fall-foliage.webp` | Sichuan Travertine Lakes | Transparent turquoise shallows with submerged branches and stones, orange/gold forest patches and dark deeper water. |
| G27 | `images (16).jpeg` | Icelandic Highlands (inferred) | Incised meandering gorge in open mossy upland; uneven rock wall ledges and broad relatively calm upland. |
| G28 | `images (17).jpeg` | Socotra Coast (inferred) | Wide pale sand shallows and turquoise reef-like gradient against steep rocky backdrop; varied headland and cove profile. |
| G29 | `images (18).jpeg` | Socotra Highlands / Coast (inferred) | Sparse sculptural succulent on rocky slope above sea; retain approved species and treat plant silhouette as inspiration only. |
| G30 | `images (19).jpeg` | Hamersley Gorges / arid wadi (visual analogue) | Pale exposed rock ledges and narrow clear pool corridor; stepped shelves and dry terrain above, use assigned biome palette. |
| G31 | `michail_vorobyev_paseo_baobabs-1.webp` | Menabe Baobab Plains | Tall baobabs with clear silhouettes, uneven avenue-like spacing, dry red sediment and open understory; no mandatory road. |
| G32 | `MADA-Culture riz et mai╠ês. ┬⌐ Cirad, FMonicat.jpg` | Malagasy Highlands | Smooth overlapping green hills and sheltered cultivated valley; contour changes broad and coherent, not noisy. |
| G33 | `Pa-Pong-Pieng-rice-terrace_642_400_tiny.jpg` | Northern Thai Rice Terraces | Broken contour-following fields of variable width, green banks, intervening forest patches and natural slope drainage. |
| G34 | `p0kb93pl.jpg.webp` | Wulingyuan Pillars (inferred) | Narrow spires with fragmented shoulders, deep forested corridors and variable widths; no evenly spaced cylinders. |
| G35 | `Yellowstone.jpg` | Rocky Mountain Lakes | Conifer-lined mountain basin, exposed ridges, irregular shore, partially submerged deadwood and low foreground vegetation. |
| G36 | `shutterstock_1845713863_Lan_Ha_Bay_Vietnam.webp` | Ha Long Bay | Clusters of rounded green limestone islands with exposed pale faces, interconnected channels and small isolated outliers. |
| G37 | `image.jpg` | Mù Cang Chải Terraces (inferred) | Strongly curved continuous contour steps around steep convex/concave hills, varying tread widths, sharp green bunds. |
| G38 | `images (1).jpeg` | Ha Long Bay / Phang Nga Bay (inferred) | Rounded island groups, narrow turquoise passages, irregular shorelines and vegetation concentrated above exposed rock. |

**The reference images are NOT supplied to the implementation agent (owner decision, revision 3).** The written requirements in the R and G tables, A7 and A7.1 are the complete reference; do not search for, request or block on the image files. Where the acceptance procedure says to compare against a reference, compare against these written requirements. Keep the Minecraft set separate. For any biome without a direct geographic reference, use its existing Part B description and clearly identified analogues; do not invent photographic coverage. For ambiguous images assess visible geometry only. Do not infer exact elevation, material composition, plant species or numerical proportions from a single photograph.

### Reference-driven acceptance procedure

For each biome select its G references (where applicable) and relevant R references before tuning. Record a short morphology checklist: silhouette, spatial arrangement, rock structure, water relationship, vegetation distribution, and near-ground detail. Capture a comparable oblique overview, ground-level view, and diagnostic cross-section on each of at least three fixed seeds; include seed, coordinates, view direction, render distance, generation revision and settings. Compare unshaded renders first, at a scale where the characteristic formation is visible. An isolated showcase screenshot cannot pass an entire biome: sample at least three distinct internal subregions including ordinary terrain, not only landmarks. When photographic perspective differs, assess geometry and spatial relationships rather than pixel matching. List each written requirement alongside the generated view and explicitly mark matched, partial, missing or not applicable for each observable requirement. Failed morphology requires revisiting geometry before increasing decoration density. Keep owner visual approval pending; do not claim a match based solely on automatic scores.

## A2. Existing implementation: verified starting points

Repository https://github.com/LeBrutus/eremu, default branch `claude/trusting-rubin-5gmilv` at inspection. README states height -512..1024, sea level 63, cloud height 300, generated resources via tools/gen_assets.py and tools/gen_worldgen.py, existing headless selftest and benchmark. The following are observations from selected Java files, not a completed repository audit:

| Existing component | Observed behavior | Required change |
|---|---|---|
| TerrainHeight.java | Continentalness, erosion noise, ridge and spur lines combine into base height; slope from base height | Preserve scalable base but compute final terrain derivatives after landform and erosion operations |
| Shapes.java | Plateau canyon cut from warped noise; fixed floor channel; uniform terrace step; dune phase profiles; U-valley mask | Replace isolated canyon channel with connected drainage; drive ledges from geological contacts; regional direction fields |
| StrataRule.java | Repeating band table using Y + noise + planar tilt | Shared geological coordinate and hardness for geometry and materials; nonuniform formation sequence |
| PaletteRule.java | Vertically stretched noise intentionally creates vertical weathering streaks | Use formation-local anisotropy, curved layer-following patches, aspect/runoff masks; reserve streaks for appropriate lithology |
| CellLayout.java | Random weighted cell selection from terrain classes; per-seed caches and global last fallback | Climate-constrained selection and shared deterministic world context; remove unsafe cross-world fallback from generation paths |
| SlabSmoothingFeature.java | Late pass places slab on air above lower column when neighbor one block higher; skips occupied plants | Use final exposed ground surface before vegetation; validate half-block support, waterlogging and chunk order |
| Existing tree and rock features | GeneratedTreeFeature, TreeBuilder, TemplateTreeFeature, BoulderFeature exist | Audit callers, replace runtime procedural discrete assets with approved NBT templates |

Do not hand-edit generated JSON as the only fix: update source tables and regenerate. Audit `Landform`, `ClimateMask`, `CellMask`, `SurfaceBiomeSourceMixin`, `SurfaceContextHolder`, `StructureGuard`, debug tools and all placement entry points before implementation. Existing source file names are not a mandate to retain broken abstractions.

## A3. Deterministic multiscale terrain architecture

### A3.1 Shared terrain query contract

All density, biome, surface, water and feature stages must agree on immutable world-seed/config-version keyed inputs. Expose a query object or equivalent with continent ID, climate band, biome and core distance, province ID, landform ID, base/final ground height, local relief, slope at 1/4/16-block radius, aspect, convexity, curvature, drainage ID, flow accumulation proxy, channel distance, water surface, shore distance, geological coordinate, rock hardness, wear/deposition/soil depth, exposure, vegetation potential and feature exclusion masks. Use true final geometry (including 3D surfaces) for local supports. Do not derive final cliff painting from base-height slope alone. Avoid recursion between biome and terrain: climate/continent and coarse landform selection precede final geometry; final water/biome classifications derive from those planned fields.

### A3.2 Scale hierarchy (initial wavelength bands, blocks)

| Scale | Range | Role |
|---|---:|---|
| Continental | 10,000–25,000 | Landmass and shelf |
| Climate | 8,000–15,000 | Regionally coherent temperature/moisture changes |
| Biome | 2,000–4,000 | Landscape identity |
| Major formation | 200–1,200 | Ridge, massif, escarpment, basin |
| Secondary formation | 30–200 | Spur, tributary, headland, slope break |
| Geological articulation | 5–40 | Ledge, rib, gully, resistant bed |
| Material patches | 2–16 | Weathering, soil pockets, moss |
| Ground detail | 0.5–5 | Slabs, pebbles, plants, small cracks |

Do not apply every frequency at equal amplitude. High frequency relief is subordinate to broad shape and masked by material and exposure. Smooth fields use low high-frequency amplitude; cliffs use directional geometric detail; never apply generic noise indiscriminately to dunes, glaciers and forests alike. A full-size biome needs multiple distinct subregions, not enlarged repetitions of a small scene.

### A3.3 Pipeline order

1. Seeded continental/coastal plan and climate fields; island anchors and compatible biome selection.
2. Regional structural geology: formation orientation, rock units, resistance, tectonic/volcanic/glacial form.
3. Coarse landform and basin/ridge skeleton; planned drainage graph and outlets.
4. Carve valleys and channels, apply localized erosion and deposit fans, construct coastal profiles.
5. Terrain-scale 3D volumes for cliffs, arches, pillar clusters, notches and controlled caves. Keep a protected surface envelope against noise caves.
6. Classify exposed rock, soil thickness, sediment and shoreline; assign material using shared geology and directional masks.
7. Place water with explicit connectivity and rim validation; generate safe half-block contour smoothing and snow; integrate structure reservations.
8. Place large vegetation and discrete assets using deterministic anchors; then litter and ground vegetation with compatible supports. Preserve exclusions during every step. Structure reservation must exist before any potentially conflicting decoration, regardless of engine stage.
9. Validate final blocks, water, connectivity, structures and generation order. Export debug masks and render evidence.

### A3.4 Infinite-world streaming

Use deterministic macrotiles (suggested 1024–2048 blocks wide, coarse samples every 8–32 blocks) with canonical edge ports for drainage, sufficient halo for local operators and world-coordinate anchored geology/noise. A halo alone does not guarantee identical iterative erosion at a shared boundary: define canonical ownership and shared boundary conditions, or use analytic local functions with bounded support. Neighboring tiles agree exactly on edge height, channels, water and formation fields. Cache immutable computed tiles with bounded memory per world/config/dimension; no global mutable last-world state. Use fixed seeds salted by stage and anchor coordinate, floorDiv for negatives, stable sorting for conflicts. No cross-chunk recursive generation or chunk load on sampling. A feature spanning chunks is planned globally, rasterized only in owned chunk or API-guaranteed writable region; never truncate a tree at chunk boundaries. Test random, reversed and parallel generation order. Use chunk-local arrays for expensive derivatives and sparse 3D density only near known features. Do not simulate millions of particles per chunk. Benchmark any erosion algorithm against the baseline. Prefer coarse drainage plus analytic incision and sediment kernels where iterative erosion exceeds budget.

## A4. Geological cliff construction — highest visual priority

### A4.1 Geometry first

A cliff must have a rim, a face and a foot. Build a curved horizontal rim spline or ridge boundary with alternating promontories and recesses at 20–100-block spacing, subsidiary ribs at 5–25 blocks and roughness of 0.5–3 blocks. Vary local wall angle, bench width and height; avoid repeated identical staircases, straight planar panels, vertical combs, and full-height parallel grooves. For large faces use overlapping structural lobes, not repeated spheres or constant extruded polygons. Cliffs should emerge from a shoulder, flatten briefly on resistant beds, then become talus at the base. Large scale profile remains readable after detail. Where actual overhangs are needed use a localized signed density field; a heightmap cannot represent them. Arches must have thick supported legs and clear opening; use a constrained volume subtraction, not arbitrary holes. Avoid broad shelves repeated at every Y level.

### A4.2 Shared geological coordinate

For each coherent province or formation define q(x,y,z) = y - datum(x,z) - dipX*(x-x0) - dipZ*(z-z0) - gentleFold(x,z). Sedimentary provinces default near-horizontal; alpine tilted beds use one orientation per range; folds vary at regional scale. Map q to nonuniform bed thickness and lithology with hardness, fracture tendency, dominant/accent palette and soil production. Make resistant beds project outward 1–5 blocks, softer units retreat 1–6, with bounded adjustments and rounded contacts. A bed follows the same q along adjacent faces, across chunks and around detached formations. Use the same q for exposed strata, templates where appropriate and cliff geometry, not independent band tables. For horizontal banded rock markers retain world-Y alignment unless the biome explicitly requires tilt. Material changes should reinforce the geometry, not replace it. Fluvial cuts, fractures and weathering may interrupt but not reset beds. Do not impose sedimentary stripes on granite or massive basalt.

### A4.3 Cliff-to-ground transition

At each cliff foot derive a sediment fan from rockfall source height, steepness, concavity and downhill direction. Suggested fan length 8–40 blocks, up to 60–100 for tall major walls; talus slope near the angle of repose (start 32–36 degrees, i.e. roughly 2 blocks rise per 3 run in the straight upper segment) with a concave profile that flattens toward the toe (lower third 15–25 degrees), taper into ordinary terrain at both edges. Size sorting is the opposite of a naive gradient: in real scree the largest fragments roll furthest and collect at the toe, finer debris stays near the apex. So: fine gravel/tuff near the apex under the face, cobble/andesite-sized blocks mid-fan, boulder templates and mossy cobble at the toe and spilling 2–8 blocks past it; finer soil only where vegetation has stabilised the fan; allow exposed rock tongues and gaps. No circular uniform skirt around a mountain. For discrete NBT rocks add small irregular sediment skirts only where appropriate (no dirt floating on a sea stack); embed the rock 1–3 layers per template and verify support. Adjacent outcrops share substrate and deposition. Grass must not terminate in a perfectly horizontal green line; soil thins into rocky patches and ledges along the slope and erosion contours. On cliffs with soil-bearing caps, expose coherent grass/topsoil, dirt/coarse dirt, weathered stone and bedrock sequence. Starting soil depth: 1–4 blocks on gentle ground, 0–2 on steep slopes, 2–6 in sheltered deposition zones; adjust by biome, not uniformly worldwide.

### A4.4 Material selection

Use a formation palette with dominant material ~55–80%, secondary ~15–35%, accent ~3–12% on exposed rock as starting values (normalize; striped beds and specific mineral features override). Use low-frequency patch noise, anisotropy along bed strike, local fractures, weathering and exposure. Reserve fine random flecks for a small fraction; no independent weighted roll per voxel. Wet dark streaks follow downslope flow and concave channels, not a global vertically stretched noise. Moss favors moisture, sheltered/aspect conditions and pockets; roots/vines originate at supported vegetation or wet cracks. Rock faces retain coherent exposed sections, not a green checkerboard. Limestone: pale mass, localized gray runnels, rounded solution ribs. Granite: broad fractured surfaces, tonal clusters, angular scree. Basalt: jointed dark columns, differential heights, broken ends and toe rubble. Sandstone: coherent colour bands and differentially eroded ledges. Chalk: pale masses, thin dark flint bands and wave-cut platform. Volcanic tuff: irregular ash strata and gullied flanks. Ice: compressed horizontal blue bands, fracture lines and snow accumulation rather than stone palette logic.

### A4.5 Ledge ecology and slabs

Identify actual horizontal/near-horizontal exposed ledge surfaces including lower ledges under overhangs, not just world top height. Eligible ledges >1 block wide receive biome-appropriate soil/moss/snow wherever substrate, exposure and climate allow; barren arid or polar ledges use their own material. Vegetation clusters at sheltered inner edge, not evenly across outer lip. Small plants need support; trees need stable root footprint and canopy clearance. Use bottom slabs to represent continuous half-height surfaces only when intermediate elevation improves slope contour, not as a blanket cover over cliffs. A slab smoothing pass must preserve ledges, hard breaks, mineral bands, drainage and paths. No floating slabs or unsupported powder. Test player and mob collisions, placement, snow/melt, plant survival, waterlogging, persistence across reloads. Full-block support semantics may require block-specific implementation; do not claim universal support without tests.

### A4.6 How professional terrain artists build it, translated to a live generator

This section turns studio and Minecraft-terraformer practice into rules the generator must follow. It does not replace A4.1–A4.5; it says how to make them look right.

**The order every professional tool shares.** World Machine, Gaea and the best Minecraft terraform teams all work in the same order: base form → erosion early → rock structure on top of erosion → data maps → materials → vegetation → review at the distance the player sees it. Gaea explicitly adds erosion early, then rock structure (strata, outcrops, stones) on top, then rebalances masks. MCME builds ranges higher than final with ball brushes and then melts them down, so peaks come from removal, not addition. RealTerra pipeline consequence: the ridge/valley skeleton must be built first and then *lowered* by drainage and erosion, never "flat terrain plus bumps".

**Base form noise rules.**
- Mountains must rise out of plains with different roughness: use a hybrid-multifractal style cascade (octave weight multiplied by the previous octave's value) or equivalent, so lowlands stay smooth and only high ground gets rough. Plain fbm everywhere is rejected (it is homogeneous and isotropic, the "noise blanket" look).
- Damp high octaves by accumulated slope (derivative-fbm, Quilez): `amp_i /= (1 + k·|∇h_accum|²)`. Steep ground keeps broad shape, flats get gentle detail. This alone removes most "lumpy hill" artefacts.
- Ridged noise only for ridge crests inside mountain provinces, masked by the province; never global.
- Soil-covered hillsides keep a nearly constant slope across a hillside, and neighbouring hillsides in a region share similar slopes; irregularity belongs to exposed rock only. QA: inside a soil-covered patch the slope standard deviation over a 16-block window must stay low (calibrate per biome).

**Analytic erosion (primary method).** Use an analytic slope-aligned gully filter evaluated per column, in the style of runevision's erosion filter (Phacelle noise). Inputs: base height and its gradient, plus a fade target from altitude (−1 valley … +1 peak). Per octave it lays stripes along the downhill direction using a jittered cell grid with per-cell pivots blended across neighbours, adds the gully's own gradient to the running slope, and halves the scale so smaller gullies branch off at angles. It needs only neighbouring cells, so it is deterministic and chunk-safe with no halo simulation, which satisfies A3.4. Required parameters exposed in config per province: strength, gully weight, octaves (3–5), lacunarity (~0.5), detail (restricts fine gullies to steeper slopes), ridge rounding, crease rounding, and peak/valley fade. Required extra outputs, stored in the terrain query (A3.1):
- `ridgeMask` (+1 ridge, −1 crease, 0 neutral) from the clean, un-weighted fade target;
- `erosionDerivative` (the gully gradient), used for drip streaks and vegetation density.
Iterative droplet erosion is allowed only as an offline experiment, not in the shipped generator.

**Layer the erosion, as studios do.** Gaea recommends stacking several erosion passes rather than one: an altitude-restricted pass for grooves, a strong downcutting pass for main flow structure, then a gentle pass that softens texture while keeping big features. RealTerra equivalent per province: (1) drainage incision from the A5 graph (large valleys), (2) analytic gully filter restricted by altitude and slope (hillside gullies), (3) thermal relaxation: clamp any soil-covered slope above the material's repose angle down to it and move the removed height into the foot fan (A4.3). Thermal goes after hydraulic, as both World Machine and Gaea advise, because that is what creates talus at cliff bases.

**Valley form (MCME rules, adopted).** Glaciated provinces (Norway, Fiordland, Patagonia, Southern Alps, Antarctic Peninsula) carve U-shaped valleys first and then a narrower V-shaped stream cut into the U floor. Valleys never run uphill and never dead-end; a dry valley ends in rubble or a cirque, not a wall. Cirques sit at valley heads. Hanging valleys join a main trough with a step and a waterfall that has real upstream water.

### A4.7 Data maps — the masks that drive every material decision

Professional texturing never uses height + slope + Perlin noise alone; it uses erosion data maps. World Machine names the four that matter: flow (where water went), wear (where material was removed, which is where rock is exposed), deposition (where sediment settled) and soil (soil-mantled vs bare rock). Gaea adds a warning that is a hard rule here: flow must never be the primary texture driver, because clean flow lines look fake; use it faintly.

Every surface column gets these values in the terrain query (computed analytically, not by simulation):

| Map | How to compute | Drives |
|---|---|---|
| slope (1/4/16 radius) | final-geometry finite differences | rock vs soil, talus |
| curvature (profile + plan) | Laplacian of height at 4-block radius | convex: thin soil, wind-scour, lighter rock; concave: soil, moss, dark wet blocks |
| ridgeMask / crease | from erosion filter | crest lightening, crease darkening, snow in creases |
| wear | positive incision amount from A5 + filter | exposed rock, no soil |
| deposition | fan and floodplain kernels (A4.3, A5) | gravel, coarse dirt, sand, mud |
| soilDepth | f(slope, curvature, deposition, wear, biome) | grass/dirt thickness, tree eligibility |
| flow | drainage accumulation, *faint* | wet streaks, moss, river bed only |
| aspect | gradient direction vs a world "sun" (south) and prevailing wind | snow, moss, dryness |
| occlusion | height above 8-direction 16-block horizon | moss, dark rock, ferns |
| altitude band | y relative to biome snow/tree line, warped ±10 | snow, tree line, alpine plants |

**Soil depth formula (starting point).** `soilDepth = clamp(base_biome × (1 − smoothstep(slope_lo, slope_hi, slope)) + 3·deposition − 4·wear + 1.5·concavity − 1·convexity, 0, 6)` with slope_lo/slope_hi per biome (start 30°/45°). Where soilDepth < 1 and slope is above the repose angle → exposed rock. Where 0 < soilDepth < 1 on gentle ground → patchy rock outcrops (coarse dirt, gravel, rooted dirt, stone).

**The grass lip.** Where a soil-capped surface meets a cliff, the top of the face shows a 1–3 block sequence: grass/podzol → dirt/coarse dirt (and rooted dirt in forests) → weathered rock → bedrock palette. The lip line follows the rim spline and is broken by 2–6-block rock tongues; never a straight horizontal green edge.

**Snow by aspect and passes.** Snow line per biome, then lower it 10–15 blocks on shaded (north-facing) slopes and in concave creases, and raise it on sun-facing convex ridges (MCME practice). Across the transition band coverage builds in three steps (about a third of eligible columns → two thirds → full) driven by a smooth noise, not dither. Snow never sits on faces steeper than ~50°; powder snow only on flat ground in deep accumulation zones.

**Tree line.** Same warp as the snow line but 20–60 blocks lower; the last 15–30 blocks above the tree line hold only stunted/small templates on sheltered, concave, soil-bearing columns.

### A4.8 Block gradient rules (from Minecraft texture artists)

1. Every rock palette is an ordered list from lightest to darkest. Order by shade first, colour undertone second, texture last. Store the order in `realterra_rock_types.json` (field `gradient`, 4–10 blocks); the generator picks an *index* into it, not a block.
2. The index is a smooth field: `idx = base(lithology, q) + a·ridgeMask − b·creaseWetness + c·patchNoise(8–32 blocks, anisotropic along strike) + small dither(≤ ±0.5 step)`. Neighbouring blocks may differ by at most one step except at deliberate bed contacts and fractures (no "splattering", i.e. skipping steps).
3. No "smallpox": a palette needs at least 4 steps on any face larger than 16×16 blocks, and isolated single-block accents must be under 3% of the face.
4. No "sandwiching": do not stack palette steps as horizontal bands by world Y on non-sedimentary rock. Bands exist only where q defines a bed (A4.2).
5. Patterns, from the reference artists: *drip* (dark steps run downward below ledges, overhangs and creases, length 3–12 blocks, following `erosionDerivative`, not a global vertical noise); *radiating cluster* (light steps on convex prominences, darker outward); *multiple clusters* (weathering collects on ledges and lips on large faces).
6. Use subtle gradients on tall faces to make them look taller (Consue/Minecraft terraforming article): lighter toward the top of a face, darker toward the foot and in shade.
7. High contrast only where the eye should go (landmark faces, key strata); calm surfaces use a 2–3 step slice of the palette.

Example gradients (starting point; fill the rest in the rock JSON):
- Granite/alpine: calcite → diorite → andesite → stone → tuff → cobblestone → deepslate.
- Limestone/karst: calcite → smooth_stone-like pale stone → diorite → andesite → mossy_cobblestone (creases only).
- Red sandstone: smooth_red_sandstone → red_sandstone → orange_terracotta → terracotta → red_terracotta → brown_terracotta.
- Basalt coast: smooth_basalt → tuff → basalt → blackstone → deepslate.
- Chalk: white_concrete → calcite → white_terracotta → diorite, with a blackstone/deepslate flint band.

### A4.9 Contour smoothness for voxels (slab pass and terrain)

Voxel terrain looks artificial mainly through contour artefacts. Rules from Minecraft smoothing practice:
- Each 1-block contour line should bend smoothly; avoid long diagonal staircase lines (1-step zig-zags over more than 6 blocks).
- Adjacent contour levels should have very similar shapes and similar spacing. QA metric: for each chunk, the ratio of terrace widths between consecutive levels on soil-covered ground stays within 0.5–2.0 except at mapped slope breaks.
- No isolated single-block bumps or pits on soil surfaces (remove after final geometry, before surfacing).
- The slab pass (A4.5) places slabs only on these smoothed contours, never where the contour marks a deliberate ledge, bed contact or bank.

## A5. Erosion, drainage and surface hydrology

Build a canonical directed drainage graph with downhill outlets across tiles and biome borders. Use coarse elevation, basin filling/explicit endorheic classification, flow accumulation and channel hierarchy. A river is not a noise contour. Incision uses a centerline and variable cross-section, with widening downstream, bends constrained by valley slope, confluences that point downstream, and floodplain terraces. Use drainage area A and slope S to approximate incision proportional to K*A^m*S^n; K depends on substrate and rainfall. Calibrate powers and coefficients; do not assert physical units. Local gully fields follow downhill vectors, branch uphill, widen toward outlets, and produce deposition fans. Avoid independent ravines on ordinary hills. Keep river plan continuous when special canyon shape ends; fade canyon walls but retain ordinary downstream/upstream channel. Rivers on stepped Minecraft water surfaces consist of flat reaches separated by controlled rapids or waterfalls. No uphill links or leaking suspended source blocks. Distinguish persistent river, seasonal creek, dry wadi, glacial braid, tidal inlet and closed lake. For lakes derive an actual basin and spill saddle; inland specialty pools use isolated closed rims and 32-block ocean separation; rivers and river-fed lakes may connect to ocean via planned drainage. Sea connected water is exactly Y63, excluding inland upstream reaches and intentional waterfalls into sea. Validate after discretization and slab placement. Avoid ocean filling caves unintentionally.

Water edge profile: wet bed → coarse or fine bank → damp transition vegetation → dry soil. On inside bends form point bars, on outside bends erode bank. Cold alpine rivers use multiple connected shallow gravel channels, tropical slow rivers floodplain meanders, tundra oxbows and low banks. Natural waterfalls originate in real upstream water; protect plunge basin, use splash-zone moss and erosion, no ambient particles. Coast: compute signed distance to final shoreline, classify cliff/headland/cove/low coast, shape shore profile before surfacing. Beaches are 4–12 blocks where ordinary coast allows; cliff sections may have none except pocket beaches. Rock platforms at wave line, undercut localized notches, cliff collapse debris at toe. Atolls need reef ring, passes, lagoon, sandy cays and outer submarine slope; not circular identical donuts.

Streams Reflowing integration: verify installed version and actual inputs, test same pack on vanilla and RealTerra with/without C2ME, identify duplicate channel ownership. RealTerra owns primary drainage and standing water; Streams may add compatible secondary streams only if validated. If incompatible, isolate this blocker, preserve evidence and do not claim solved. See Part B for required reports.

## A6. Ecology and ground composition

Use ecological suitability = climate × moisture × substrate × slope × elevation × shelter, modulated by regional patch fields. Generate a mosaic of dense stands, soft ragged edges, regrowth, isolated trees, meadows, rocky openings and wet corridors; not homogeneous Poisson scatter nor independent per-block noise. Nested masks: regional stands 80–350 blocks; groves/clearings 15–100; understory patches 3–20. Variable spacing within suitable patches; tree centers deterministic and trunk collisions prohibited. Leave genuine open terrain (snow, sand, exposed rock, meadow) where appropriate. Species mixtures and height distribution tied to environment and disturbance, not just random weights. Leaf colour per tree follows the species main + optional single accent rule (A8); autumn forests blend tree-level colour cohorts, never unrelated multicolour crowns. Deadwood spawns as an independent worldgen asset, not as a consequence of breaking a tree. Windthrow patches have storm-direction bias with scatter, uproot/stump associations where supplied templates allow, clearings with young trees, moss only in appropriate moisture. Large trees require support across buttresses; no suspended root systems. Fallen logs: align length to suitable gentle terrain, bury per origin, reject bridging unsupported gaps unless deliberately designed and supported at ends; moss/mushroom markers filtered in dry/cold climates if biome forbids them. Use natural litter before plants and avoid replacing living plants. Ground should tell the same story as canopy: podzol and litter in forest core, ferns in moist gaps, flowers in light, bare worn soil in dry areas, moss near streams. All density targets calibrated from reference screenshots and measured cover rather than maximizing feature counts.

## A7. Biome-specific terrain art refinements

These augment every entry in Part B; retain its full palette, plant list, water colours and landmarks. Dimensions are provisional local ranges, subject to existing overall relief and biome bounds.

| Biome | Geometry, texture and composition refinement | Reference |
|---|---|---|
| Antarctic Ice Sheet | broad smooth domes, aligned asymmetric snow ridges, coherent fracture fields, dark nunatak with snow-buried toe; no generic rocky noise | R09 (snow contrast) |
| Antarctic Ice Shelf | tabular mass with irregular calving front, horizontal blue compression beds, short waterline undercuts and detached floes | R02 profile |
| Antarctic Peninsula | connected glacial trough, stepped ice tongue and rock buttresses, moraine bands, sheltered gravel coves | R09 |
| Chukotka Tundra | low polygonal ground, irregular pond clusters, pingo rises above wet plain, shrubs favor dry polygon centers | R05; G02 |
| Siberian Tundra | broad floodplain, cutoff oxbows, lateral river terraces and gravel bars, subtle relief | R05; G07/G16 |
| South Iceland Coast | staggered column bundles along headlands, black beach cove and wave-cut platform; basalt columns not uniformly tall | R02; G23/G25 |
| Icelandic Highlands | lava lobes and fissures, branching braided channels in gravel outwash, moss concentrated in stabilized patches | R03; G27 |
| Norwegian Fjords | asymmetric range-scale tilted strata and shelves, massive U-shaped sea trough, hanging valleys and foot fans | R02/R03/R09; G03 analogue |
| Patagonian Andes | sharp granitic horns with contrasting darker caps, cirques and moraines, sparse vegetation below persistent snow | R09 |
| Patagonian Steppe | broad low convex plains, eroded mesa margins, pale salt shore and wind-oriented scrub | R04 |
| Fiordland | rounded glacial shoulders over near-vertical wet walls, many connected falls, mossy ledges and dark valley forest | R02/R06 |
| Southern Alps | branching jagged divides, broad braided gravel valley, slope-controlled scree and snow pockets | R09 |
| Hokkaido Volcanic Plain | dominant cone with curved flanks, irregular crater and radial channels, lava tongues and meadow foreground | R03/R07; G09/G15 |
| Black Forest | closed conifer stands and scalloped meadow clearings, occasional tors embedded in slopes, coherent windthrow patches | R01/R07 |
| Karelian Birch Forest | low glacially rounded granite, irregular lake shore, islands and coherent colour cohorts | R05/R07 |
| Aso Grasslands | long smooth convex crests and concave basins, extensive grass clumps, rocky ridge interruptions | R04; G06 |
| Takachiho Gorge | curving narrow river corridor, stepped column bundles, green rim and wet ledges; no giant generic canyon | R02/R03; G08 analogue/G12 |
| Japanese Ginkgo Forest | soft rolling terrain, gold litter under single-colour trees, irregular light gaps and mossed stones | R07; G13 |
| Japanese Lily Fields | broad contour-following flower patches alternating grass, terraces and rocky edges | R01; G14 artistic colour analogue |
| Alabaster Coast | rounded chalk ribs, continuous thin flint bands, topsoil lip, large connected arch geometry and shingle pocket coves | R02 |
| Azores Volcanic Islands | asymmetric eroded cones, crater basin with spill logic, lush radial gullies, basalt cliffs | R02/R04 |
| Aeolian Volcanic Islands | steep asymmetrical cone, connected lava channels, ash fans, sparse lower-slope vegetation | R03 |
| Rocky Mountain Geyser Basin | pool-centric irregular mineral distance bands, runoff staining, sinter apron blending into meadow/forest | R08; G17 |
| Rocky Mountain Lakes | basin enclosed by contrasting granitic walls, toe scree, gravel shore, layered meadow/forest | R09/R07; G35 |
| Northern California Redwoods | deep ravines with humid understory, cathedral groves amid gaps, logs matching available sizes, no uniform plantation | R01/R07; G22 |
| Wulingyuan Pillars | grouped columns emerging from shared eroded massif, varying necks and bed-controlled ledges, forested valley | R06; G01/G11/G34 |
| Sichuan Travertine Lakes | organic contour rims, hydraulically connected tier pools with leak-proof spillways, calcite apron | R05/R08; G26 |
| Guilin Karst | broad domes and slender towers mixed, solution channels, connected valley river, grass/forest sheltered pockets | R06/R05; G08 analogue/G36 analogue |
| Sagano Bamboo Grove | uneven dense canopy stands, curving contour corridors and stream fords, understory gaps | R01/R07 |
| Saharan Erg | regional wind orientation, asymmetric crescent/star ridges, broad interdune pans, sheltered oasis | R10 (sediment contrast) |
| Namib Coast | red dune ridges taper before final shore, gravel plains and coastal fog colour, dry pans | R10; G24 |
| Maranhão Dunes | interconnected-looking but individually enclosed hollows, white dune shoulders, clean lagoon margins above sea | R05; G20/G21 |
| Tuwaiq Escarpment | continuous resistant cap, reentrant gullies, branching dry wadis and broad talus apron | R10/R06; G19 |
| Najd Rocky Desert | varied rocky pediments, rock fields tied to outcrop sources, low relief and sparse scrub | R04/R10 |
| Hejaz Wadis | elongated rock fins linked to regional joint strike, broad sandy wadi with rock ramps | R10; G18/G30 analogue |
| Colorado Plateau | dendritic side canyons, alternating resistant ledges and soft slopes, continuous beds through buttes, river floor | R10/R06; G10 |
| Moab Red Rock Country | aligned fins with pinched openings, arch forms with thick feet and erosion aprons, seasonal creek | R10 |
| Bungle Bungle Range | variable clustered beehives with wrapping beds and winding slots, common underlying massif | R10 |
| Hamersley Gorges | narrow incision through coherent layered plateau, stepped ledges and plunge pools at junctions | R06/R10; G30 analogue |
| Exmouth Peninsula | pale limestone ravines grade into white beach and reef shelf, arid scrub on stable tops | R02/R10 |
| Socotra Highlands | rocky escarpment on island, uneven limestone pavements and dragon-tree groves on sheltered benches | R04; G04/G29 |
| Socotra Coast | patchwork rocky headlands, white coves and irregular shallow lagoons; never all sand | R02/R05; G28/G29 |
| Great Rift Valley Savanna | broad open plains, coherent escarpment, isolated kopje clusters and sparse grove pattern | R04 |
| Menabe Baobab Plains | open red earth and wetland pockets, localized baobab groups and irregular low bank tracks | R05; G31 |
| Malagasy Highlands | smooth hills contrasted with sharply incised red lavaka and sediment fans, valley wet terraces | R04/R10; G32 |
| Northern Thai Rice Terraces | contour-following variable terrace widths and closed paddy rims, forested upper slopes | R05; G33 |
| Mù Cang Chải Terraces | steeper concave bowls, curved terrace geometry, continuous bunds and controlled spillways | R05; G37 |
| Ha Long Bay | asymmetrical clustered karst islands with shared geological direction, green tops, undercut bases and coves | R02/R06; G05/G36/G38 |
| Phang Nga Bay | narrower towers mixed with low mangrove margins, mudflat gradients and coastal channels | R02/R05; G05/G38 analogues |
| Sahel Scrub | climate transition expressed as decreasing grass cover and increasing dry substrate, not alien patchwork | R04 |
| Scandinavian Taiga | coherent spruce groves, low wet hollows and exposed glacial bedrock, tundra edge | R01/R07 |
| Patagonian Forest | sheltered beech slopes and openings toward steppe, moss and local scree | R07/R09 |
| Kimberley Scrubland | red rock exposures soften to sparse scrub and gravel, transitional gullies | R04/R10 |
| Coral Triangle Shallows | patch reefs, shallow sand channels, reef ridges and variable coral cover | R05 analogue |
| Maldivian Atolls | irregular reef rings with passes, cays on crests, graded lagoon depths, steep exterior slope | R05 analogue |
| Great Barrier Reef | broad reef terraces, winding channels and sand pockets, coral by depth/light | R05 analogue |
| Monterey Kelp Forest | irregular rocky shelves, sand channels and tall kelp stands anchored to bed | R07 analogue |
| Sargasso Sea | shallow seabed relief and surface mats along coherent drift field, open water gaps | R05 analogue |
| Emperor Seamounts | asymmetric volcanic chain with summit benches and deep foot aprons | R03 analogue |
| Great Blue Hole | isolated shaft with irregular rim and depth-controlled stalactites; no arbitrary adjacent holes | bespoke section |
| Mid-Atlantic Ridge | long linked rift and segmented ridges, vent fields clustered on bedrock | R03 analogue |
| Gulf of Mexico Brine Pools | seabed depressions, contoured rims and surrounding mussel communities | R08 analogue |
| Abyssal Plain | broad quiet floor, subtle sediment dunes and sparse crag patches | R10 analogue |
| Mariana Trench | elongated asymmetric trough, stepped fault walls and sediment floor; not isolated pits | R06 analogue |
| Polar Ocean | shallow gravel shelf to deep ocean, ice cover gradients and sparse kelp at suitable margins | bespoke section |

### A7.1 Reference-specific construction requirements

The following are implementation refinements derived from the visual observations in A1.1, not measured geographic facts. Numeric ranges are provisional tuning targets in blocks, subordinate to the original biome dimensions.

| Terrain family / references | Construction and placement rules | Reject if |
|---|---|---|
| Wulingyuan G01/G11/G34 | Start with one connected massif field; incise joint-aligned slots with branching ends; leave some bridges and common shoulders. Vary pillar width, spacing and elevation together by local geology. Add horizontal bed-controlled shelves and small vegetated summit patches, continuous forest below. | Identical detached cylinders, grid spacing, or vegetation painted across vertical faces. |
| Marine karst G05/G36/G38 | Use asymmetric dome and tower massifs with clustered island groups, irregular necks and broad intervening sea channels. Apply dissolution ribs and localized waterline undercuts only where rock reaches sea. Ha Long emphasizes broad massifs; Phang Nga emphasizes narrow towers and mangrove margins. | Same shape family as Wulingyuan, regular island spacing, circular grass caps or uniform beach rings. |
| Colorado/Tuwaiq G10/G19 | Build plateau first; carve connected channels and scalloped escarpment margins. Use one regional bed coordinate for both resistant ledges and palette; vary ledge thickness, projection and talus width. Tuwaiq retains open desert foreground and caprock edge; Colorado retains river-connected canyon interiors. | Alternating colours on an otherwise flat wall, equal-height terraces, detached canyon pools. |
| Iceland G23/G25/G27 | Separate columnar joint bundles at coast from open mossy lava plateau and inland river incision. Column groups change height in staggered broken steps; leave coherent lava flow contacts and occasional scree patches. | Repeating identical hex-like columns everywhere, cliffs with no rockfall transition or black beaches interrupted by unrelated palette. |
| Dunes G20/G21/G24 | Use coherent regional wind field with local crest curvature, branching and gaps; distinguish white interdune lagoon network from orange Namib coastal ridges. Preserve closed inland basins, and taper dunes at ocean boundary. | Parallel sinusoidal stripes throughout, circular random ponds, ocean leaks or spits. |
| Volcano G09/G15 | Place one dominant Hokkaido cone as prescribed; shape concave flank profiles, irregular radial gullies, low foothill transitions and broad meadow vistas. Snow follows altitude and exposure. Forest belongs to sheltered belts, not all slopes. | Repeating cones of equal size, perfectly symmetric conical pyramid, feature crowding that obscures the main silhouette. |
| Tundra G02/G07/G16 | Keep relief subdued; orient riverbank snow and gravel along channels, vary wetness with drainage and low rises. Create open vegetation communities with irregular broad boundaries. | Alpine relief, deep ravines, uniformly distributed snow/ponds. |
| Socotra and wadis G04/G18/G28/G29/G30 | Use fractured limestone uplands and contrasting pale coastal coves on Socotra; vegetation clusters depend on soil pockets and shelter. In arid wadis emphasize broad dry sediment corridors, rock ramps and rare water where permitted. | All-sand Socotra, trees atop unsupported rocks, uniform greenery across dry terrain, importing pale rock into red assigned palettes. |
| Forest landscapes G13/G22/G26/G35 | Separate canopy, understory and litter masks; maintain open gaps, variable crown sizes and local colour cohorts, one colour family per tree (main + species accent). Lakes show shoreline debris, shallow sediment and submerged detail only where appropriate. Redwoods preserve dominant trunk scale. | Plantations, multicoloured individual crowns, floating logs, shorelines with no transition. |
| Paddy landscapes G32/G33/G37 | Generate terrace contours from slope and valley geometry, not globally quantized height. Maintain closed bunds and local level water; variable widths and irregular field ends. Thai fields are interrupted by forest and streams; Mù Cang Chải has tighter curved bowls. Malagasy valleys retain expansive smooth hills. | Identical concentric rings, water spill, terraces extending across unrelated ridges. |
| Geyser basin G17 | Pool distance fields warped by rim geometry, mineral zones and downhill runoff; pale sinter apron blends into vegetation at edges. | Perfect circles, independent random rings, unsupported water. |
| Grasslands G06/G14 | Large coherent vegetation patches with variable density and irregular boundaries, preserve open sightlines and terrain relief. Treat game colour and composition as art direction only. | Uniform plant coverage, shader-dependent realism or copied scenery. |
| Baobab plains G31 | Keep open dry foreground and distinct silhouettes; localized groups and occasional avenue-like spacing, with wetland details restricted to depressions. | Continuous dense canopy or mechanically spaced avenue everywhere. |

## A8. Asset contract reconciliation and verification

Do not regenerate supplied production templates. The production template ZIP (`realterra_templates_v8.zip`), realterra_tree_species.json, realterra_rock_types.json and realterra_template_quality_check.py are supplied in the same handoff package as this spec. Streams Reflowing is not supplied; skip the Streams test matrix unless a jar is already present in the repo, and mark it UNVERIFIED. Template counts must be computed from the actual manifest and folder table rather than trusting prose totals. The folder table in Part C sums to 363 trees, 22 deadwood and 65 rocks (450 total); verify with a script. One wood family per tree. Leaves: the species' main leaf block plus at most the one accent leaf block defined for that species in Part C and realterra_tree_species.json (owner decision; the template checker expects 15–25% accent on accent species). What is forbidden is unrelated colours on one crown (e.g. red + gold + green on a single autumn tree); forest-level colour variety comes from tree-level cohorts as in A6. Swaps map main→main and accent→accent. Preserve all block-state properties including waterlogged and rotated axis. Marker preview via vanilla /place template is not equivalent to final swapped placement; gallery must use loader. Origin convention: ground_offset is number of buried bottom layers; explicit anchor transform must place local y=ground_offset at intended first exposed block (or explicitly document equivalent convention). Do not apply ground offset twice. Sea stack notch marker height must be measured per template or recorded in metadata and aligned to Y63 independently of seabed depth. If base cannot reach substrate safely, reject or use terrain-scale foundation shape, never leave floating. Slab markers preserve top/bottom type; resolve wet states contextually. Validate leaf distance by BFS through leaves from accepted log-tagged wood; no leaves farther than six. Unknown IDs fail validation; never silently become air. Template selection is immutable, world-seeded, stable across chunk boundaries. Validate complete footprints and rotate all positions and states; don't clip at edges. Large landform geometry (dome, inselberg, massif, iceberg) is not a discrete procedural rock asset and remains allowed by Part B. Distinguish terrain-scale arches from smaller supplied NBT arches. No owner-supplied template changes without approval; quarantine invalid files and report filenames.

## A9. Objective QA and vacation handoff

Use existing `tools/selftest.sh`, `SelfTest`, `WorldMaps`, `IsoRender` and operator commands as starting infrastructure. Extend them rather than substituting idealized preview images for generated chunks. All test evidence references commit SHA, seed, config hash, mod versions, coordinates, camera direction, FOV/render distance, actual generation status and benchmark hardware. Save reproducible commands. Baseline before modifications. For each stage store deterministic maps and fixed camera comparisons, logs and CSV metrics under docs/round2/<batch>. No screenshots invented or claimed in-game if headless renderer only. Headless views label renderer and missing lighting/foliage fidelity. Capture client screenshots if available; otherwise visual approval pending.

### Hard gates

- Build passes; registry IDs, state schema, asset counts, no marker leaks, whitelist, template integrity and structure collision checks pass.
- 3 fixed seeds, 60k x 60k maps, biome coverage, connected component equivalent diameter and transect lengths; report absent biomes and expand survey if needed. Rare biome coverage in a finite random window is not mathematically guaranteed unless explicitly designed; do not claim guaranteed coverage from average probability. Keep Part B's every-biome-per-seed test as a target and report failures. Sample 25k transects at many origins and angles, including ocean and polar; report fraction achieving 3 bands rather than assuming any direction guarantee. Owner's strict requirement remains a gate pending resolution if impossible under climate design.
- Adjacent tile height/water/material field continuity, negative coordinates, multiple worlds with different seeds, same region generated forward/reverse/random/parallel; canonical hash of final natural blocks identical where generation settings match. Check all intended multi-chunk assets complete. No asynchronous unsafe chunk access or global-state contamination.
- Primary rivers have downstream graph paths to legal ocean/lake outlets; no upward water elevations, sources outside banks, leaking isolated pools, ocean above/below intended surface, submerged brine floating, disconnected canyon reach. Report counts and lengths per area and test Streams compatibility matrix.
- Cave surface openings at or below comparable vanilla density outside intentional geology; giant cavern roof protected. Blue Hole and explicitly authored short arches/caves are exceptions, not unrestricted noise holes.
- Every biome core palette pure except approved globally shared resources/structures; only intended border blending. Landform fade can extend inward beyond material blend where needed to prevent enormous sudden height walls; no foreign formations in adjacent cores.
- Test all slab types for correct collision, plant support, snow and persistence; safe gravity blocks; structures accessible; no ambient effects added. Check `/locate biome` wall time and success.

### Visual scoring (proposed rubric, 0–5 per dimension)

Score silhouette, geological coherence, face articulation, slope integration, water realism, ecology, material coherence, scale hierarchy and freedom from repetition. 0 missing/broken, 1 clearly artificial, 2 weak, 3 plausible, 4 near target, 5 comparable to relevant reference. Aim >=4 in each applicable dimension before marking a scene visually ready; machine metrics are proxies not substitutes for human evaluation. Automatic checks: gradient step-skips between neighbours (A4.8), isolated accent fraction, contour terrace-width ratio (A4.9), soil-slope deviation on soil-covered ground (A4.6), snow on faces > 50°, talus size sorting (largest blocks at the toe); exposed face patch sizes; cliff normal distribution and planar-run lengths; bed contact discontinuities; cliff-to-talus adjacency; canopy coverage and clearing sizes; unsupported blocks; shore gradient; repeated feature spacing; height/slope histograms by biome. Use baseline and calibrated ranges rather than false universal thresholds. No cherry-picking: 3 seeds, at least 3 independently selected scenes per biome (core, transition/shore, characteristic landform), wide/mid/ground views, every unique landmark type at least once. Reference comparisons from similar camera scale. Reject obvious flat vertical panels, uniformly spaced vegetation, square rocks, checkerboard palettes, artificial repeated rings, unsupported terrain and chunk seams regardless of numeric score.

### Performance and unattended development

Benchmark same fresh seeds and same chunk count against vanilla and previous RealTerra, with identical Java, heap, machine, mods and settings; include warm-up, median/p95/p99 ms/chunk, throughput, peak heap, cache hit rates and stage timing. Provisional review gate: no >25% p95 regression vs previous RealTerra without documented visual benefit and explicit review; report vanilla multiple, don't promise an unmeasured absolute target. Compare C2ME on/off. Bound caches and demonstrate stable memory after repeated travel. Start with small smoke regions before full maps. Batch sequence: baseline → climate/caves → drainage/coast → islands → slabs/compatibility → templates → shared geology/erosion/detail → biome bands → plants → full regression. Commit each independently verified batch; keep failure evidence and reversible patches; no false pass labels. Maintain PROGRESS.md with DONE/FAILED/BLOCKED/UNVERIFIED status, exact next steps and unresolved design choices. Preserve owner decisions. This specification does not itself run an agent for two weeks; execution must occur in a configured development environment.

## A10. Explicit unresolved or provisional decisions

- Alabaster Coast is explicitly a cliff coast despite omission from the global cliff-coast list; use biome-specific exception. Namib dune ridges approach coast but terminate above sea; no spits. Aeolian lava tongues allowed where not dune spits. Polar icebergs exempt ordinary beach rules.
- Kelp only in cold/temperate waters; Namib cold coastal upwelling is an explicit local temperature exception to broad arid climate, if approved; classify marine climate separately but prevent warm coral in cold water. Do not silently alter owner's fictional climate catalogue (e.g. Maranhão arid placement, Namib cold coast).
- Inland specialty pools 32 blocks from sea; sea-connected lagoons (atoll, Socotra coastal lagoon, tidal rock pools where connected) are marine exceptions at Y63; isolated tide pools obey closed basin logic and may need owner approval if within 32 blocks.
- Landmark density approximately one per million blocks of eligible biome area, not rigid grid or compulsory one per tile. Hokkaido's dominant volcano is unique per suitable biome instance, not repeated every 1,000 blocks.
- Template logs square padded footprints and buried layer convention must be checked against actual manifest. Giant redwood log sizes conflict with generic supplied 4–12 block log range; use existing assets without scaling or flag missing giant deadwood asset. Do not make a procedural replacement.
- World height is preserved from README, verify exact exclusive upper bound in TerrainConstants and dimension JSON. No changes without owner approval.
- Leaf accents: revision 2 banned all accent leaves; revision 3 restores the owner's species accent rule (A8). Confirm with owner after testing.
- All proposed numeric art ranges and QA rubric above require empirical calibration. No world was generated or benchmarked during this specification authoring task. No repo write performed.

## A11. Revision 3 change log

- Added A4.6 (professional order of work, base-form noise rules, analytic slope-aligned erosion filter as the primary erosion method, layered hydraulic→gully→thermal passes, U-then-V valleys).
- Added A4.7 (data maps: slope, curvature, ridge/crease, wear, deposition, soil depth, faint flow, aspect, occlusion, altitude; soil-depth formula; grass lip; snow by aspect in three coverage steps; tree line).
- Added A4.8 (block gradient rules: ordered palettes, index field, no splattering/smallpox/sandwiching, drip and cluster patterns, example gradients).
- Added A4.9 (voxel contour smoothness rules and QA metric).
- Fixed A4.3: talus size sorting was backwards (large blocks belong at the toe); talus angle tied to repose with concave profile.
- Fixed A8/A6/A1.1/A7.1: restored owner rule of main leaf + at most one species accent leaf.
- Added QA checks for the new rules in A9 and research links in A1.

---

# Part B — Owner Round 2 biome and world-system requirements (retained)

# RealTerra: Round 2 Brief

This brief replaces every earlier round-2 message. It covers the world-system fixes, islands, the terrain detail standard, a full description of every biome (existing and new), the new plants, integration of the tree/log/rock template ZIP, and how to work and report.

Read the whole brief before starting. Where it conflicts with the spec file, this brief wins, and the spec file must be updated to match.

---

## 0. Ground rules

### 0.1 References

- Reference images are in `docs/references/terrain/` (and earlier sets in `docs/references/`). Look at all of them before starting.
- Every report puts your screenshot next to the matching reference.
- **Target:** detailed, realistic terrain at an exaggerated scale. Nothing should look procedural, repeated or empty.

### 0.2 Blocks

- **Natural block whitelist applies everywhere** (spec, Surface systems). New blocks only where vanilla has no natural equivalent.
- Concrete and concrete powder stay allowed, following the earlier spec change.

### 0.3 Trees, logs and rocks come from the template ZIP

- The owner supplies all trees, fallen logs, stumps, broken trunks and rocks as `.nbt` templates (`realterra_templates.zip`, 450 files plus `manifest.json`). **Section 6** describes how to integrate them.
- Do **not** write or tune any procedural tree or rock generator.
- Every biome in section 3 refers to trees by species name. Section 6.3 maps each of those names to a template folder, plus a leaf/wood swap where needed.
- Rocks in every biome come from the standard rock system (`realterra_rock_types.json`, section 6.4). Biomes choose rock types, a palette and modifiers. They never define their own rock shapes.

### 0.4 Earlier decisions that still apply

- Mod id stays `realterra`.
- Concrete and concrete powder are allowed in generation. Powder that can touch water is placed as concrete.
- `packed_mud` is allowed (it comes from Streams Reflowing stream banks).
- Vanilla dungeons stay. Their chests and spawners count as structure blocks in the natural-block test.
- Snow on slabs: worldgen uses snow layers for smoothing in snowy areas. At runtime, snow falling on a smoothing slab swaps it for a snow slab, and it goes back to the original slab when it melts.
- Maranhão lagoons are their own feature (local water level in dune hollows, never touching the ocean). Dunes are never lowered below sea level.

### 0.5 No ambient sounds or particles

- Other mods handle sounds and particles. Do not add any.
- Biome fog colour, water colour and water fog colour stay as specced.

### 0.6 Placement style everywhere

- Everything is placed in noise-driven clusters with empty gaps between them: plants, rocks, trees, fallen logs, flowers. Never an even spread.
- Every biome has a clear core using only its own palette. Blending happens only at borders, over 16–32 blocks.

---

## 1. World systems (fix first)

### 1.1 Restore the climate system

Undo the random cell layout.

**Placement**
- Biomes are placed by climate, so neighbours make sense. No fjord next to a desert, no coral under sea ice.
- Climate must still change often enough for variety. A climate band is roughly 2–4 biomes wide, so a full swing between bands happens every 8,000–15,000 blocks.
- Walking 25,000 blocks in any direction crosses at least 3 climate bands.
- **Important:** the previous large-biome version gave 20,000 blocks of desert only. The cause was climate noise stretched far beyond biome size. Biome size and climate-band width must be tuned together, so large biomes never mean one endless band.

**Sizes (measured across)**

| Biome type | Size |
| --- | --- |
| Main land biomes | 2,000–4,000 blocks |
| Rare showcase biomes (Wulingyuan Pillars, Socotra Highlands, Rocky Mountain Geyser Basin, Bungle Bungle Range, Maranhão Dunes, Moab Red Rock Country) | 2,000–4,000 blocks (same size, rarer) |
| Transition biomes | 300–800 blocks |
| Ocean biomes | 2,000–4,000 blocks |
| Continents | 10,000–25,000 blocks |

- Large biomes need internal variety so they don't feel repetitive: sub-variant areas inside each biome (for example oases and rock fields in Saharan Erg, windthrow areas and meadows in Black Forest), altitude zones, and landmarks spread through the biome.

**Neighbours**
- Within a band, similar-climate biomes may neighbour each other.
- Ocean temperature follows the climate of the nearby land:
  - Warm oceans with coral only next to warm land.
  - Cold oceans next to cold land: kelp, gravel, no coral, sea ice at the surface in polar areas.

**Verify**
- Biome maps of a 60,000 × 60,000 area for 3 seeds (low resolution is fine).
- A coverage table per biome. Every biome must appear on every seed.
- Report the measured average size of each biome.

**Climate bands**

| Band | Biomes |
| --- | --- |
| Polar | Antarctic Ice Sheet, Antarctic Ice Shelf, Antarctic Peninsula, Chukotka Tundra, Siberian Tundra |
| Cold temperate | South Iceland Coast, Icelandic Highlands, Norwegian Fjords, Patagonian Andes, Patagonian Steppe, Fiordland, Southern Alps, Hokkaido Volcanic Plain, Black Forest, Karelian Birch Forest |
| Temperate | Aso Grasslands, Takachiho Gorge, Japanese Ginkgo Forest, Japanese Lily Fields, Rocky Mountain Geyser Basin, Rocky Mountain Lakes, Northern California Redwoods, Wulingyuan Pillars, Sichuan Travertine Lakes, Guilin Karst, Sagano Bamboo Grove, Alabaster Coast, Azores Volcanic Islands |
| Arid | Saharan Erg, Namib Coast, Maranhão Dunes, Tuwaiq Escarpment, Najd Rocky Desert, Hejaz Wadis, Colorado Plateau, Moab Red Rock Country, Bungle Bungle Range, Hamersley Gorges, Exmouth Peninsula, Socotra Highlands, Socotra Coast, Aeolian Volcanic Islands |
| Tropical | Great Rift Valley Savanna, Menabe Baobab Plains, Malagasy Highlands, Northern Thai Rice Terraces, Mù Cang Chải Terraces, Ha Long Bay, Phang Nga Bay |
| Transitions | Sahel Scrub (arid ↔ tropical), Scandinavian Taiga (polar ↔ cold temperate), Patagonian Forest (steppe ↔ Andes), Kimberley Scrubland (between the Australian biomes) |

### 1.2 Clear biome definition

- Biomes are currently far too blended: snow, desert sand, terracotta and grass are mixed in patches.
- Each biome's core uses only its own palette.
- Sub-variant patches stay inside the biome's palette. No snow in deserts, no desert sand in forests.
- Landforms (canyon cuts, pillars, dunes, terraces) appear only inside their own biome and fade out before the border. No canyon cuts running across other biomes.

### 1.3 Caves

- Far too many holes and cave entrances at the surface. Noise caves (cheese, spaghetti, noodle) must mostly stay sealed below the surface.
- Natural entrances at about vanilla frequency or less, and preferably in hillsides, not flat ground.
- No caves or 3D-noise holes cutting through mountains, cliffs or pillars.
- Giant caverns stay below Y −150 and never open to the surface.

### 1.4 Rivers and lakes: our mod generates them

Streams Reflowing builds streams and connections **from water bodies the terrain mod places**. We disabled river generation, so it has nothing to work from. Reverse that.

**River network**
- Rivers start in highlands and mountains, flow downhill, merge, and end in the ocean at sea level or in a lake.
- Width grows downstream: 4 blocks near the source, up to 20–40 near the mouth.
- The water surface steps down smoothly and never sits above its banks.

**River shape**
- Meanders, sand and gravel bars on inside bends, gravel beds.
- Gently sloping banks, 2–6 blocks deep.
- Shallow valleys, **never ravines**. Deep channels only in canyon biomes (1.5).

**Banks by biome type**

| Biome type | Banks |
| --- | --- |
| Temperate | Low layered sand banks stepping down into the water with sand slabs, coarse-dirt flecks, seagrass on the bed |
| Cold | Gravel and cobble banks, mossy boulders |
| Arid | Sand and red-sand banks, green strip of riverside vegetation |
| Tropical | Mud banks, reeds (sugar cane), mangrove roots near the coast |

**Lakes**
- In natural basins, valleys and below mountains.
- Flat surface and sloping shores (sand, gravel, mud or reeds by biome).
- Some are fed by and drain into rivers.

**Streams Reflowing**
- Read its documentation and config to find exactly what it uses as input (river biome, water bodies, marked river cells, climate sampler) and provide it.
- Test it in a vanilla world with the same mod pack to confirm it works at all.
- Test RealTerra with C2ME removed.
- Report a count of rivers, lakes and streams per 2,000 × 2,000 area.
- If it still can't work with RealTerra, stop and report options before building anything else.

### 1.5 Canyons always have a river

- Colorado Plateau, Hamersley Gorges, Takachiho Gorge and Moab Red Rock Country slot canyons all carry a river (or a seasonal creek in Moab) along the floor.
- That river connects into the river network: in from upstream, out to the ocean or a lake.
- The canyon floor is 8–30 blocks wide: river channel, sand and gravel banks, a strip of riverside vegetation.

### 1.6 Sea level and beaches

**One sea level**
- All ocean and sea-connected water sits at exactly Y 63.
- No ocean water at other heights, no stepped water along coasts.
- Inland pools at other heights (lagoons, travertine lakes, hot springs, paddies) must be at least 32 blocks from the ocean and never connect to it.

**Beaches**
- Every land biome touching an ocean gets a fitting beach 4–12 blocks wide, blended into the land behind it.
- Beach profile, as in the coast reference: grassy upland, then a low rocky cliff or soil bank showing its soil layer, then sand stepping down to the water in slab terraces, with scattered rock spires.

| Beach type | Where |
| --- | --- |
| Sand | Temperate and tropical |
| White sand | Socotra Coast, Maranhão Dunes, Maldivian Atolls, Exmouth Peninsula |
| Black sand | South Iceland Coast |
| Gravel and shingle | Cold biomes, Patagonia, tundra |
| Rocky (boulders, cobblestone, rock pools) | Rocky and mountain coasts |
| Red sand | Namib Coast, Hamersley and Bungle Bungle coasts |

- **Cliff coasts only where intended:** Norwegian Fjords, Fiordland, Ha Long Bay, Phang Nga Bay, Antarctic Ice Shelf, parts of South Iceland Coast.
- **Small coves:** along cliff and rock coasts, occasional small coves with a beach (cove reference).
- **No spits:** dune ridges and other landforms must not continue into the sea as spits.

### 1.7 Placing things on slabs

- Every new slab (grass, dirt, sand and so on) and every bottom slab used in terrain must support anything a full block supports: plants, flowers, saplings, grass, fallen leaves, carpets, snow layers, and blocks and items placed by players.
- Anything sitting on a bottom slab renders and collides 0.5 blocks lower, so it rests on the slab surface instead of floating.
- Grass slabs count as grass/dirt for planting rules (saplings, flowers, crops where relevant).

### 1.8 Fallen leaves

- Placed only on the ground surface, before grass and flowers. Never on top of or in place of a plant.
- With 1.7, they sit correctly on slabs.

### 1.9 Brine pools

- Brine pools must sit on the sea floor.
- Find the actual seabed height and build the basin into it. Never place in open water.

### 1.10 Islands

Oceans are not empty. Add an island system that places islands in ocean biomes. Each island type has its own shape and its own biomes.

| Island type | Where | Size | Shape and biomes |
| --- | --- | --- | --- |
| Atoll islands | Warm oceans (Maldivian Atolls) | Atoll rings 300–1,500 blocks across | Ring reefs just below sea level with small white-sand islets on them (palms, low scrub), shallow turquoise lagoon inside, near-vertical outer wall dropping to deep water. Several atolls in a chain. |
| Socotra Island | Warm arid oceans, rare | 2,000–4,000 blocks across | A large standalone island: Socotra Highlands in the raised interior (plateaus, escarpments, dragon's blood groves), ringed by Socotra Coast (white beaches, lagoons, rocky headlands). The only place both Socotra biomes generate. |
| Volcanic islands, green (Azores Volcanic Islands) | Temperate oceans | 800–2,500 blocks across | Eroded volcanic islands: one or two old cones with crater lakes, steep green slopes, sea cliffs of basalt and tuff, black-sand and pebble coves. |
| Volcanic islands, young (Aeolian Volcanic Islands) | Warm and arid oceans | 300–1,500 blocks across | A single steep dark cone rising from the sea with a summit crater, black sand beaches, bare lava slopes with sparse scrub low down. Some islands in a small group. |
| Rocky islets | All oceans, near coasts | 10–80 blocks | Small rock islands and sea stacks matching the nearby coast's rock. |

Island rules:
- Islands follow the climate system: atolls and Aeolian islands only in warm oceans, Azores islands in temperate oceans, none in polar oceans except rocky islets and icebergs.
- Every island gets proper beaches or cliffs (1.6) and sits at the single sea level.
- Underwater, islands slope down naturally into the surrounding ocean floor (reef walls for atolls, steep rock slopes for volcanic islands), never a flat cut-off.
- Report island counts per 20,000 × 20,000 ocean area. Target at least 3–6 islands of some type in every large ocean area.

### 1.11 Carry-over checks from round 1

Verify each of these still works, and fix it if not:

- Glow kelp and all glowing ocean blocks actually emit light (check with F3).
- Sargassum mats float flat on the water surface (section 4).
- Water features (hot springs, lagoons, travertine pools, waterfalls) place only in their own biome, on flat enough ground, with a closed rim so water can't spill.
- Maranhão dunes are clearly visible, 10–40 blocks tall, with the lagoon feature filling the hollows.
- No features write outside their chunk area. The earlier C2ME error was large dripstone in the giant caverns.
- Slab smoothing, boulders and trees never place inside structure bounding boxes. Villagers were suffocating in walls.
- `/locate biome` is fast.

---

## 2. Terrain detail standard (all biomes)

These rules come from the reference images and apply everywhere unless a biome says otherwise.

1. **Rock rises out of the ground naturally.**
   - Sand, soil or scree builds up around the base of every outcrop, butte, pillar and cliff.
   - Rock never sits on flat ground with a hard edge.
2. **Visible soil layers** where terrain is cut (river banks, cliff tops, coasts, gullies): grass → coarse dirt/dirt → rock.
3. **Strata**
   - Horizontal in plateaus, badlands and canyons.
   - Tilted consistently within a ridge or mountain range.
   - Bands run continuously across a whole formation.
4. **Ledges carry life.** Every cliff ledge wider than one block gets grass, moss or soil, plus plants where the climate allows.
5. **Gentle slopes use slab terracing,** never raw one-block staircases.
6. **Cliff texture**
   - Curved, layered bands of the biome's rock palette (gorge reference).
   - No straight vertical grooves or flat vertical panels that look like buildings.
7. **Gullies.** Steep slopes in arid and mountain biomes get erosion gullies running downhill (ridge-and-gully pattern from the banded badlands reference).
8. **Scree and talus** at the base of every cliff, thinning out with distance.
9. **Boulders and rock features** come from the standard rock system (section 6.4). They're placed in clusters, partly buried, with moss on the shaded side in wet biomes.
10. **Ground variety.** Grass areas mix in coarse dirt, podzol, moss and rooted dirt in noise patches, so no large area is a single block type.
11. **Water edges** are never a hard grass-to-water line. There's always a bank: sand, gravel, mud, reeds or stones.
12. **Every biome has detail at three scales:**
    - Large: landmarks visible from far away.
    - Medium: rock outcrops, ponds, tree groves.
    - Small: boulders, flowers, logs, ground patches.

### 2.1 Rare landmarks (world-wide)

- Several landmarks per biome (roughly one per 1,000 × 1,000 area), chosen from the biome's own list below.
- Landmarks are bigger and more striking than normal features, so players can see them from far away and head toward them.

---

## 3. Biome catalogue

Each entry lists:

- **Terrain:** landform.
- **Surface:** ground blocks.
- **Rock:** cliff and rock palette, strata.
- **Detail:** medium and small features, which make the biome feel alive.
- **Landmarks:** rare.
- **Plants:** non-tree vegetation.
- **Trees:** species folders, placeholder wood in brackets.
- **Water:** water features and colours.

All values are starting points. Match the references.

### 3.1 Polar

#### Antarctic Ice Sheet
- **Terrain:** vast, gently domed ice plains, long shallow undulations, occasional nunataks (dark rock peaks) poking through.
- **Surface:** snow, packed ice, blue ice patches swept clear by wind, snow-layer drifts on the downwind side of every rise.
- **Rock:** nunataks of deepslate, blackstone and stone, with scree aprons half-buried in snow.
- **Detail:**
  - Sastrugi: wind ridges of snow layers in parallel lines.
  - Blue ice fields.
  - Crevasse lines: narrow 1–2 block slots 5–15 deep, partly bridged by snow.
  - Isolated boulders on the ice.
- **Landmarks:** a tall nunatak spire; a meltwater lake of blue ice.
- **Plants:** none.
- **Trees:** none.
- **Water:** none on the surface.

#### Antarctic Ice Shelf
- **Terrain:** flat ice plateau about 40 blocks above sea level ending in sheer ice cliffs. Flat-topped (tabular) icebergs offshore, from 20 to 200 blocks across.
- **Surface:** snow, packed ice.
- **Rock:** cliffs of packed ice and blue ice with horizontal layer bands. Caves and arches along the waterline.
- **Detail:**
  - Cracked cliff edges with collapsed blocks in the water.
  - Small ice floes on the sea.
  - Pressure ridges near the cliff edge.
- **Landmarks:** an ice arch; a giant tabular iceberg.
- **Plants:** none.
- **Trees:** none.
- **Water:** dark navy sea, cold ocean below.

#### Antarctic Peninsula
- **Terrain:** glaciated peaks running straight into the sea, glaciers flowing between them down to the coast, small rocky bays.
- **Surface:** snow and ice high up, gravel and rock near the sea.
- **Rock:** deepslate, stone and blackstone. Steep faces with snow on every ledge.
- **Detail:**
  - Glacier tongues ending in ice cliffs at the sea.
  - Gravel beaches with boulders.
  - Moss patches on sheltered rock near the coast (the only plants).
- **Landmarks:** twin rock peaks with a glacier between them.
- **Plants:** moss carpet, rare.
- **Trees:** none.
- **Water:** cold ocean, floating ice.

#### Chukotka Tundra
- **Terrain:** flat to gently rolling coastal plain, countless small lakes, low hills inland.
- **Surface:** grass (rust and olive tint), moss, coarse dirt, mud around lakes.
- **Rock:** andesite and stone outcrops on hilltops, frost-shattered into boulder fields.
- **Detail:**
  - Polygon ground: shallow cracks in a net pattern on flat areas.
  - Many small ponds with mud edges.
  - Boulder fields on rises.
  - Lasting snow patches in hollows.
- **Landmarks:** a pingo (a 15–30 block tall rounded ice-cored mound covered in grass); a large shallow lake.
- **Plants:** tundra shrubs (rust, red), sweet berry bushes, short grass, moss carpet, cotton-grass-like white flowers (azure bluet clusters).
- **Trees:** `dwarf_larch` (spruce), very rare.
- **Water:** grey-blue lakes.

#### Siberian Tundra
- **Terrain:** flat plain with wide meandering rivers, oxbow lakes, terraces along river valleys.
- **Surface:** grass (olive), moss, snow patches, gravel along rivers.
- **Rock:** stone and gravel exposed only in river cut-banks.
- **Detail:**
  - River banks with lasting snow and ice shelves.
  - Thermokarst ponds (round sunken lakes).
  - Gravel bars.
  - Frost-heaved mounds.
- **Landmarks:** a large river with a broad gravel delta.
- **Plants:** tundra shrubs, moss, short grass, lingonberry (sweet berry) bushes.
- **Trees:** `dwarf_larch` (spruce) in sheltered valleys.
- **Water:** grey rivers and lakes.

### 3.2 Cold temperate

#### South Iceland Coast
- **Terrain:** black sand beaches, basalt column cliffs, sea stacks offshore, mossy lava plains behind the coast.
- **Surface:** black sand, black sand slabs, moss block, moss carpet, gravel.
- **Rock:** basalt, smooth basalt, blackstone, deepslate. Hexagonal basalt column clusters (basalt reference): broken columns stepping down like stairs, column caves.
- **Detail:**
  - Sea stacks (pointed basalt spires) offshore.
  - Rock arches.
  - Boulders on the beach.
  - Moss-covered lava fields with lumpy surface.
  - Small waterfalls falling off the coastal cliffs.
- **Landmarks:** a tall sea-stack group; a basalt column cave.
- **Plants:** moss carpet everywhere inland, short grass, rare lupin (allium) fields.
- **Trees:** none.
- **Water:** grey-green sea, low coastal fog.

#### Icelandic Highlands
- **Terrain:** mossy lava plains, river gorges with waterfalls, small volcanic cones, glacier-fed braided rivers.
- **Surface:** moss block, moss carpet, coarse dirt, black sand in riverbeds, gravel.
- **Rock:** basalt, tuff, blackstone. Gorges lined with basalt columns.
- **Detail:**
  - Gorges with waterfalls dropping in from side streams.
  - Braided rivers with gravel islands.
  - Lumpy lava fields.
  - Small craters.
  - Steam vents (magma block under water, no particles from us).
- **Landmarks:** a large two-step waterfall into a gorge; a crater lake.
- **Plants:** moss everywhere (green), short grass in sheltered spots.
- **Trees:** none.
- **Water:** glacier-blue rivers.

#### Norwegian Fjords
- **Terrain:** wide U-shaped valleys flooded by the sea, very deep water.
- **Mountains:** asymmetric, like the tilted rock-fin reference.
  - One steep cliff face (70–90°) and one long grassy back slope.
  - The cliff face is cut by many horizontal and slightly tilted ledges following the strata. Every ledge carries grass and moss, so the face reads as stacked layers, never panels or grooves.
  - Strata tilt consistently within a range.
  - Some rounded, glacier-smoothed tops.
- **Surface:** grass, podzol, moss on slopes; gravel and rock at the waterline.
- **Rock:** stone, andesite, tuff, mossy cobblestone.
- **Detail:**
  - Ribbon waterfalls falling from hanging valleys into the fjord.
  - Talus fans at cliff bases.
  - Small farm-like flat ledges halfway up the walls with grass.
  - Boulders, small rocky islands in the fjord.
  - Gravel deltas where rivers enter.
- **Landmarks:** a cliff pulpit (flat rock platform jutting over the fjord); a very tall waterfall.
- **Plants:** ferns, short grass, flowers on ledges (bluebells: azure bluet, cornflower), moss.
- **Trees:** `spruce`, `birch` (spruce, birch).
- **Water:** deep green-blue fjord water.

#### Patagonian Andes
- **Terrain:** granite horns and needles rising sharply, glaciers between them, glacial valleys with lakes.
- **Surface:** gravel, snow high up, sparse grass and moss in valleys.
- **Rock:** granite, stone, diorite. Sheer vertical towers with dark caps (blackstone/deepslate band at the top), scree slopes below.
- **Detail:**
  - Moraine ridges (gravel and boulder ridges) around lakes.
  - Glacier tongues ending in milky lakes.
  - Huge boulders in valleys.
  - Waterfalls from hanging glaciers.
- **Landmarks:** a group of three granite towers; a glacier lake with icebergs.
- **Plants:** sparse grass, moss, low shrubs.
- **Trees:** `southern_beech` (oak) in sheltered valleys.
- **Water:** milky turquoise lakes.

#### Patagonian Steppe
- **Terrain:** wide rolling golden plains, low flat-topped mesas, shallow valleys with streams.
- **Surface:** grass (golden tint), coarse dirt, gravel patches.
- **Rock:** andesite and sandstone on mesa edges, horizontal bands.
- **Detail:**
  - Scattered boulders.
  - Dry stony streambeds.
  - Small turquoise lagoons with white salt-crust edges (calcite).
  - Wind-shaped low shrubs.
- **Landmarks:** a lone mesa with a flat top; a large lagoon.
- **Plants:** golden tall grass, low shrubs (dead bush and sweet berry mix), rare flowers.
- **Trees:** `southern_beech_windbent` (oak), very rare.
- **Water:** pale turquoise lakes.

#### Fiordland
- **Terrain:** near-vertical walls dropping into dark sounds, rounded summits, valleys full of rainforest.
- **Surface:** moss, podzol, rooted dirt.
- **Rock:** stone, andesite, mossy cobblestone. Walls follow the same ledge rule as Norwegian Fjords, but with more moss and plants covering them.
- **Detail:**
  - Waterfalls straight into the sea, many of them.
  - Moss-covered boulders.
  - Fallen moss-covered logs.
  - Streams everywhere.
  - Hanging roots and vines on wet walls.
- **Landmarks:** a sound with three waterfalls; a dome mountain rising from the water.
- **Plants:** ferns, large ferns, moss carpet, vines, hanging roots.
- **Trees:** `southern_beech` (oak).
- **Water:** very dark water, heavy mist (fog colour).

#### Southern Alps
- **Terrain:** snowy jagged ridges, braided river valleys with wide gravel beds, tussock-covered slopes.
- **Surface:** grass (tussock tint), gravel in valleys, snow above the alpine zone.
- **Rock:** stone, andesite, diorite with scree slopes.
- **Detail:**
  - Braided rivers (several channels across a wide gravel bed).
  - Scree fans.
  - Alpine lakes.
  - Boulder fields.
- **Landmarks:** a glacier with a terminal lake.
- **Plants:** tussock (golden tall grass), short grass, alpine flowers (oxeye daisy, azure bluet).
- **Trees:** `southern_beech` (oak) on lower slopes.
- **Water:** glacier blue.

#### Hokkaido Volcanic Plain
- **Terrain:** a single huge volcanic cone (about 600 blocks above the plain, smooth concave flanks, summit crater) rising over a golden plain with lakes.
- **Surface:** grass (golden), podzol, tuff and basalt high on the cone, snow cap.
- **Rock:** tuff, basalt, stone. Radial gullies running down the cone.
- **Detail:**
  - Old lava flows (basalt tongues) on the plain.
  - Small lakes.
  - Flower fields.
  - Boulders.
- **Landmarks:** the volcano itself; a crater lake.
- **Plants:** golden tall grass, white flowers, lily of the valley.
- **Trees:** `white_blossom`, `japanese_red_pine` (cherry, spruce).
- **Water:** clear blue lakes.

#### Black Forest (new)
- **Terrain:** rolling hills and low mountains, small valleys with streams.
- **Surface:** podzol, moss, coarse dirt, grass in clearings.
- **Rock:** granite and stone outcrops, moss-covered.
- **Main forest:** dense and dark, ferns, berry bushes, mossy boulders, small streams.
- **Windthrow areas** (clearings 40–100 blocks across):
  - Storm-felled trunks lying in random directions.
  - Broken trunks standing 2–6 blocks tall.
  - Short stumps (1–2 blocks plus bark slabs).
  - Moss carpet on fallen trunks.
  - Young spruces regrowing.
  - Use spruce wood and bark slabs only.
- **Flower meadow areas:** open clearings with dense patches of cornflower, oxeye daisy, allium and lily of the valley, and scattered lone spruces.
- **Landmarks:** a granite tor above the treeline; a forest lake.
- **Plants:** ferns, large ferns, sweet berry bushes, mushrooms, moss carpet.
- **Trees:** `spruce_tall`, `spruce_medium`, `spruce_small` (spruce).
- **Water:** dark forest streams.

#### Karelian Birch Forest (new)
- **Terrain:** low rolling land, many small lakes, granite outcrops smoothed by glaciers.
- **Surface:** grass with coarse-dirt patches, moss, ferns.
- **Leaf colours:** three new birch leaf blocks (fresh light green, yellow-green, early-autumn gold). Tree templates use them; mix them in large noise patches across the forest.
- **Rock:** granite, rounded and low.
- **Detail:**
  - Many small lakes with sand-slab banks (birch-island reference).
  - Granite boulders.
  - Lingonberry bushes.
  - Fallen birch logs.
- **Landmarks:** a lake with a birch-covered island.
- **Plants:** ferns, short grass, sweet berry bushes, lily of the valley.
- **Trees:** `birch`, `birch_gold`, `spruce_small` (birch, spruce).
- **Water:** clear blue lakes, seagrass beds.

### 3.3 Temperate

#### Aso Grasslands
- **Terrain:** rolling green hills, wide grassy caldera-like basins, gentle ridges.
- **Surface:** grass, coarse-dirt patches.
- **Rock:** andesite and tuff outcrops on ridges.
- **Detail:**
  - Huge susuki fields with white pampas patches (section 4).
  - Boulders.
  - Small ponds.
  - Paths of coarse dirt along ridges.
- **Landmarks:** a lone volcanic hill (smoking vent made of magma block, no particles from us).
- **Plants:** susuki (mostly), pampas, short grass, wildflowers.
- **Trees:** `japanese_red_pine` (spruce), rare.
- **Water:** small clear ponds.

#### Takachiho Gorge
- **Terrain:** narrow basalt gorge 30–120 blocks deep, river at the bottom, forest above.
- **Surface:** grass, moss, podzol.
- **Rock:** basalt, smooth basalt, andesite. Columnar walls with moss and ferns on ledges.
- **Detail:**
  - Waterfalls into the gorge.
  - Boulders in the river.
  - Moss-covered walls.
  - Vines hanging down the walls.
- **Landmarks:** a waterfall falling from the gorge rim into a pool.
- **Plants:** ferns, moss, vines.
- **Trees:** `japanese_maple`, `japanese_cedar` (dark oak, spruce).
- **Water:** emerald water.

#### Japanese Ginkgo Forest
- **Terrain:** gentle hills.
- **Surface:** gold fallen-leaf carpet (section 1.8 rules), podzol, grass.
- **Rock:** stone and andesite, low.
- **Detail:**
  - Mossy boulders.
  - Small streams.
  - Clearings carpeted in gold leaves.
- **Landmarks:** an ancient giant ginkgo (template).
- **Plants:** short grass, ferns.
- **Trees:** `ginkgo` (oak).
- **Water:** clear streams.

#### Japanese Lily Fields
- **Terrain:** hillsides and terraces.
- **Surface:** grass.
- **Rock:** stone and tuff.
- **Detail:**
  - Dense red spider lily carpets in large patches.
  - Stone-edged terraces.
  - Small streams.
- **Landmarks:** a hillside fully covered in lilies.
- **Plants:** red spider lily, short grass.
- **Trees:** `japanese_maple` (dark oak), scattered.
- **Water:** small streams, grey mist (fog colour).

#### Alabaster Coast (new: Normandy white chalk cliffs, Étretat style)
- **Terrain:** a grassy plateau ending abruptly in white chalk sea cliffs 30–80 blocks tall, with natural arches, needle-shaped sea stacks, coves and small offshore chalk islets (both white-cliff references).
- **Surface:** grass on the plateau, a visible soil layer at the cliff top (grass → coarse dirt), pebble beaches below.
- **Rock:**
  - Main cliff: calcite, diorite and white concrete mixed with noise, weathered into rounded vertical ribs (not flat panels).
  - Thin horizontal flint bands every 5–10 blocks (andesite or tuff, one block thick), continuous along the cliff.
  - Moss and grass patches on ledges and arch tops.
  - Base: a dark wave-cut platform at sea level (stone, tuff, deepslate) with seagrass and kelp around it.
- **Detail:**
  - Natural arches of different sizes, some reaching into the sea.
  - Needle sea stacks 20–60 tall, some with grass caps.
  - Sea caves at the cliff base (short, sealed).
  - Collapsed chalk blocks and boulders at the base.
  - Pebble and shingle coves (gravel, cobblestone, calcite pebbles as slabs).
  - Small chalk islets offshore.
  - On the plateau: wildflower meadows, hedgerow-like lines of bushes, low rolling fields.
- **Landmarks:** a large arch with a needle stack beside it; a long cliff line with several arches in a row.
- **Plants:** short grass, wildflowers (poppy, oxeye daisy, cornflower), sea-cliff moss.
- **Trees:** `broadleaf_forest` (oak), sparse, set back from the edge.
- **Water:** clear blue-green sea, lighter turquoise over the chalk platform.

#### Azores Volcanic Islands (new, island biome, see 1.10)
- **Terrain:** green eroded volcanic islands with one or two old cones, crater lakes (sometimes two lakes of different colour), steep green slopes, deep valleys.
- **Surface:** grass, moss, podzol; black sand and pebbles at the coast.
- **Rock:** basalt, tuff, blackstone in sea cliffs and valley walls.
- **Detail:**
  - Crater lakes with steep forested rims.
  - Basalt sea cliffs with small waterfalls.
  - Black-sand coves, rock pools, natural lava-rock pools at the shore.
  - Hedgerow lines across pastures (bush rows).
- **Landmarks:** a twin crater lake (one blue, one green water); a coastal waterfall.
- **Plants:** ferns, large ferns, hydrangea-like flower clusters (allium, blue orchid, cornflower), moss.
- **Trees:** `broadleaf_forest`, `japanese_cedar` (oak, spruce).
- **Water:** deep blue sea; crater lakes use their own water colours.

#### Aeolian Volcanic Islands (new, island biome, see 1.10)
- **Terrain:** a single steep dark volcanic cone rising from the sea, summit crater, lava channels down one flank. Small islands in a group.
- **Surface:** black sand, basalt, gravel on upper slopes; coarse dirt and sparse grass low down.
- **Rock:** basalt, blackstone, smooth basalt, tuff; some magma blocks in the summit crater.
- **Detail:**
  - Black sand beaches.
  - Old lava flows reaching the sea as rough basalt tongues.
  - Pumice-like light patches (tuff, calcite) on slopes.
  - Small terraced fields low on the slopes (grass slabs).
- **Landmarks:** the active-looking summit crater; a lava flow entering the sea.
- **Plants:** dry grass, dead bushes, low scrub.
- **Trees:** `olive` (oak) on lower terraces, rare.
- **Water:** deep blue sea.

#### Rocky Mountain Geyser Basin
- **Terrain:** flat to gently rolling basin with mineral flats.
- **Surface:** calcite, white terracotta, coarse dirt; grass at edges.
- **Rock:** calcite, diorite, tuff.
- **Detail:**
  - Hot springs with coloured terracotta rings (light blue → yellow → orange → brown) around vivid blue water.
  - Geyser cones (calcite mounds 3–8 tall with a water vent).
  - Mud pots (mud pools).
  - Runoff channels coloured orange.
  - Dead trees at the edges.
- **Landmarks:** a giant prismatic spring 40+ blocks across.
- **Plants:** short grass at edges only.
- **Trees:** `lodgepole_pine`, `dead_pine` (spruce).
- **Water:** sub-biome water colour per spring.

#### Rocky Mountain Lakes
- **Terrain:** alpine lakes in valleys under granite peaks.
- **Surface:** grass, podzol, gravel shores.
- **Rock:** granite, stone, andesite with scree.
- **Detail:**
  - Fallen logs in the water.
  - Boulders on shores.
  - Meadows with flowers.
  - Streams feeding lakes.
- **Landmarks:** a lake with a cliff wall behind it.
- **Plants:** wildflowers, ferns.
- **Trees:** `spruce`, `lodgepole_pine` (spruce).
- **Water:** clear blue.

#### Northern California Redwoods
- **Terrain:** rolling coastal hills, deep shaded valleys, creeks.
- **Surface:** podzol, coarse dirt (red-brown), moss, fern carpet.
- **Rock:** stone and andesite, mossy.
- **Detail:**
  - Fallen giant logs (redwood wood).
  - Huge stumps.
  - Creeks with mossy rocks.
  - Fern-covered ground.
- **Landmarks:** a cathedral grove of the largest trees.
- **Plants:** ferns, large ferns, moss.
- **Trees:** `coast_redwood`, `coast_redwood_giant` (placeholder: spruce).
- **Water:** clear creeks.

#### Wulingyuan Pillars
- **Terrain:** forest of sandstone pillars 40–300 blocks tall rising from a forested valley floor.
- **Surface:** grass and moss on top, forest floor below.
- **Rock:** stone, andesite, sandstone streaks. Pillars have horizontal cracks and ledges; vegetation on every ledge.
- **Detail:**
  - Pillars grounded with scree and soil at the base.
  - Streams winding between pillars.
  - Natural bridge arches between some pillars.
- **Landmarks:** a natural stone bridge high up.
- **Plants:** ferns, vines on pillars.
- **Trees:** `japanese_red_pine` on pillar tops, `broadleaf_forest` below (spruce, oak).
- **Water:** streams, heavy white mist (fog colour).

#### Sichuan Travertine Lakes
- **Terrain:** terraced lakes stepping down valleys, forested slopes.
- **Surface:** grass, calcite lake beds and terrace rims.
- **Rock:** calcite, diorite.
- **Detail:**
  - Travertine terraces (calcite rims with water stepping down).
  - Small waterfalls between terraces.
  - Submerged fallen logs visible in the clear water.
- **Landmarks:** a wide waterfall curtain over travertine.
- **Plants:** reeds, ferns.
- **Trees:** `autumn_broadleaf` (dark oak), `spruce`.
- **Water:** bright turquoise.

#### Guilin Karst (new)
- **Terrain:** rounded karst towers rising from flat green valleys, slow green rivers winding between them.
- **Surface:** grass, rice paddies in valley floors, mud along rivers.
- **Rock:** stone, calcite, diorite. Rounded towers with jungle-covered tops and sheer streaked faces.
- **Detail:**
  - Slow river meanders.
  - Riverside bamboo clumps.
  - Small caves at the base of towers (sealed, no long tunnels).
- **Landmarks:** a karst tower with a hole through it.
- **Plants:** bamboo clumps, reeds, ferns.
- **Trees:** `autumn_broadleaf`, `broadleaf_forest` (dark oak, oak).
- **Water:** green rivers.

#### Sagano Bamboo Grove (new)
- **Terrain:** gentle hills and small valleys. Most valleys carry a stream or small river with mossy boulders along the banks.
- **Bamboo:**
  - A placement feature stacks vanilla bamboo 20–30 blocks tall in dense stands with uneven heights.
  - Large bamboo leaves on the top 4–6 segments.
  - Where stands are densest, close the canopy with a new full-block "bamboo canopy leaves" block (light green, decays like leaves), so the sky is partly hidden.
- **Paths:**
  - 3–5 block wide corridors that follow contours and connect small clearings.
  - Surfaced with coarse dirt, gravel and moss slabs.
  - Bamboo is densest along corridor edges.
  - Corridors cross streams at shallow, rocky fords.
- **Surface:** podzol, moss, fallen-leaf carpet. No snow.
- **Plants:** ferns, moss.
- **Trees:** `japanese_red_pine` (spruce), rare.
- **Water:** clear streams.

### 3.4 Arid

#### Saharan Erg
- **Terrain:** huge dune seas. Crescent and star dunes 10–60 blocks tall, steep downwind faces, ripples (slab lines) on upwind faces.
- **Surface:** sand.
- **Rock:** sandstone.
- **Detail:**
  - Sandstone inselbergs (lone rock hills 20–60 blocks) with sand drifted against their bases.
  - Half-buried boulders.
  - Wind-carved mushroom rocks.
  - Gravel pans between dunes.
  - Partly buried fossil skeletons (bone blocks).
- **Landmarks:** an oasis (palms and a pool, at least 32 blocks from the ocean); a giant star dune.
- **Plants:** dead bushes, very rare.
- **Trees:** `date_palm` (jungle) at oases only.
- **Water:** oasis pools only.

#### Namib Coast
- **Terrain:** tall red dunes running straight into the ocean, flat gravel plains inland.
- **Surface:** red sand, sand.
- **Rock:** red sandstone.
- **Detail:**
  - Dune ridges with slab ripples.
  - Gravel plains with scattered stones.
  - Dead tree pans (white clay flats with dead trees).
  - Shipwreck-coast debris (driftwood logs).
- **Landmarks:** a clay pan with dead trees.
- **Plants:** dead bushes.
- **Trees:** `dead_acacia` (acacia).
- **Water:** cold sea, coastal fog colour.

#### Maranhão Dunes
- **Terrain:** white dunes 10–40 tall with turquoise lagoons in the hollows (lagoon feature, local water level, never touching the ocean).
- **Surface:** white sand.
- **Rock:** calcite, rare.
- **Detail:**
  - Lagoons of different sizes at different heights.
  - Ripples.
  - Sparse grass at lagoon edges.
- **Landmarks:** a chain of lagoons in a long hollow.
- **Plants:** short grass at edges.
- **Trees:** none.
- **Water:** vivid turquoise.

#### Tuwaiq Escarpment
- **Terrain:** a long layered escarpment hundreds of blocks long above desert plains, with spurs and gullies.
- **Surface:** sand, coarse dirt, gravel.
- **Rock:** horizontal bands of orange, yellow and white terracotta and sandstone. Gullies cut into the face, talus slopes below.
- **Detail:**
  - Fallen blocks at the base.
  - Dry wadis leading away from the cliff.
  - Gravel plains.
- **Landmarks:** an "edge of the world" point: a cliff prow with a sheer drop.
- **Plants:** dead bushes, rare acacia.
- **Trees:** `umbrella_acacia` (acacia), rare.
- **Water:** none.

#### Najd Rocky Desert
- **Terrain:** gravel plains, low rocky hills, wind-carved rocks.
- **Surface:** gravel, coarse dirt, red sand patches.
- **Rock:** granite, red sandstone.
- **Detail:**
  - Mushroom rocks.
  - Boulder fields.
  - Dry wadis.
  - Desert pavement (gravel with scattered stones).
- **Landmarks:** a large balanced rock.
- **Plants:** dead bushes.
- **Trees:** `umbrella_acacia`, rare.
- **Water:** none.

#### Hejaz Wadis
- **Terrain:** eroded sandstone towers and canyons, wide dry riverbeds.
- **Surface:** sand, coarse dirt.
- **Rock:** red sandstone, orange terracotta, eroded into fins and towers.
- **Detail:**
  - Wadi floors with sand and gravel.
  - Wells/pools at rare points.
  - Rock towers with sand ramps.
- **Landmarks:** a rock arch; a lone giant rock monolith.
- **Plants:** dead bushes, short grass in wadis.
- **Trees:** `umbrella_acacia`, `date_palm`.
- **Water:** rare pools.

#### Colorado Plateau
- **Terrain:** a very deep layered canyon.
  - Walls step like the real Grand Canyon: sheer cliff bands alternating with sloped talus benches.
  - Horizontal strata continuous along the whole wall.
  - Side canyons branch off.
  - Buttes and temples stand inside the canyon.
  - **A river always flows at the bottom** (section 1.5).
- **Surface:** red sand, coarse dirt on rims and benches.
- **Rock:** red, orange, white and brown terracotta bands, red sandstone.
- **Detail:**
  - Talus slopes.
  - Gravel bars in the river.
  - Green riparian strip along the river.
  - Juniper and pinyon scrub on rims and benches.
- **Landmarks:** a horseshoe bend; a viewpoint prow on the rim.
- **Plants:** dry grass, dead bushes, cactus (rare).
- **Trees:** `juniper`, `pinyon` (spruce placeholders).
- **Water:** green river water.

#### Moab Red Rock Country (new)
- **Terrain:** red sandstone fins, natural arches (3D density), balanced rocks, slickrock domes, slot canyons with a seasonal creek.
- **Surface:** red sand, red sandstone slickrock.
- **Rock:** red sandstone, orange terracotta, white sandstone caps.
- **Detail:**
  - Arches of different sizes.
  - Fins in parallel rows.
  - Potholes with water in slickrock.
  - Balanced rocks.
- **Landmarks:** a huge arch; a delicate freestanding arch.
- **Plants:** dead bushes, dry grass.
- **Trees:** `juniper` (spruce).
- **Water:** slickrock potholes, creek in slot canyons.

#### Bungle Bungle Range
- **Terrain:** clusters of beehive domes 30–80 tall with deep, narrow slots between them.
- **Surface:** red sand, dry grass.
- **Rock:** horizontal orange and black terracotta stripes wrapping around each dome.
- **Detail:**
  - Narrow gorges between domes with palm-filled floors.
  - Boulders.
- **Landmarks:** a gorge opening into a round amphitheatre.
- **Plants:** spinifex, dry grass.
- **Trees:** `fan_palm` (jungle) in gorges.
- **Water:** rare pools in gorges.

#### Hamersley Gorges
- **Terrain:** flat red plateau cut by narrow gorges with pools and a creek at the bottom.
- **Surface:** red sand, coarse dirt, spinifex.
- **Rock:** red and brown terracotta in many thin bands, granite.
- **Detail:**
  - Gorges with pools and small waterfalls.
  - Layered ledges.
  - Boulders.
- **Landmarks:** a circular pool at a gorge junction.
- **Plants:** spinifex.
- **Trees:** `eucalyptus_white` (birch).
- **Water:** turquoise pools.

#### Exmouth Peninsula
- **Terrain:** pale limestone canyons running down to a reef coast.
- **Surface:** sand, coarse dirt.
- **Rock:** calcite, orange terracotta.
- **Detail:**
  - Canyon creeks reaching the sea.
  - White beaches.
  - Reef just offshore (warm ocean).
- **Landmarks:** a canyon mouth opening onto a beach.
- **Plants:** scrub, spinifex.
- **Trees:** `eucalyptus_white`.
- **Water:** turquoise reef sea.

#### Socotra Highlands
- **Placement:** only on Socotra Island (1.10), in the raised interior.
- **Terrain:** dry limestone plateaus and escarpments, rocky slopes.
- **Surface:** coarse dirt, gravel.
- **Rock:** diorite, calcite, stone.
- **Detail:**
  - Limestone outcrops.
  - Boulder fields.
  - Dry gullies.
- **Landmarks:** a dense grove of dragon's blood trees on a plateau edge.
- **Plants:** dry grass, dead bushes, cactus clusters, low succulent shrubs.
- **Trees:** `dragons_blood`, `frankincense` (placeholder: acacia).
- **Water:** none.

#### Socotra Coast
- **Placement:** only on Socotra Island (1.10), as the ring around Socotra Highlands.
- **Terrain:** white lagoons and pale dunes **with much more rock**: limestone and diorite outcrops, boulders and rocky slopes between the sand areas.
- **Surface:** white sand, coarse dirt.
- **Rock:** diorite, calcite.
- **Detail:**
  - Rocky headlands.
  - Tide pools.
  - Shallow white lagoons.
- **Landmarks:** a white-sand lagoon enclosed by rocky headlands.
- **Plants:** vanilla cactus clusters, dead bushes, dry grass tufts, low succulent shrubs.
- **Trees:** `dragons_blood`, `frankincense`.
- **Water:** turquoise lagoons.

### 3.5 Tropical

#### Great Rift Valley Savanna
- **Terrain:** flat golden grassland, low ridges, a long escarpment edge in places.
- **Surface:** grass (golden), coarse dirt.
- **Rock:** granite kopjes (boulder piles).
- **Detail:**
  - Termite mounds (coarse dirt and terracotta columns 2–5 tall).
  - Seasonal pools with mud edges.
  - Game trails (coarse dirt lines).
- **Landmarks:** a lone giant acacia; a large kopje.
- **Plants:** golden tall grass, short grass.
- **Trees:** `umbrella_acacia`, `umbrella_acacia_giant`.
- **Water:** muddy pools.

#### Menabe Baobab Plains
- **Terrain:** flat red plain, shallow wetlands.
- **Surface:** red coarse dirt, grass, mud.
- **Rock:** red sandstone, rare.
- **Detail:**
  - Rice paddies near water.
  - Shallow ponds with lily pads.
  - Dirt tracks.
- **Landmarks:** an avenue-like line of baobabs.
- **Plants:** dry scrub, short grass.
- **Trees:** `baobab`, `baobab_avenue` (placeholder: acacia).
- **Water:** shallow brown ponds.

#### Malagasy Highlands
- **Terrain:** smooth rolling green hills.
- **Surface:** grass, red coarse dirt where eroded.
- **Rock:** granite domes and tors.
- **Detail:**
  - Lavaka (red terracotta erosion gullies cut into hillsides).
  - Boulder clusters.
  - Small rice paddies in valley floors.
- **Landmarks:** a large granite dome.
- **Plants:** short grass, tall grass.
- **Trees:** rare, in hill folds (`broadleaf_forest`).
- **Water:** small streams.

#### Northern Thai Rice Terraces
- **Terrain:** contour terraces on slopes, forested ridges.
- **Surface:** grass, mud, paddy water.
- **Rock:** stone.
- **Detail:**
  - Paddies with rice plants.
  - Terrace walls of grass slabs.
  - Streams down the slopes.
- **Landmarks:** a bowl-shaped valley fully terraced.
- **Plants:** rice plants, tall grass.
- **Trees:** `tropical_jungle` (jungle) on ridges.
- **Water:** paddy water.

#### Mù Cang Chải Terraces
- Same as Northern Thai Rice Terraces, with steeper and more curved terrace bowls and less forest.

#### Ha Long Bay
- **Terrain:** limestone karst islands rising from emerald water, following the karst concept reference:
  - Rounded massifs covered in jungle on top and on every ledge.
  - Sheer pale limestone faces with dark vertical streaks.
  - Undercut notches at sea level.
  - Variants: wide dome, split twin tower, tall single tower.
- **Surface:** grass and moss on tops.
- **Rock:** stone, calcite, diorite.
- **Detail:**
  - Small beaches in coves.
  - Sea caves (sealed, short).
  - Rock arches.
- **Landmarks:** a twin-tower island; an island with an arch.
- **Plants:** vines, ferns.
- **Trees:** `tropical_jungle`.
- **Water:** emerald water.

#### Phang Nga Bay
- **Terrain:** same karst style as Ha Long Bay, with more tall single towers and mangrove shores.
- **Surface:** mud, grass.
- **Rock:** stone, calcite.
- **Detail:**
  - Mangrove forests along shores.
  - Mud flats at low tide areas.
- **Landmarks:** a needle-shaped tower in open water.
- **Plants:** vines.
- **Trees:** `mangrove` (mangrove), `tropical_jungle`.
- **Water:** green water.

### 3.6 Transitions

| Biome | Look |
| --- | --- |
| Sahel Scrub | Sparse dry grass, sand patches, `umbrella_acacia`, termite mounds |
| Scandinavian Taiga | Spruce, podzol, boulders, small lakes |
| Patagonian Forest | `southern_beech`, moss, `larch` |
| Kimberley Scrubland | Red sand, spinifex, `eucalyptus_white` |

### 3.7 Oceans

All oceans:
- Seabed has variety: sand ripples, gravel patches, rock outcrops, boulders.
- Kelp only in cold and temperate oceans; coral only in warm oceans.

| Biome | Look |
| --- | --- |
| Coral Triangle Shallows | Sandy flats, rock arches, coral mounds, seagrass, sea pickles |
| Maldivian Atolls | Atoll chains (1.10): ring reefs, inner reef rings, white islets with palms, near-vertical outer wall into deep water |
| Great Barrier Reef | Large reef plateaus with channels, glowing coral in cracks |
| Monterey Kelp Forest | Rocky floor, giant kelp columns up to the surface, glow kelp at the edges |
| Sargasso Sea | Grassy seabed plateaus, sargassum mats on the surface (section 4) |
| Emperor Seamounts | Isolated undersea mountains, coral or kelp on summits by climate |
| Great Blue Hole | Circular shaft into the cavern layer, stalactites below −50 |
| Mid-Atlantic Ridge | Basalt rift, vent chimneys, magma at vents, tube worms |
| Gulf of Mexico Brine Pools | Basins **on the seabed** with brine lakes and mussel-bed rims |
| Abyssal Plain | Dunes and crag fields, near black |
| Mariana Trench | Stepped walls, black |
| Polar Ocean | Gravel shelf, kelp at the edges, pack ice and icebergs on the surface, no coral |

---

## 4. Plants

**Pampas grass** (replace the current one)
- Do not copy textures from any other mod. Draw original textures.
- A 2-block tall cross-plane plant:
  - Lower part: dense green-olive leaf blades, some arching.
  - Upper part: 3–5 white/cream feathery plumes at different heights, the tallest reaching the top of the second block.
- 3 texture variants, picked randomly.

**Susuki silver grass** (new)
- About 1.5 blocks tall: a 2-block plant with a shorter top texture.
- Olive leaves with golden-tan plumes.
- 3 variants.

**Placement:** both in dense noise-driven clumps with gaps. Aso Grasslands is mostly susuki with pampas patches.

**Sargassum**
- A flat layer floating on the water surface (lily-pad placement rules).
- Fallen-leaves texture recoloured golden-brown/olive.
- Placed in drifting clumps and long lines from noise.

**Also used above:** red spider lily, golden tall grass, rice plant, tundra shrubs, spinifex, bamboo canopy leaves. Create any that don't exist yet.

---

## 5. Work order and reporting

### 5.1 Batches

Commit and push after each batch.

1. **World systems:** 1.1 climate and sizes, 1.2 definition, 1.3 caves.
2. **Water:** 1.4 rivers and lakes, 1.5 canyons, 1.6 sea level and beaches, Streams Reflowing check.
3. **Islands:** 1.10 island system with all island types.
4. **Fixes:** 1.7 slabs, 1.8 fallen leaves, 1.9 brine pools, 1.11 carry-over checks.
5. **Templates:** section 6 (install the ZIP, loader, swaps, rock and log systems, commands, gallery test).
6. **Terrain detail standard:** section 2, applied globally.
7. **Biomes, one climate band at a time:** arid, cold temperate, temperate, tropical, polar, then oceans.
   - Existing biomes are brought up to their section 3 description.
   - New biomes (Black Forest, Karelian Birch Forest, Guilin Karst, Moab Red Rock Country, Sagano Bamboo Grove, Alabaster Coast, Azores Volcanic Islands, Aeolian Volcanic Islands) are created.
8. **Plants:** section 4.

### 5.2 Each batch report

- What changed, file by file in short form.
- Screenshots at fixed coordinates on a fixed seed: before and after, next to the matching reference image.
- For biome batches: one wide shot and one close shot per biome, plus each landmark.
- Chunk time (ms/chunk) and the multiple of vanilla.
- Open issues.
- Update `PROGRESS.md` and the spec file.

### 5.3 Stop and ask

Stop and ask the owner when:

- A description here is unclear or two parts conflict.
- Streams Reflowing can't be made to work.
- A change would need world height, sea level or the natural block whitelist to change.

---

## 6. Template integration (trees, logs, rocks)

**Inputs from the owner:**
- `realterra_templates.zip` (v8): 363 trees, 22 logs, stumps and trunks, 65 rocks, `manifest.json`, preview sheets.
- `realterra_tree_species.json`: blocks and sizes per tree species.
- `realterra_rock_types.json`: rock palettes, types, modifiers and per-biome assignments.
- `RealTerra Template Generation Spec.md`: exact file format and marker blocks.
- `realterra_template_quality_check.py`: quality checker. Not your job to fix templates, but useful to understand them.

### 6.1 Install

- Copy the ZIP's `data/realterra/structure/` into `src/main/resources/data/realterra/structure/`.
- Copy `manifest.json` to `src/main/resources/data/realterra/templates_manifest.json`.
- Copy `previews/` to `docs/template_previews/`. Don't ship them in the jar.
- Put the two JSON files in `src/main/resources/data/realterra/config/` and load them at startup. They're the single source of truth for species, palettes and rock assignments. Don't hard-code their contents.

### 6.2 Block id check (do this first)

- List every `realterra:` block id used in the templates and in the two JSON files. Compare against the mod's block registry.
- For any id that doesn't exist:
  - Either register it (preferred, if it's one of the planned blocks: new woods, bark slabs, leaves),
  - Or add an id remap table in the template loader.
- An unknown id must never silently load as air.
- At startup, log a clear error listing any template block that can't be resolved.
- **Blocks the templates and swaps need:**
  - **Woods:** redwood, baobab, palm, red pine, dragon's blood.
  - **Bark slabs:** oak, spruce, birch, jungle, acacia, dark oak, mangrove, cherry, redwood, baobab, dragon's blood, palm, red pine.
  - **Leaves:** larch, birch light green / yellow-green / gold, autumn red / orange / gold, ginkgo, Japanese maple, white blossom, dragon's blood, olive, juniper.
- **New leaf blocks** must behave exactly like vanilla leaves: `distance`, `persistent`, `waterlogged` properties and decay.
- **New wood blocks** need the `axis` property.

### 6.3 Tree placement and swaps

**Loader**
- Read `templates_manifest.json` at startup.
- Group templates by species and size: `small`, `medium`, `big`, `landmark`.
- Keep `origin` and `ground_offset` per template.

**Placement**
- Random rotation (4) and mirroring (2): 8 variants per template.
- Bury `ground_offset` layers, so the trunk base sits at the template's `origin`.
- **Ignore air.** Only listed blocks are placed; never replace existing terrain with air.
- Don't place where the ground under the footprint varies by more than 3 blocks (small), 4 (medium) or 5 (big and landmark).
- Never place inside structure bounding boxes.
- Never overlap another placed tree's trunk. Leaves may merge.
- Never write outside the area a feature may safely write to (no C2ME far-chunk errors). Footprints are at most 31.
- **Size weights per biome**, default small 40%, medium 50%, big 10%. Landmarks are placed separately as rare landmarks (section 2.1), never by the normal tree feature.
- **Trunk height variation:** optionally raise a tree by 0–3 blocks and extend its trunk column(s) downward with the same wood, so one template gives several heights.

**Swaps**
- Applied at placement and cached per species.
- A leaf swap keeps `distance` and `persistent` values.
- A wood swap keeps `axis`.
- A bark slab swap follows the wood swap (for example oak bark slab becomes dark oak bark slab).
- Removing leaves removes every leaf block and leaves the branches.

**Mapping from the species names used in section 3**

| Name in section 3 | Template folder | Swap |
| --- | --- | --- |
| `spruce`, `spruce_medium` | trees/spruce (all sizes / medium) | none |
| `spruce_tall` | trees/spruce/big | none |
| `spruce_small` | trees/spruce/small | none |
| `larch` | trees/spruce | leaves → larch leaves |
| `dwarf_larch` | trees/spruce/small | leaves → larch leaves |
| `japanese_cedar` | trees/japanese_cedar | none |
| `lodgepole_pine` | trees/lodgepole_pine | none |
| `dead_pine` | trees/lodgepole_pine | remove leaves |
| `birch` | trees/birch | none |
| `birch_gold` | trees/birch | leaves → birch gold, and birch yellow-green on about a third of trees |
| `broadleaf_forest` | trees/broadleaf | none |
| `autumn_broadleaf` | trees/broadleaf | wood → dark oak; leaves → one of autumn red / orange / gold per tree |
| `ginkgo` | trees/broadleaf; landmark: trees/ginkgo/landmark | leaves → ginkgo leaves |
| `japanese_maple` | trees/japanese_maple | none |
| `white_blossom` | trees/japanese_maple | wood → cherry; leaves → white blossom leaves |
| `southern_beech` | trees/southern_beech | none |
| `southern_beech_windbent` | trees/southern_beech_windbent | none |
| `olive` | trees/southern_beech | leaves → olive leaves |
| `juniper` | trees/southern_beech | wood → spruce; leaves → juniper leaves |
| `pinyon` | trees/southern_beech | wood → spruce; leaves → spruce leaves |
| `japanese_red_pine` | trees/japanese_red_pine | none |
| `umbrella_acacia` | trees/umbrella_acacia | none |
| `umbrella_acacia_giant` | trees/umbrella_acacia/landmark | none |
| `dead_acacia` | trees/umbrella_acacia | remove leaves |
| `frankincense` | trees/frankincense | none |
| `date_palm` | trees/date_palm | none |
| `coconut_palm` (palms on atoll islets and tropical beaches) | trees/coconut_palm | none |
| `fan_palm` | trees/fan_palm | none |
| `coast_redwood` | trees/coast_redwood (medium, big) | none |
| `coast_redwood_giant` | trees/coast_redwood/landmark | none |
| `dragons_blood` | trees/dragons_blood | none |
| `baobab` | trees/baobab | none |
| `baobab_avenue` | trees/baobab_avenue | none |
| `eucalyptus_white` | trees/eucalyptus_white | none |
| `tropical_jungle` | trees/tropical_jungle | none |
| `mangrove` | trees/mangrove | none |

Swaps are defined in a data file (`data/realterra/config/tree_variants.json`) built from this table, not in code. That way new variants can be added without recompiling.

### 6.4 Rock system

**Marker swap.** Rock templates use only marker blocks. Swap them using the biome's palette from `realterra_rock_types.json`:

| Marker | Becomes |
| --- | --- |
| `minecraft:white_wool` | Main palette block (weighted random pick from the palette's blocks, by noise so neighbouring blocks cluster) |
| `minecraft:light_gray_wool` | Accent: second-most common palette block |
| `minecraft:gray_wool` | Third palette block |
| `minecraft:green_wool` | Moss block in biomes with the `moss_top` or `moss_north` modifier; otherwise the main block |
| `minecraft:smooth_stone_slab` | The palette's slab, keeping `type` |

**Banded palettes** (banded_badlands, banded_beehive): every marker becomes the band block for its world Y. That way bands line up with the surrounding cliffs.

**Modifiers** (`moss_top`, `moss_north`, `snow_cap`, `slab_edges`, `plants`, `water_line`) are applied after the swap. The **sediment skirt is always applied**: biome ground material piles up around the base, so no rock sits on flat ground with a hard edge.

**Rock types not in the ZIP** are generated by the mod:
- `pebble`: single slabs or blocks.
- `scree`: gravel, cobble and small-boulder templates spread at cliff bases.
- `boulder_field`: a cluster of 3–15 small and medium boulder templates.
- `lava_field`: low lumpy noise blobs.
- `dome` and `inselberg`: terrain-level density shapes.
- `iceberg`: noise blobs of the ice palette floating in water.

**Biome rock assignments** come from the `biomes` section of `realterra_rock_types.json`. Values are relative densities. Tune absolute densities per biome against the references.

**Sea stacks** are placed only in water near coasts, with their undercut notch at sea level (Y 63).

### 6.5 Fallen logs, stumps and broken trunks

- **Marker swap:**
  - `minecraft:stripped_oak_wood` becomes the wood of the biome's main tree species, keeping `axis`.
  - `minecraft:cut_red_sandstone_slab` becomes that wood's bark slab.
  - Moss and mushrooms stay as they are.
- **Fallen logs** go in all forest biomes and in the Black Forest windthrow areas. Rotate freely; skip spots on slopes steeper than 2 blocks across the log length.
- **Stumps and broken trunks** go in forests, and densely in the Black Forest windthrow areas.

### 6.6 Commands (operator only)

- `/realterra tree <species> [size] [index]` places a tree (with swaps) in front of the player. Uses the section 3 names, so variants are testable too.
- `/realterra rock <type> <palette> [index]` places a rock with the palette and the modifiers of the current biome.
- `/realterra log <fallen|stump|broken_trunk> <wood> [index]`
- `/realterra gallery <trees|rocks|logs>` builds a gallery in a flat test world: every template in a grid with name signs. Used for the screenshot review.
- `/realterra savetree <species> <size> <name>` saves the region between two selected positions as a template in the right folder, with the trunk base as origin and no 48-block limit.
- `/realterra templates check` lists unresolved block ids, missing folders and manifest problems.

### 6.7 Template report

- Run the gallery for trees, rocks (one palette per row) and logs, and screenshot it.
- Generate a test world and screenshot one forest, one savanna, one desert with rocks, one coast with sea stacks, and the Black Forest windthrow areas.
- List any templates that look broken in-game (floating, cut off, wrong blocks), with their file names. The owner fixes those in the next template round.


---

# Part C — Owner template production contract (retained; Part A clarifications apply)

# RealTerra: Template Generation Spec

**For:** the template generator (trees, fallen logs, stumps, broken trunks, rocks).
**Output:** one ZIP of Minecraft structure files that the RealTerra mod (Fabric, Minecraft 1.21.1) loads directly.

Use this document together with two files:
- `realterra_tree_species.json`: blocks, footprints and heights per tree species.
- `realterra_rock_types.json`: rock shapes, sizes and the palettes the mod applies.

---

## 1. File format

Every template is a **vanilla Minecraft structure file (`.nbt`)**: gzip-compressed NBT, the same format the Structure Block saves.

| Field | Type | Value |
| --- | --- | --- |
| `DataVersion` | Int | `3955` (Minecraft 1.21.1) |
| `size` | List of 3 Int | `[x, y, z]`, the bounding box |
| `palette` | List of Compound | Each entry: `Name` (String, block id) and `Properties` (Compound of String→String; omit or leave empty if the block has none) |
| `blocks` | List of Compound | Each entry: `pos` (List of 3 Int, relative to the box corner), `state` (Int, index into `palette`) |
| `entities` | List | Always empty |

**Rules**
- **Never write air.** Only real blocks go in `blocks`. Positions not listed are left untouched when placed, so templates never carve into terrain or neighbouring trees.
- No block entities, no entities, no structure void blocks.
- Every palette entry must have the correct block state properties (section 3).
- Files must load with vanilla `/place template realterra:<path>`. That's also how they get checked in-game.

**Why not Litematica or WorldEdit files:** `.litematic` and `.schem` need extra mods or a conversion step. `.nbt` is read natively by Minecraft and the mod, and can be tested with `/place template` with no extra tools.

---

## 2. ZIP layout and naming

```
realterra_templates.zip
├── manifest.json
├── data/realterra/structure/
│   ├── trees/<species>/<size>/<species>_<size>_<nn>.nbt
│   ├── logs/fallen/fallen_log_<nn>.nbt
│   ├── logs/stump/stump_<nn>.nbt
│   ├── logs/broken_trunk/broken_trunk_<nn>.nbt
│   └── rocks/<type>/<type>_<nn>.nbt
└── previews/
    ├── trees/<species>_<size>.png     (contact sheet: side + top view of every template in that folder)
    ├── logs/<kind>.png
    └── rocks/<type>.png
```

- `<size>` is `small`, `medium`, `big` or `landmark`.
- `<nn>` is two digits starting at `01`.
- Everything is lowercase with underscores only.
- Example: `data/realterra/structure/trees/spruce/medium/spruce_medium_07.nbt`

### manifest.json

One entry per file:

```json
{
  "generator_version": "1.0",
  "data_version": 3955,
  "templates": [
    {
      "path": "trees/spruce/medium/spruce_medium_07",
      "category": "tree",
      "species": "spruce",
      "size": "medium",
      "footprint": [11, 11],
      "height": 19,
      "origin": [5, 0, 5],
      "ground_offset": 2,
      "seed": 123456
    }
  ]
}
```

| Field | Meaning |
| --- | --- |
| `path` | File path without `data/realterra/structure/` and without `.nbt` |
| `category` | `tree`, `log` or `rock` |
| `species` | Tree species, log kind or rock type |
| `size` | `small`, `medium`, `big` or `landmark` |
| `footprint` | `[x, z]` of the box |
| `height` | `y` of the box |
| `origin` | Position of the trunk base or rock centre, inside the box |
| `ground_offset` | How many layers at the bottom are meant to sit below ground level |
| `seed` | Generator seed, so any template can be regenerated |

---

## 3. Shared build rules

### 3.1 Box and origin

- Footprint is square and odd-sized, never wider than **31**. Height can be anything up to the species maximum.
- The trunk (or rock centre) sits in the exact centre column: `x = (w-1)/2`, `z = (w-1)/2`.
- `y = 0` is the lowest block. Trees and rocks include 1–2 layers below ground (`ground_offset`), which the mod buries.

### 3.2 Allowed shapes

- Only **full blocks and slabs**. No stairs, fences, walls, trapdoors, buttons, carpets (except moss carpet on logs) or other shapes.
- Slabs: set `type` to `bottom` or `top` as needed, and `waterlogged` to `"false"`.

### 3.3 Trees

- **One wood block per tree** for trunk and branches: the species' `_wood` block (bark on all sides), never `_log`.
- Wood blocks set `axis` to `x`, `y` or `z` to match the branch direction.
- **Bark slabs only of the same wood** (`realterra:<wood>_bark_slab`), used for taper, ridges, buttresses and smoothing curves.
- **Leaves are full blocks.** Use the species' main leaf block, plus at most one accent leaf block.
- **Leaf decay:** every leaf must have `persistent: "false"` and a correct `distance` value (1–6) = the shortest 6-direction path to a wood block.
  - If any leaf would be more than 6 away, add hidden wood branches inside the crown until none are.
  - Set `waterlogged: "false"`.
- Exact blocks, footprints and heights per species are in `realterra_tree_species.json`.

### 3.4 Fallen logs, stumps and broken trunks: marker blocks

These are built once with **marker blocks**. The mod swaps them for the right wood at placement, so there are no per-wood-type files.

| Marker block | Meaning |
| --- | --- |
| `minecraft:stripped_oak_wood` (with `axis`) | Wood of the target species |
| `minecraft:cut_red_sandstone_slab` | Bark slab of the target species |
| `minecraft:moss_carpet` | Moss (real block, kept as is) |
| `minecraft:moss_block` | Moss (real block, kept as is) |
| `minecraft:brown_mushroom`, `minecraft:red_mushroom` | Kept as is |

### 3.5 Rocks: marker blocks

Rocks are built **only with marker blocks**. The mod swaps in the biome's palette from `realterra_rock_types.json`.

| Marker block | Meaning |
| --- | --- |
| `minecraft:white_wool` | Main rock block |
| `minecraft:light_gray_wool` | Accent block |
| `minecraft:gray_wool` | Band/strata block (third palette block, or band layer in banded palettes) |
| `minecraft:green_wool` | Moss spot (becomes moss in wet biomes, main rock elsewhere) |
| `minecraft:smooth_stone_slab` (with `type`) | Edge slab (becomes the palette's slab) |

- Do not include the sediment skirt (sand, soil or gravel around the base). The mod adds it.
- Do not include snow, plants or water. The mod adds those as modifiers.

---

## 4. What to generate

### 4.1 Trees

Generate only the species below. All other species in `realterra_tree_species.json` (larch, autumn broadleaf, ginkgo, gold birch, white blossom, olive, juniper, pinyon, dead pine, dead acacia and so on) reuse these templates through leaf or wood swaps in the mod.

| Species folder | Small | Medium | Big | Landmark |
| --- | --- | --- | --- | --- |
| spruce | 8 | 12 | 6 | – |
| broadleaf | 8 | 12 | 6 | – |
| birch | 8 | 12 | 6 | – |
| umbrella_acacia | 8 | 12 | 6 | 2 (giant acacia) |
| tropical_jungle | 8 | 12 | 6 | – |
| lodgepole_pine | 6 | 8 | 4 | – |
| japanese_cedar | 6 | 8 | 4 | – |
| japanese_red_pine | 6 | 8 | 4 | – |
| japanese_maple | 6 | 8 | 4 | – |
| southern_beech | 6 | 8 | 4 | – |
| southern_beech_windbent | 4 | 4 | – | – |
| eucalyptus_white | 6 | 8 | 4 | – |
| date_palm | 6 | 8 | 4 | – |
| coconut_palm | – | 6 | 2 | – |
| fan_palm | 4 | 4 | – | – |
| mangrove | 6 | 8 | 4 | – |
| frankincense | 6 | 8 | 4 | – |
| dragons_blood | 4 | 6 | 4 | – |
| coast_redwood | – | 6 | 4 | 3 (giant, 60–110 tall) |
| baobab | – | 6 | 4 | – |
| baobab_avenue | – | 6 | – | – |
| ginkgo | – | – | – | 2 (ancient ginkgo, broadleaf shape, upright, ginkgo leaves) |

**Total: about 363 tree templates.**

**Variety within a folder:** no two templates in the same folder may be near-identical. Vary these:
- trunk height
- lean and direction
- number and angle of branches
- crown shape (round, lopsided, tall, flat)
- crown density
- gaps in the crown
- position of the accent leaves

The two base designs per size should look clearly different. The variations within each design are smaller changes.

### 4.2 Fallen logs, stumps, broken trunks

| Folder | Count | Variety |
| --- | --- | --- |
| logs/fallen | 10 | Length 4–12, straight and slightly curved, some broken into two pieces with a gap, some with moss carpet on top and mushrooms beside them, 1×1 and some 2×2 thick |
| logs/stump | 6 | Height 1–2 plus bark slab edges, 1×1 to 2×2, some with moss or mushrooms |
| logs/broken_trunk | 6 | Standing trunk 2–6 tall with a jagged broken top (slabs and missing blocks), 1×1 to 2×2 |

Fallen logs lie flat: the wood `axis` is `x` or `z`. Include one layer of wood below ground level (`ground_offset` 1) so they sit in the ground.

### 4.3 Rocks

| Folder | Count | Size range (blocks) | Notes |
| --- | --- | --- | --- |
| rocks/boulder_small | 10 | 2–3 | Lumpy, irregular, never a cube or perfect sphere |
| rocks/boulder_medium | 10 | 3–6 | Flatter top, noise-deformed, some with a crack |
| rocks/boulder_large | 6 | 6–12 | Some split into 2 pieces |
| rocks/erratic | 4 | 8–16 | Big, rounded, smoother |
| rocks/tor | 6 | 5–15 tall | 3–8 rounded boulders stacked, gaps between them |
| rocks/hoodoo | 6 | 4–15 tall | Thin column with a wider cap rock, horizontal bands (gray wool) |
| rocks/balanced_rock | 4 | 4–12 tall | Large boulder on a narrow pedestal |
| rocks/arch | 5 | 8–30 wide | Single span, thick legs, rough underside |
| rocks/sea_stack | 8 | 6–60 tall | Spire and needle shapes, undercut notch about 2 blocks above the bottom (the sea level line), some with flat tops for grass |
| rocks/column_cluster | 6 | 3–20 tall | Upright columns of uneven heights (1×1 and 2×2), some broken and fallen at the base |

Every rock includes 1–3 buried layers (`ground_offset`). Mix all 5 markers so palettes look varied: about 60% white, 20% light gray, 10% gray, 10% green on top surfaces. Use slabs on top edges and around the base.

---

## 5. Block ids

- Tree templates use the real block ids from `realterra_tree_species.json`. Ids starting with `realterra:` must **exactly** match the mod's registry. An unknown id loads as air, and the tree will have missing parts.
- Before generating, get the final list of `realterra:` block ids from the mod repo and replace any id in the species file that differs.
- Logs and rocks use only the vanilla marker blocks above, so they don't depend on mod ids.

---

## 6. Validation (run before zipping)

The generator must re-read every `.nbt` it wrote and check all of the following. Print a summary and list any failures.

1. File is gzip NBT, `DataVersion` = 3955, has `size`, `palette`, `blocks` and an empty `entities`.
2. No air blocks in `blocks`. No positions outside `size`. No duplicate positions.
3. Footprint odd and ≤ 31. Origin is the centre column.
4. Trees: only that species' wood block, its bark slab and at most 2 leaf blocks.
5. Every leaf has `persistent=false` and correct `distance` ≤ 6.
6. Logs and rocks: only the listed marker blocks.
7. File counts per folder match section 4.
8. `manifest.json` lists every file exactly once with correct values.
9. Every folder has a preview contact sheet.

---

## 7. Deliverable

- One ZIP: `realterra_templates.zip`, laid out as in section 2.
- A short `README.txt` inside the ZIP with:
  - generator version
  - date
  - total counts per category
  - the validation summary
