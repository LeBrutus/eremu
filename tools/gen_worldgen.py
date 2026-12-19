import os
#!/usr/bin/env python3
"""
Generates the mod's worldgen JSON from vanilla 1.21.1 data plus the tables in tools/.
Run from the repo root:  python3 tools/gen_worldgen.py
Outputs under src/main/resources/data/. Hand-written JSON elsewhere is left alone.
"""
import copy, json, os, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import vanilla, biome_layout, biome_cells, biomes, archetypes, trees
from heights import *

RES = os.path.join(vanilla.ROOT, 'src/main/resources/data')
written = []


def write(path, obj):
    full = os.path.join(RES, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, 'w') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')
    written.append(path)


# ---------------------------------------------------------------- helpers for density JSON
def add(a, b): return {'type': 'minecraft:add', 'argument1': a, 'argument2': b}
def mul(a, b): return {'type': 'minecraft:mul', 'argument1': a, 'argument2': b}
def mn(a, b): return {'type': 'minecraft:min', 'argument1': a, 'argument2': b}
def mx(a, b): return {'type': 'minecraft:max', 'argument1': a, 'argument2': b}
def flat(a): return {'type': 'minecraft:flat_cache', 'argument': a}
def c2d(a): return {'type': 'minecraft:cache_2d', 'argument': a}
def once(a): return {'type': 'minecraft:cache_once', 'argument': a}
def cc(a, tiled=False): return dict({'type': 'realterra:column_cache', 'argument': a}, **({'tiled': True} if tiled else {}))   # per-thread (x, z) cache, any context
def interp(a): return {'type': 'minecraft:interpolated', 'argument': a}
def noise(n, xz=1.0, y=1.0): return {'type': 'minecraft:noise', 'noise': n, 'xz_scale': xz, 'y_scale': y}
def ygrad(y0, y1, v0, v1): return {'type': 'minecraft:y_clamped_gradient', 'from_y': y0, 'to_y': y1, 'from_value': v0, 'to_value': v1}
def choice(inp, lo, hi, a, b): return {'type': 'minecraft:range_choice', 'input': inp, 'min_inclusive': lo, 'max_exclusive': hi, 'when_in_range': a, 'when_out_of_range': b}
def clamp(a, lo, hi): return {'type': 'minecraft:clamp', 'input': a, 'min': lo, 'max': hi}
def square(a): return {'type': 'minecraft:square', 'argument': a}

RT = 'realterra:overworld/'


def warped(noise_id, stretch, warp, aniso=1.0):
    d = {'type': 'realterra:warped_noise', 'noise': noise_id, 'warp_x': 'realterra:warp_x', 'warp_z': 'realterra:warp_z',
         'xz_scale': 0.25, 'warp': warp, 'stretch': stretch}
    if aniso != 1.0:
        d['aniso'] = aniso
    return d


# ---------------------------------------------------------------- dimension type
def dimension_type():
    d = vanilla.data('dimension_type/overworld')
    d.update(min_y=MIN_Y, height=HEIGHT, logical_height=HEIGHT)
    write('minecraft/dimension_type/overworld.json', d)


# ---------------------------------------------------------------- noises
NOISES = {
    # terrain: each one or two octaves lower (wider) than vanilla
    'continentalness': (-12, [1, 0.9, 0.7, 0.5, 0.35, 0.22, 0.14]),   # round 2: continents 10-25 km (Part B 1.1)
    # G4 §2: ocean straits along the zero line of this noise split the land into continents (~16k wavelength)
    'straits': (-12, [1, 0.6, 0.35]),
    'erosion': (-10, [1, 1, 0, 1, 1]),
    'ridge': (-9, [1, 1, 0.5, 0, 0, 0]),
    'spur': (-7, [1, 0.6, 0.3]),
    # climate: spec starting values (vanilla -10 / -8)
    'temperature': (-13, [1.5, 0, 1, 0, 0, 0]),
    'humidity': (-12, [1, 1, 0, 0, 0, 0]),
    'warp_x': (-10, [1, 0.5, 0.25]),
    'warp_z': (-10, [1, 0.5, 0.25]),
    'terrain_detail': (-5, [1, 0.6, 0.3]),
    'cave_mouths': (-7, [1, 0.5]),   # B11: patches (~130 blocks) of hillside where cave entrances may open
    'cliff_streaks': (-4, [1, 1, 0.5]),
    'rock_patches': (-5, [1, 0.6]),   # spec A4.8 gradient patches (8-40 blocks)
    'strata_offset': (-8, [1, 1]),
    'dither': (-4, [1, 1, 0.5]),
    # landform archetypes: sampled at coordinates already divided by the feature size
    'landform_a': (0, [1, 0.5, 0.25]),
    'landform_b': (0, [1, 0.5]),
    # giant cavern layer: sampled at coordinates already divided by the chamber size
    'cavern_a': (0, [1, 0.5, 0.25]),
    'cavern_b': (0, [1, 0.5]),
}


