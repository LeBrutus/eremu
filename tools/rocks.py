"""
Rocks per biome (spec Part B 6.4): the biomes section of data/realterra/config/realterra_rock_types.json chooses a
palette, relative densities per rock type and modifiers. Each (biome, type) becomes a realterra:rock feature.
Absolute densities: BASE (rocks per chunk at relative density 1.0) times the biome's relative density.
"""
import json, os

import vanilla

PATH = os.path.join(vanilla.ROOT, 'src/main/resources/data/realterra/config/realterra_rock_types.json')

# rocks per chunk at relative density 1.0 (calibration starting points; tune against the references)
BASE = {
    'pebble': 1.5, 'boulder_small': 0.35, 'boulder_medium': 0.18, 'boulder_large': 0.06, 'erratic': 0.025,
    'boulder_field': 0.03, 'scree': 0.25, 'outcrop': 0.08, 'tor': 0.03, 'hoodoo': 0.08, 'balanced_rock': 0.02,
    'arch': 0.006, 'sea_stack': 0.05, 'column_cluster': 0.06, 'lava_field': 0.06, 'iceberg': 0.08,
}
# terrain-level shapes (density functions, spec 6.4): not features; the shared geology batch (B6) owns them
TERRAIN_LEVEL = {'dome', 'inselberg'}
WATER_ONLY = {'sea_stack', 'iceberg'}

# biomes with round 1 boulders but no entry in the owner's file: the palette by their main boulder rock
ROCK_PALETTE = {
    'stone': 'grey_stone', 'andesite': 'grey_stone', 'cobblestone': 'grey_stone', 'granite': 'granite', 'diorite': 'limestone',
    'calcite': 'limestone', 'tuff': 'volcanic_tuff', 'basalt': 'basalt', 'smooth_basalt': 'basalt', 'blackstone': 'basalt',
    'deepslate': 'dark_slate', 'sandstone': 'sandstone', 'red_sandstone': 'red_sandstone',
}

_data = None


def data():
    global _data
    if _data is None:
        _data = json.load(open(PATH))
    return _data


def entry(b):
    """The rock entry for a biome definition: the owner's, or one derived from round 1 boulders (or None)."""
    bid = b['id']
    e = data()['biomes'].get(bid)
    if e is not None:
        return e, False
    bo = b.get('boulders')
    if not bo:
        return None, False
    main = bo['rock'][0][0].split(':')[1]
    pal = ROCK_PALETTE.get(main, 'red_iron' if 'terracotta' in main else 'grey_stone')
    if b.get('ocean'):
        o = data()['biomes']['oceans']
        return {'palette': pal, 'types': o['types'], 'modifiers': []}, True
    return {'palette': pal, 'types': {'boulder_small': 1.0, 'boulder_medium': 0.5}, 'modifiers': []}, False


def for_biome(b):
    """[(name, configured feature, rocks per chunk, heightmap)] for a biome definition."""
    e, underwater = entry(b)
    if not e:
        return []
    pal = e.get('palette', 'grey_stone')
    if pal not in data()['palettes']:
        pal = 'grey_stone'
    out = []
    for t, rel in e.get('types', {}).items():
        if t in TERRAIN_LEVEL or t not in BASE:
            continue
        conf = {'type': 'realterra:rock', 'config': {'type': t, 'palette': pal, 'modifiers': list(e.get('modifiers', [])),
                                                    'underwater': underwater}}
        hm = 'OCEAN_FLOOR_WG' if t in WATER_ONLY or underwater else 'WORLD_SURFACE_WG'
        out.append((t, conf, BASE[t] * rel, hm))
    return out
