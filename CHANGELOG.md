# Changelog

## 0.1.1

Fix round G4 (the owner's review of gallery G5). Create a new world: terrain from 0.1.0 does not match.

**Relief and layout**
- Every biome has a relief envelope (flat, rolling, hilly, mountain), so tundra, plains and deserts are no longer
  covered in random mountains; mountains form ranges with foothills.
- Land is 40-55% of the world and splits into continents 10-20k blocks across along winding sea straits (one
  supercontinent before). Spawn is always on land; no seams along ocean cell borders.

**Surfaces and faces**
- Snow layers, slab smoothing and contour smoothing remove one-block stair steps; soil depth follows slope.
- Rock faces show horizontal beds instead of vertical stripes; towers have necks, shoulders and ledges and stand
  only in their own biomes.
- Dunes have curved, broken crests with slip faces; star dunes in the Saharan erg; Maranhao's freshwater lagoons
  lie in the hollows between crests.

**Biome identity**
- Alabaster coast: a grassy chalk plateau 55 blocks above the sea with chalk cliffs (it was flooded).
- Takachiho: the gorge cuts a raised plateau, ~60 blocks deep with basalt-lined walls.
- Rice terraces: curved paddies with bunds along the contours (no chunk grid).
- Fjord troughs taper out instead of ending in an underwater wall; Menabe is red; tundra ponds; no boulders on
  South Iceland's black beach; juniper no longer looks like dragon's blood; Guilin is green.

**Trees and water**
- Trees appear only in the biomes listed for their species (new tree gate).
- No standing water walls: still water with air beside it becomes bank material (new water gate: 0 faces).
- Lakes have bays and points instead of round shapes; fewer lakes strung along rivers like beads.
- River courses always bend; no straight segments.

**Speed**
- Chunky pregeneration at 91% of the previous build's speed (the taller relief means more blocks to fill);
  filling the area around a player after a long teleport is faster than before.

Known open items (the full gallery with before/after images and A9 scores follows in a docs update): the Mid-Atlantic Ridge has no central rift; on seed 20261206 one continent along the map edge is
49k blocks long.

## 0.1.0

First test build (rounds 1 and 2, gallery rounds G1-G3).