def noises():
    for name, (oct_, amps) in NOISES.items():
        write('realterra/worldgen/noise/%s.json' % name, {'firstOctave': oct_, 'amplitudes': amps})


# ---------------------------------------------------------------- density functions
TERRAIN_WARP, CLIMATE_WARP = 520, 260
# round 2: lowers continentalness so land is ~40% and splits into separate 10-25 km continents (was ~68%, one supercontinent)
CONTINENT_SHIFT = -0.11   # G4 §2: 38.8% land on a 60k map at -0.19; the owner asks for 40-55%
# G4 §2: thin land bridges joined the continents into masses 30-60k across. Continentalness is lowered by up to
# STRAIT_DEPTH where the straits noise is within STRAIT_WIDTH of zero: its zero lines wind across the map and cut
# winding sea channels a few hundred blocks wide between regions 10-25k across (spawn land near 0,0 is raised more)
STRAIT_WIDTH, STRAIT_DEPTH = 0.06, 1.0
# standard deviation of the raw climate noises (measured by the self test's climate spread over 262 km)
CLIMATE_SIGMA = {'temperature': 0.35, 'humidity': 0.22}


def uniform(a, sigma): return {'type': 'realterra:uniform', 'input': a, 'sigma': sigma}


# spec A4.6 erosion filter parameters (calibration starting points: 3 octaves of 64 / 32 / 16-block gullies; the
# finest the 4-block noise cell can show without aliasing)
EROSION_FILTER = {'strength': 0.12, 'octaves': 3, 'cell': 64.0, 'lacunarity': 0.5, 'detail': 0.15,
                  'slope_lo': 0.08, 'slope_hi': 0.45, 'fade_range': 40.0, 'rounding': 0.35}


