"""Configured and placed features for the surface systems."""


def wsp(entries):
    return {'type': 'minecraft:weighted_state_provider', 'entries': [{'data': {'Name': b}, 'weight': w} for b, w in entries]}


ROCK_GENERIC = [('minecraft:stone', 4), ('minecraft:andesite', 2), ('minecraft:cobblestone', 2), ('minecraft:mossy_cobblestone', 1)]


def boulder(rock, min_size=2, max_size=8, moss=False, min_sink=0.3, max_sink=0.5, flatten=0.75):
    return {'type': 'realterra:boulder', 'config': {'rock': wsp(rock), 'min_size': min_size, 'max_size': max_size,
            'min_sink': min_sink, 'max_sink': max_sink, 'moss': moss, 'flatten': flatten}}


def placed(feature, rarity=None, count=None, extra=(), heightmap='OCEAN_FLOOR_WG'):
    p = []
    if count: p.append({'type': 'minecraft:count', 'count': count})
    if rarity: p.append({'type': 'minecraft:rarity_filter', 'chance': rarity})
    p += [{'type': 'minecraft:in_square'}, {'type': 'minecraft:heightmap', 'heightmap': heightmap}]
    p += list(extra)
    p.append({'type': 'minecraft:biome'})
    # never in a village or other structure (test feedback round 1: villagers buried by boulders and trees)
    p.append({'type': 'realterra:outside_structures', 'margin': 4})
    return {'feature': feature, 'placement': p}


def small_stones(slabs):
    """Single natural-stone slabs resting in grass, very sparse."""
    return {'type': 'minecraft:random_patch', 'config': {'tries': 3, 'xz_spread': 6, 'y_spread': 2, 'feature': {
        'feature': {'type': 'minecraft:simple_block', 'config': {'to_place': wsp(slabs)}},
        'placement': [{'type': 'minecraft:block_predicate_filter', 'predicate': {'type': 'minecraft:all_of', 'predicates': [
            {'type': 'minecraft:matching_blocks', 'blocks': 'minecraft:air'},
            {'type': 'minecraft:matching_blocks', 'offset': [0, -1, 0], 'blocks': 'minecraft:grass_block'}]}}]}}}


def generate(write):
    cf, pf = 'realterra/worldgen/configured_feature/', 'realterra/worldgen/placed_feature/'
    write(cf + 'slab_smoothing.json', {'type': 'realterra:slab_smoothing', 'config': {}})
    write(pf + 'slab_smoothing.json', {'feature': 'realterra:slab_smoothing', 'placement': []})
    write(cf + 'placeholder_boulders.json', boulder(ROCK_GENERIC, 2, 8, moss=True))
    write(pf + 'placeholder_boulders.json', placed('realterra:placeholder_boulders', rarity=5))
    write(cf + 'placeholder_large_rocks.json', boulder([('minecraft:stone', 4), ('minecraft:andesite', 2), ('minecraft:tuff', 1)], 10, 20, flatten=0.6))
    write(pf + 'placeholder_large_rocks.json', placed('realterra:placeholder_large_rocks', rarity=90))
    write(cf + 'placeholder_small_stones.json', small_stones([('minecraft:stone_slab', 3), ('minecraft:andesite_slab', 2), ('minecraft:cobblestone_slab', 1)]))
    write(pf + 'placeholder_small_stones.json', {'feature': 'realterra:placeholder_small_stones', 'placement': [
        {'type': 'minecraft:rarity_filter', 'chance': 4}, {'type': 'minecraft:in_square'},
        {'type': 'minecraft:heightmap', 'heightmap': 'WORLD_SURFACE_WG'}, {'type': 'minecraft:biome'}]})