def density_functions():
    df = {}
    # G4 §2: spawn on land: continentalness raised around the origin (full within 3,000 blocks, gone by 11,000), so the
    # spawn search near 0,0 finds land on every seed
    straits = mul(-STRAIT_DEPTH / STRAIT_WIDTH, mx(0.0, add(STRAIT_WIDTH, mul(-1.0, {'type': 'minecraft:abs', 'argument':
                  warped('realterra:straits', 'terrain', TERRAIN_WARP)}))))
    df['continents'] = flat(cc(add(add(CONTINENT_SHIFT, {'type': 'realterra:origin_land', 'amount': 0.5, 'inner': 3000.0, 'outer': 11000.0}),
                                   add(straits, warped('realterra:continentalness', 'terrain', TERRAIN_WARP)))))
    # G4 §1: mountain belts (low erosion) and their ridge lines stretched along a structural grain: ranges, not cones
    df['erosion'] = flat(cc(warped('realterra:erosion', 'terrain', TERRAIN_WARP, aniso=3.0)))
    df['ridges'] = flat(cc(warped('realterra:ridge', 'terrain', TERRAIN_WARP, aniso=2.5)))
    df['spurs'] = cc(warped('realterra:spur', 'terrain', TERRAIN_WARP / 2))   # 2D-only inputs: no eager flat_cache
    # climate: spread evenly over -1..1 (normal CDF), so equal-width climate bands cover equal areas
    df['temperature'] = c2d(cc(uniform(warped('realterra:temperature', 'climate', CLIMATE_WARP), CLIMATE_SIGMA['temperature'])))
    df['humidity'] = c2d(cc(uniform(warped('realterra:humidity', 'climate', CLIMATE_WARP), CLIMATE_SIGMA['humidity'])))
    th = lambda out: {'type': 'realterra:terrain_height', 'continents': RT + 'continents', 'erosion': RT + 'erosion',
                      'ridges': RT + 'ridges', 'spurs': RT + 'spurs', 'output': out}
    # round 2 islands (Part B 1.10): Socotra, Azores and Aeolian islands and rocky islets raised out of the open ocean
    # (tools: IslandField); RT_NOISLANDS=1 at run time turns them off for A/B checks
    df['raw_height'] = c2d(cc(th('height'), tiled=True))
    df['base_height'] = c2d(cc({'type': 'realterra:islands', 'noise': 'realterra:landform_a', 'input': RT + 'raw_height'}, tiled=True))
    # cell-based biome placement (tools/biome_cells.py): the climate the cells report, for the router's climate slots
    for out in ('temperature', 'humidity'):
        df['cell_' + out] = c2d(cc({'type': 'realterra:biome_cells', 'noise': 'realterra:landform_a', 'height': RT + 'base_height', 'output': out}))
    # round 2 B6 (spec A4.6): analytic slope-aligned gully filter on the base form, before the landforms (rock
    # structure goes on top of erosion); the surface reads ridge and wear from the wired filter (WiredMasks.erosion)
    # G4 §1: relief limited to each biome's envelope (flat / rolling / hilly / mountain), blended over cell borders
    df['relief'] = c2d(cc({'type': 'realterra:relief_envelope', 'noise': 'realterra:landform_a', 'cells': RT + 'base_height',
                           'input': RT + 'base_height', 'raw': RT + 'raw_height', 'base': cc(th('base')), 'inland': cc(th('inland')), 'blend': 350.0}, tiled=True))
    df['eroded'] = c2d(cc({'type': 'realterra:erosion_filter', 'input': RT + 'relief', 'params': EROSION_FILTER}))
    # landform archetypes chained onto the base height; each fades with its own climate mask
    h, pillars = RT + 'eroded', []
    for i, (kind, bs, params, opts) in enumerate(archetypes.INSTANCES):
        name = 'landform/%02d_%s_%s' % (i, kind, bs[0])
        df[name + '_mask'] = c2d(cc(archetypes.mask_json(bs, opts, RT)))   # no flat_cache: it fills eagerly per NoiseChunk
        f = {'type': 'realterra:' + kind, 'mask': RT + name + '_mask', 'noise': 'realterra:landform_a',
             'noise2': 'realterra:landform_b', 'params': {k: float(v) for k, v in params.items()}}
        if kind in archetypes.THREE_D:
            pillars.append(dict(f, input=RT + 'height'))
        else:
            if kind == 'oasis':   # the oasis mask: same shape function and input, returning 1 over the pool
                df[name + '_spots'] = c2d(cc(dict(f, input=h, params=dict(f['params'], mask_out=1.0))))
            df[name] = c2d(cc(dict(f, input=h)))
            h = RT + name
    # round 2 rivers and lakes (spec A5, Part B 1.4-1.5): the drainage network routes over the landform-shaped
    # terrain and carves channels, valleys, canyons and lake basins into it; beaches are shaped after, so river
    # mouths meet the shore
    df['rivers'] = c2d(cc({'type': 'realterra:river_carve', 'noise': 'realterra:landform_a', 'input': h, 'base': RT + 'base_height',
                          'floor': RT + 'eroded'}))
    h = RT + 'rivers'
    # beaches: every coast gets a low flat strip 4-12 blocks wide before the land rises, except the cliff coasts
    df['cliff_coast_mask'] = c2d(cc({'type': 'realterra:cell_mask', 'noise': 'realterra:landform_a', 'height': RT + 'base_height',
                                     'biomes': ['realterra:' + b for b in sorted(biomes.CLIFF_COASTS)], 'fade': 48.0,
                                     'land_lo': -200.0, 'land_hi': -190.0}))
    df['shore'] = c2d(cc({'type': 'realterra:shore_shelf', 'input': h, 'sea': RT + 'base_height', 'mask': RT + 'cliff_coast_mask',
                          'min_width': 5, 'max_width': 12, 'reach': 39, 'rise': 0.3}))
    h = RT + 'shore'
    # B13: terrain landmarks (Part B section 3), about one per million blocks of their biome (tools/landmarks.py)
    df['landmarks'] = c2d(cc({'type': 'realterra:landmarks', 'noise': 'realterra:landform_a', 'input': h, 'base': RT + 'base_height'}))
    h = RT + 'landmarks'
    # stacked landforms (a cone on a high plateau) bend smoothly below the build limit
    df['height_raw'] = c2d(cc({'type': 'realterra:soft_cap', 'input': h, 'knee': float(MAX_Y - 144), 'limit': float(MAX_Y - 34)}, tiled=True))
    archetype_features()
    # spec Part B 6.3: every tree is a template variant (no runtime procedural trees, Part B 0.3)
    # spec A4.8: the gradient of every biome's cliffs, read by the self test (generated, do not edit)
    write('realterra/config/rock_gradients.json', {'_note': 'generated by tools/gen_worldgen.py from tools/gradients.py', 'biomes': biomes.rock_gradients()})
    trees.write_variants(write, json.load(open(os.path.join(RES, 'realterra/config/tree_variants.json')))['variants'])
    df['height'] = flat(RT + 'height_raw')
    df['steepness'] = flat(c2d(cc({'type': 'realterra:slope_of', 'input': RT + 'height_raw', 'step': 4, 'full': 1.5}, tiled=True)))
    df['y'] = ygrad(MIN_Y, MAX_Y, MIN_Y, MAX_Y)
    # positive = solid; 1.0 per DENSITY_SCALE blocks below the base surface
    df['base_density'] = add(mul(RT + 'height', 1.0 / DENSITY_SCALE), mul(RT + 'y', -1.0 / DENSITY_SCALE))
    # 3D pillar fields: solid inside a pillar whatever the height says; applied after the caves (final_density),
    # so cave noise does not riddle the columns
    # B16: 3D landmarks (arches, natural bridge), placed like the 2D landmarks (same input and base), legs down to
    # the final 2D height
    pillars.append({'type': 'realterra:landmark_solids', 'noise': 'realterra:landform_a', 'input': RT + 'shore',
                    'base': RT + 'base_height', 'height': RT + 'height'})
    df['pillars'] = None
    for p in pillars:
        df['pillars'] = p if df['pillars'] is None else mx(df['pillars'], p)
    if df['pillars'] is None: del df['pillars']
    df['depth'] = add(mul(RT + 'height', 1.0 / 128), mul(RT + 'y', -1.0 / 128))
    # 3D detail: low everywhere, strong on steep ground -> overhangs and cliff texture in the shape itself
    df['detail'] = mul(noise('realterra:terrain_detail', 1.0, 0.35), add(0.05, mul(0.6, RT + 'steepness')))
    df['sloped'] = once(add(RT + 'base_density', RT + 'detail'))

    # giant cavern layer (spec "Caves"): chambers between Y -400 and -150, opening under each Great Blue Hole shaft
    hole = archetypes.mask_ids(['great_blue_hole'], 'blue_hole')
    df['caverns'] = {'type': 'realterra:giant_caverns', 'height': RT + 'height', 'hole_mask': hole[0] if hole else 0.0,
                     'noise': 'realterra:cavern_a', 'noise2': 'realterra:cavern_b', 'params': {'min_y': -400.0, 'max_y': -150.0}}

    # caves: vanilla shapes, stretched over the new depth
    sp = vanilla.data('worldgen/density_function/overworld/caves/spaghetti_2d')
    sp_s = json.dumps(sp).replace('"from_y": -64', '"from_y": %d' % MIN_Y).replace('"to_y": 320', '"to_y": %d' % MAX_Y)
    df['caves/spaghetti_2d'] = json.loads(sp_s)
    nd = json.dumps(vanilla.data('worldgen/density_function/overworld/caves/noodle'))
    nd = nd.replace('"min_inclusive": -60.0', '"min_inclusive": %.1f' % (MIN_Y + 4)).replace('"max_exclusive": 321.0', '"max_exclusive": 420.0')
    df['caves/noodle'] = json.loads(nd)

    for k, v in df.items():
        write('realterra/worldgen/density_function/overworld/%s.json' % k, v)


def archetype_features():
    """Masks for biomes whose archetype is a feature only (basalt columns), then the placed archetype features."""
    P, C = 'realterra/worldgen/placed_feature/landform/', 'realterra/worldgen/configured_feature/landform/'
    gate = lambda biomes, kind, mn: {'type': 'realterra:landform_mask', 'min': mn, 'masks': archetypes.mask_ids(biomes, kind)}
    # round 2: river and lake water of the river network (once per chunk, every Overworld biome, LAKES step)
    write('realterra/worldgen/configured_feature/river_water.json', {'type': 'realterra:river_water', 'config': {}})
    write('realterra/worldgen/placed_feature/river_water.json', {'feature': 'realterra:river_water', 'placement': []})
    bs, kind = archetypes.FEATURES['terrace_paddies']
    write(C + 'terrace_paddies.json', {'type': 'realterra:terrace_paddies', 'config': {}})
    write(P + 'terrace_paddies.json', {'feature': 'realterra:landform/terrace_paddies', 'placement': [gate(bs, kind, 0.6)]})
    # interdune lagoons (Maranhao): water and white sand only, after terrain
    lag = archetypes.mask_ids(archetypes.FEATURES['dune_lagoons'][0], 'dunes')
    write(C + 'dune_lagoons.json', {'type': 'realterra:dune_lagoons', 'config': {'mask': lag[0], 'min_mask': 0.3, 'step': 4, 'min_depth': 1,
                                                                             'bed': 'realterra:white_sand',
                                                                             # G4c: water table 4.5-6.5 blocks above the sea, below the interdune plain (sea + 6): water only in the hollows
                                                                             'water_table': 5.5, 'water_table_amp': 1.0,
                                                                             'sea_gap': 32, 'max_size': 150}})
    write(P + 'dune_lagoons.json', {'feature': 'realterra:landform/dune_lagoons', 'placement': []})
    # desert oases (Saharan Erg landmark): the same pool filler on the oasis basins, sand bed
    oas = [m[:-len('_mask')] + '_spots' for m in archetypes.mask_ids(archetypes.FEATURES['oasis_pools'][0], 'oasis')]
    write(C + 'oasis_pools.json', {'type': 'realterra:dune_lagoons', 'config': {'mask': oas[0], 'min_mask': 0.3, 'step': 4, 'min_depth': 1,
                                                                            'bed': 'minecraft:sand'}})
    write(P + 'oasis_pools.json', {'feature': 'realterra:landform/oasis_pools', 'placement': []})
    # basalt columns: own masks (South Iceland Coast also has a pillar mask, Takachiho a gorge mask; either works)
    bs, _ = archetypes.FEATURES['basalt_columns']
    write(C + 'basalt_columns.json', {'type': 'realterra:basalt_columns', 'config': {'min_radius': 2, 'max_radius': 6, 'max_height': 9}})
    near = lambda dx, dz: {'type': 'minecraft:solid', 'offset': [dx, 4, dz]}
    write(P + 'basalt_columns.json', {'feature': 'realterra:landform/basalt_columns', 'placement': [
        {'type': 'minecraft:count', 'count': 4}, {'type': 'minecraft:in_square'},
        {'type': 'minecraft:heightmap', 'heightmap': 'OCEAN_FLOOR_WG'}, gate(bs, None, 0.5),
        # on beaches (sand or gravel underfoot near sea level) or at the foot of a cliff
        {'type': 'minecraft:block_predicate_filter', 'predicate': {'type': 'minecraft:any_of', 'predicates': [
            {'type': 'minecraft:matching_blocks', 'offset': [0, -1, 0], 'blocks': ['minecraft:sand', 'minecraft:gravel', 'realterra:black_sand']},
            near(3, 0), near(-3, 0), near(0, 3), near(0, -3)]}}]})


SEAL_DEPTH = 12   # blocks of rock kept over noise caves (Part B 1.3)
ENTRANCE_STEEPNESS = 0.5   # cave entrances only on slopes steeper than this (hillsides)
MOUTH_THRESHOLD = float(os.environ.get('RT_MOUTHS', '0.25'))   # B11: ... and only where the cave_mouths noise is above this


# Round-1 final density without the cave seal; `RT_NOSEAL=1 python3 tools/gen_worldgen.py` builds it for A/B checks.
def _old_final():
    V = 'minecraft:overworld/caves/'
    sloped = RT + 'sloped'
    cheese = add(mul(4.0, square(noise('minecraft:cave_layer', 1.0, 8.0))),
                 add(clamp(add(0.27, noise('minecraft:cave_cheese', 1.0, 0.5)), -1.0, 1.0),
                     clamp(add(1.5, mul(-0.64, sloped)), 0.0, 0.5)))
    underground = mx(mn(mn(cheese, V + 'entrances'), add(RT + 'caves/spaghetti_2d', V + 'spaghetti_roughness_function')),
                     choice(V + 'pillars', -1000000.0, 0.03, -1000000.0, V + 'pillars'))
    caves = choice(sloped, -1000000.0, 1.5625, mn(sloped, mul(5.0, V + 'entrances')), underground)
    shaped = choice(RT + 'base_density', -1000000.0, -1.5, RT + 'base_density', caves)
    shaped = mn(shaped, RT + 'caverns')
    if archetypes.INSTANCES and any(k in archetypes.THREE_D for k, *_ in archetypes.INSTANCES):
        shaped = mx(shaped, RT + 'pillars')
    faded = add(0.1171875, mul(ygrad(MIN_Y, MIN_Y + 24, 0.0, 1.0),
                               add(-0.1171875, add(-0.078125, mul(ygrad(MAX_Y - 24, MAX_Y - 8, 1.0, 0.0), add(0.078125, shaped))))))
    return mn({'type': 'minecraft:squeeze', 'argument': mul(0.64, interp({'type': 'minecraft:blend_density', 'argument': faded}))},
              RT + 'caves/noodle')


def final_density():
    V = 'minecraft:overworld/caves/'
    sloped = RT + 'sloped'
    cheese = add(mul(4.0, square(noise('minecraft:cave_layer', 1.0, 8.0))),
                 add(clamp(add(0.27, noise('minecraft:cave_cheese', 1.0, 0.5)), -1.0, 1.0),
                     clamp(add(1.5, mul(-0.64, sloped)), 0.0, 0.5)))
    underground = mx(mn(mn(cheese, V + 'entrances'), add(RT + 'caves/spaghetti_2d', V + 'spaghetti_roughness_function')),
                     choice(V + 'pillars', -1000000.0, 0.03, -1000000.0, V + 'pillars'))
    caves = choice(sloped, -1000000.0, 1.5625, mn(sloped, mul(5.0, V + 'entrances')), underground)
    # Round 2 (Part B 1.3): a protected envelope under the surface. Positive (solid) above
    #   y_top = height - SEAL_DEPTH - 36 * steepness
    # i.e. 12 blocks under flat ground and up to 48 under steep ground, where a cliff face is only a few blocks away
    # sideways. min(sloped, env) never fills air above the terrain. Entrances stay open on hillsides only
    # (steepness above 0.4), never on flat ground; noodles and the giant caverns are sealed the same way (the
    # caverns 60 blocks deeper).
    env = lambda depth: add(mul(0.25, RT + 'y'), mul(-0.25, add(RT + 'height', add(mul(-36.0, RT + 'steepness'), -float(depth)))))
    near_surface = choice(sloped, -1000000.0, 1.5625, -1000000.0, env(SEAL_DEPTH))
    # B11 (seed 777 gate): in steep biomes (Bungle Bungle domes, tower bays, canyon walls) every hillside was open, so
    # those biomes had several times vanilla's cave openings. Entrances now open only in sparse 2D patches of hillside.
    mouths = flat(c2d(noise('realterra:cave_mouths', 1.0, 0.0)))
    hillside = choice(RT + 'steepness', ENTRANCE_STEEPNESS, 1000.0, near_surface, env(SEAL_DEPTH))
    seal = {'type': 'minecraft:cache_once', 'argument': choice(mouths, MOUTH_THRESHOLD, 1000.0, hillside, env(SEAL_DEPTH))}
    # deep inside the sealed envelope the cave noises cannot matter: skip them
    if os.environ.get('RT_NOSEAL'): return _old_final()
    caves = choice(seal, 0.5, 1000000.0, mn(sloped, seal), mx(caves, mn(sloped, seal)))
    # well above the surface: skip all cave noise
    shaped = choice(RT + 'base_density', -1000000.0, -1.5, RT + 'base_density', caves)
    cav_env = {'type': 'minecraft:cache_once', 'argument': env(SEAL_DEPTH + 60)}
    shaped = choice(cav_env, 0.5, 1000000.0, shaped, mn(shaped, mx(RT + 'caverns', cav_env)))
    if archetypes.INSTANCES and any(k in archetypes.THREE_D for k, *_ in archetypes.INSTANCES):
        shaped = mx(shaped, RT + 'pillars')
    faded = add(0.1171875, mul(ygrad(MIN_Y, MIN_Y + 24, 0.0, 1.0),
                               add(-0.1171875, add(-0.078125, mul(ygrad(MAX_Y - 24, MAX_Y - 8, 1.0, 0.0), add(0.078125, shaped))))))
    return mn({'type': 'minecraft:squeeze', 'argument': mul(0.64, interp({'type': 'minecraft:blend_density', 'argument': faded}))},
              choice(env(SEAL_DEPTH), 0.5, 1000000.0, 1000000.0, mx(RT + 'caves/noodle', env(SEAL_DEPTH))))


# ---------------------------------------------------------------- surface rule
from surface import *
import features


def placeholder_cliffs():
    """Phase 2 test painting on the vanilla placeholder biomes; replaced per biome from Phase 3."""
    generic = palette([('minecraft:stone', 5), ('minecraft:andesite', 2), ('minecraft:tuff', 1), ('minecraft:cobblestone', 1)])
    mountain = strata([('minecraft:stone', 7), ('minecraft:andesite', 3), ('minecraft:stone', 4), ('minecraft:tuff', 2),
                       ('minecraft:diorite', 2), ('minecraft:stone', 5), ('minecraft:granite', 2)], amplitude=14.0)
    wet = ['minecraft:dark_forest', 'minecraft:jungle', 'minecraft:sparse_jungle', 'minecraft:old_growth_spruce_taiga', 'minecraft:taiga']
    mountains = ['minecraft:stony_peaks', 'minecraft:jagged_peaks', 'minecraft:frozen_peaks', 'minecraft:snowy_slopes', 'minecraft:grove', 'minecraft:meadow']
    skip = ['minecraft:badlands', 'minecraft:wooded_badlands', 'minecraft:desert']
    return cond(NOT(biome(*skip)), seq(
        cond(biome(*wet), seq(*cliff_rules(generic, wet=True))),
        cond(biome(*mountains), seq(*cliff_rules(mountain))),
        seq(*cliff_rules(generic))))


def surface_rule():
    s = vanilla.data('worldgen/noise_settings/overworld')['surface_rule']
    txt = json.dumps(s)
    txt = txt.replace('"false_at_and_above": {"above_bottom": 5}, "random_name": "minecraft:bedrock_floor"',
                      '"false_at_and_above": {"above_bottom": 4}, "random_name": "minecraft:bedrock_floor"')
    txt = txt.replace('"false_at_and_above": {"absolute": 8}, "random_name": "minecraft:deepslate", "true_at_and_below": {"absolute": 0}',
                      '"false_at_and_above": {"absolute": %d}, "random_name": "minecraft:deepslate", "true_at_and_below": {"absolute": %d}' % (DEEPSLATE_TOP, DEEPSLATE_BOTTOM))
    assert '"absolute": %d}, "random_name": "minecraft:deepslate"' % DEEPSLATE_TOP in txt
    s = json.loads(txt)
    # deep sea floor (below Y 0): deepslate, tuff and basalt, never plain stone
    deep_floor = cond(floor(), cond(NOT(y_above(0)), cond(NOT(water()), seq(
        cond(nthresh('minecraft:calcite', -0.0125, 0.0125), block('minecraft:tuff')),
        cond(nthresh('minecraft:gravel', 0.35, 1.0e6), block('minecraft:tuff')),
        cond(nthresh('minecraft:gravel', -1.0e6, -0.45), block('minecraft:basalt', {'axis': 'y'})),
        block('minecraft:deepslate', {'axis': 'y'})))))
    # built biomes first (their own sea floors included), then the generic deep floor, then placeholders and vanilla
    # The biome rules sit behind one cheap gate (realterra:surface_gate) so deep stone skips all of them.
    s['sequence'].insert(1, cond({'type': 'realterra:surface_gate', 'depth': 8}, seq(*biomes.surface_rules())))
    n = 1
    s['sequence'].insert(1 + n, deep_floor)
    # Fallback cliffs for vanilla surface biomes (none generate now). Gated: its biome test would otherwise look the
    # biome up for every stone block of the 1536-block column, a fifth of all surface time.
    s['sequence'].insert(2 + n, cond({'type': 'minecraft:above_preliminary_surface'}, placeholder_cliffs()))
    return s


def noise_settings():
    v = vanilla.data('worldgen/noise_settings/overworld')
    r = v['noise_router']
    router = {
        'barrier': r['barrier'], 'fluid_level_floodedness': r['fluid_level_floodedness'],
        'fluid_level_spread': r['fluid_level_spread'], 'lava': r['lava'],
        'temperature': RT + 'cell_temperature', 'vegetation': RT + 'cell_humidity',
        'continents': RT + 'continents', 'erosion': RT + 'erosion', 'depth': RT + 'depth', 'ridges': RT + 'ridges',
        'initial_density_without_jaggedness': add(0.27, RT + 'base_density'),
        'final_density': final_density(),
        'vein_toggle': r['vein_toggle'], 'vein_ridged': r['vein_ridged'], 'vein_gap': r['vein_gap'],
    }
    ns = {
        'sea_level': SEA_LEVEL, 'disable_mob_generation': False, 'aquifers_enabled': True, 'ore_veins_enabled': True,
        'legacy_random_source': False, 'default_block': {'Name': 'minecraft:stone'},
        'default_fluid': {'Name': 'minecraft:water', 'Properties': {'level': '0'}},
        'noise': {'min_y': MIN_Y, 'height': HEIGHT, 'size_horizontal': 1, 'size_vertical': 2},
        'noise_router': router, 'spawn_target': v['spawn_target'], 'surface_rule': surface_rule(),
    }
    write('realterra/worldgen/noise_settings/overworld.json', ns)


# ---------------------------------------------------------------- biome source / world presets
def rng(r): return r if isinstance(r, (int, float)) else [r[0], r[1]]


def box_minus(a, b, dims='THCEW'):
    """Parts of slot a outside slot b (both dicts of (lo, hi) ranges), as a list of slots."""
    if any(a[k][1] <= b[k][0] or b[k][1] <= a[k][0] for k in dims):
        return [a]
    out, rest = [], dict(a)
    for k in dims:
        lo, hi = rest[k]
        if lo < b[k][0]: out.append(dict(rest, **{k: (lo, b[k][0])}))
        if b[k][1] < hi: out.append(dict(rest, **{k: (b[k][1], hi)}))
        rest[k] = (max(lo, b[k][0]), min(hi, b[k][1]))
    return out


def resolved_layout():
    """Surface slots listed later win where they overlap earlier ones (vanilla's R-tree picks arbitrarily among
    zero-distance ties, which would hide rare overlays), so each earlier slot loses the parts later slots claim."""
    slots = biome_layout.layout()
    out, claimed = [], []
    for sl in reversed(slots):
        if sl['depth'] is not None:
            out.append(sl); continue
        parts = [sl]
        for c in claimed:
            parts = [q for p in parts for q in box_minus(p, c)]
        out += [p for p in parts if all(p[k][1] - p[k][0] > 1e-6 for k in 'THCEW')]
        claimed.append(sl)
    return list(reversed(out))


def biome_source():
    """realterra:cells (CellBiomeSource): surface biomes from the cell layout of tools/biome_cells.py, vanilla cave
    biomes deep down; wrapped in realterra:sub_biomes for the small sub-biomes."""
    import json, os
    cfg = biome_cells.config(biome_defs_all())
    import rivers
    with open(os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/realterra_rivers.json'), 'w') as f:
        json.dump(rivers.config(), f, indent=1)
    import landmarks
    with open(os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/realterra_landmarks.json'), 'w') as f:
        json.dump(landmarks.config(), f, indent=1)
    with open(os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/realterra_cells.json'), 'w') as f:
        json.dump(cfg, f, indent=1)
    src = {'type': 'realterra:cells', 'biomes': [e['id'] for e in cfg['biomes']], 'dither': 24,
           'deep_dark': 'minecraft:deep_dark', 'dripstone_caves': 'minecraft:dripstone_caves', 'lush_caves': 'minecraft:lush_caves'}
    # sub-biomes: the cave biome of the giant cavern layer; the pools of the geyser basin and the brine pools; the
    # lagoons inside the Maldivian atolls
    return {'type': 'realterra:sub_biomes', 'parent': src, 'rules': [
        {'kind': 'layer', 'biome': 'realterra:son_doong_caverns', 'min_y': -400, 'max_y': -150, 'min_depth': 50},
        {'kind': 'pools', 'pools': 'hot_springs', 'host': 'realterra:rocky_mountain_geyser_basin', 'biome': 'realterra:rocky_mountain_hot_spring'},
        {'kind': 'pools', 'pools': 'brine_pools', 'host': 'realterra:gulf_of_mexico_brine_pools', 'biome': 'realterra:gulf_of_mexico_brine_pool'},
        {'kind': 'shallow', 'host': 'realterra:maldivian_atolls', 'biome': 'realterra:maldivian_atoll_lagoon', 'min_surface': 40}]
        + river_rules(cfg) + drowned_rules()}


# G4: land biomes whose ground ends up under the sea (cells are picked on the coarse base height) take their band's
# shallow sea biome there: Menabe was 96% under water, Sahel 54%, Patagonian steppe 63%. Biomes whose water is part of
# the design keep it.
DROWNED_SEA = {'polar': 'polar_ocean', 'cold': 'monterey_kelp_forest', 'temperate': 'monterey_kelp_forest',
               'arid': 'coral_triangle_shallows', 'tropical': 'coral_triangle_shallows'}
DROWNED_KEEP = {'norwegian_fjords', 'fiordland', 'ha_long_bay', 'phang_nga_bay', 'maranhao_dunes', 'antarctic_ice_shelf'}


def drowned_rules():
    from biome_defs import BIOMES
    out = []
    for band, sea in DROWNED_SEA.items():
        hosts = sorted('realterra:' + k for k, v in BIOMES.items() if v.get('band') == band and not v.get('ocean')
                       and not v.get('cave') and k not in DROWNED_KEEP and not k.startswith('river'))
        if hosts: out.append({'kind': 'drowned', 'host': hosts, 'biome': 'realterra:' + sea, 'min_surface': 60})
    return out


def river_rules(cfg):
    """Round 2: the river biome of each bank group over the network's rivers and lakes, in the land biomes of that group."""
    import rivers
    groups = {}
    for e in cfg['biomes']:
        if e.get('ocean'): continue
        st = rivers.config()['biomes'].get(e['id'], rivers.config()['defaults'])
        groups.setdefault(st['banks'], []).append(e['id'])
    return [{'kind': 'river', 'host': groups[g], 'biome': 'realterra:river_' + g} for g in sorted(groups)]


def biome_defs_all():
    import biome_defs
    return biome_defs.BIOMES


def world_presets():
    src = biome_source()
    for name in ('normal', 'large_biomes', 'amplified'):
        p = vanilla.data('worldgen/world_preset/' + name)
        p['dimensions']['minecraft:overworld']['generator'] = {'type': 'minecraft:noise', 'biome_source': src, 'settings': 'realterra:overworld'}
        write('minecraft/worldgen/world_preset/%s.json' % name, p)


# ---------------------------------------------------------------- ores
OVERWORLD_ORES = ['ore_andesite_lower', 'ore_andesite_upper', 'ore_diorite_lower', 'ore_diorite_upper', 'ore_granite_lower',
                  'ore_granite_upper', 'ore_tuff', 'ore_clay', 'ore_coal_lower', 'ore_coal_upper', 'ore_copper', 'ore_copper_large',
                  'ore_diamond', 'ore_diamond_buried', 'ore_diamond_large', 'ore_diamond_medium', 'ore_dirt', 'ore_emerald',
                  'ore_gold', 'ore_gold_extra', 'ore_gold_lower', 'ore_gravel', 'ore_infested', 'ore_iron_middle', 'ore_iron_small',
                  'ore_iron_upper', 'ore_lapis', 'ore_lapis_buried', 'ore_redstone', 'ore_redstone_lower']
V_MIN, V_TOP = -64, 320


def anchor_vanilla(a):
    if 'absolute' in a: return a['absolute']
    if 'above_bottom' in a: return V_MIN + a['above_bottom']
    return V_TOP - 1 - a['below_top']


def remap_anchor(a):
    if 'below_top' in a: return a, MAX_Y - 1 - a['below_top']
    y = map_vanilla_y(anchor_vanilla(a))
    return {'absolute': y}, y


def ores():
    for name in OVERWORLD_ORES:
        pf = vanilla.data('worldgen/placed_feature/' + name)
        ratio = 1.0
        for p in pf['placement']:
            if p['type'] == 'minecraft:height_range':
                h = p['height']
                v0, v1 = anchor_vanilla(h['min_inclusive']), anchor_vanilla(h['max_inclusive'])
                h['min_inclusive'], n0 = remap_anchor(h['min_inclusive'])
                h['max_inclusive'], n1 = remap_anchor(h['max_inclusive'])
                old = max(1, min(v1, V_TOP - 1) - max(v0, V_MIN))
                new = max(1, min(n1, MAX_Y - 1) - max(n0, MIN_Y))
                ratio = min(8.0, new / old)
        for p in pf['placement']:
            if p['type'] == 'minecraft:count':
                c = p['count']
                if isinstance(c, int):
                    p["count"] = min(256, max(1, round(c * ratio)))
                else:
                    c['min_inclusive'] = round(c['min_inclusive'] * ratio)
                    c['max_inclusive'] = max(1, round(c['max_inclusive'] * ratio))
            elif p['type'] == 'minecraft:rarity_filter':
                p['chance'] = max(1, round(p['chance'] / ratio))
        write('minecraft/worldgen/placed_feature/%s.json' % name, pf)


def carvers():
    for name, prob in (('cave', 0.3), ('cave_extra_underground', 0.2), ('canyon', 0.02)):
        c = vanilla.data('worldgen/configured_carver/' + name)
        c['config']['probability'] = prob
        write('minecraft/worldgen/configured_carver/%s.json' % name, c)


if __name__ == '__main__':
    dimension_type(); noises(); features.generate(write); biomes.generate(write); density_functions(); noise_settings(); world_presets(); ores(); carvers()
    print('wrote %d files' % len(written))
