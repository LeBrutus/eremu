"""Generators for built biomes: biome JSON, surface rules, features, tags."""
import collections
import vanilla, features
from surface import *
from biome_defs import BIOMES

STEPS = 11
VEGETAL, LAKES, LOCAL = 9, 1, 2


def vanilla_feature_rank():
    """Per step: rank of every vanilla placed feature in an order consistent with all vanilla biomes (topological)."""
    ranks = []
    lists = [vanilla.data('worldgen/biome/' + b)['features'] for b in vanilla.names('worldgen/biome')]
    for step in range(STEPS):
        edges = collections.defaultdict(set)
        nodes = set()
        for fl in lists:
            if step >= len(fl): continue
            seq_ = fl[step]
            nodes.update(seq_)
            for a, b in zip(seq_, seq_[1:]): edges[a].add(b)
        indeg = {n: 0 for n in nodes}
        for a in edges:
            for b in edges[a]: indeg[b] += 1
        order, ready = [], sorted(n for n in nodes if indeg[n] == 0)
        while ready:
            n = ready.pop(0)
            order.append(n)
            for b in sorted(edges[n]):
                indeg[b] -= 1
                if indeg[b] == 0: ready.append(b)
            ready.sort()
        assert len(order) == len(nodes), 'vanilla feature cycle?'
        ranks.append({f: i for i, f in enumerate(order)})
    return ranks


_RANKS = None


def sort_step(step, feats):
    global _RANKS
    if _RANKS is None: _RANKS = vanilla_feature_rank()
    r = _RANKS[step]
    van = sorted((f for f in feats if f in r), key=lambda f: r[f])
    own = sorted(f for f in feats if f not in r)
    seen, out = set(), []
    for f in van + own:
        if f not in seen: seen.add(f); out.append(f)
    return out


# ------------------------------------------------------------------------------------------- features
def biome_features(b, write):
    """Writes the biome's own configured/placed features; returns {step: [placed ids]}."""
    cf, pf, bid = 'realterra/worldgen/configured_feature/', 'realterra/worldgen/placed_feature/', b['id']
    out = collections.defaultdict(list)
    bo = b.get('boulders')
    if bo:
        write(cf + bid + '/boulders.json', features.boulder(bo['rock'], bo.get('min_size', 2), bo.get('max_size', 8), moss=bo.get('moss', False)))
        write(pf + bid + '/boulders.json', features.placed('realterra:%s/boulders' % bid, rarity=bo['rarity']))
        out[LOCAL].append('realterra:%s/boulders' % bid)
        if b.get('large_rocks'):
            write(cf + bid + '/large_rocks.json', features.boulder(bo['rock'], 10, 20, flatten=0.6))
            write(pf + bid + '/large_rocks.json', features.placed('realterra:%s/large_rocks' % bid, rarity=b['large_rocks']))
            out[LOCAL].append('realterra:%s/large_rocks' % bid)
    if b.get('small_stones'):
        out[VEGETAL].append('realterra:small_stones_%d' % b['small_stones'])
    lk = b.get('lakes')
    if lk:
        write(cf + bid + '/lake.json', {'type': 'minecraft:lake', 'config': {
            'fluid': {'type': 'minecraft:simple_state_provider', 'state': {'Name': 'minecraft:water', 'Properties': {'level': '0'}}},
            'barrier': {'type': 'minecraft:simple_state_provider', 'state': {'Name': lk['barrier']}}}})
        write(pf + bid + '/lake.json', {'feature': 'realterra:%s/lake' % bid, 'placement': [
            {'type': 'minecraft:rarity_filter', 'chance': lk['rarity']},  # no in_square: LakeFeature's ice pass reads biomes 31 blocks out

            {'type': 'minecraft:heightmap', 'heightmap': 'WORLD_SURFACE_WG'}, {'type': 'minecraft:biome'}]})
        out[LAKES].append('realterra:%s/lake' % bid)
    return out


def shared_features(write):
    for rarity in sorted({b.get('small_stones') for b in BIOMES.values() if b.get('small_stones')}):
        write('realterra/worldgen/placed_feature/small_stones_%d.json' % rarity, {'feature': 'realterra:placeholder_small_stones', 'placement': [
            {'type': 'minecraft:rarity_filter', 'chance': rarity}, {'type': 'minecraft:in_square'},
            {'type': 'minecraft:heightmap', 'heightmap': 'WORLD_SURFACE_WG'}, {'type': 'minecraft:biome'}]})
    # Lone acacias of the East African plains: about one tree per three chunks (vanilla savanna is denser).
    write('realterra/worldgen/placed_feature/sparse_acacia.json', features.placed('minecraft:acacia', rarity=3, extra=[
        {'type': 'minecraft:surface_water_depth_filter', 'max_water_depth': 0},
        {'type': 'minecraft:block_predicate_filter', 'predicate': {'type': 'minecraft:would_survive',
                                                                  'state': {'Name': 'minecraft:acacia_sapling', 'Properties': {'stage': '0'}}}}]))


# ------------------------------------------------------------------------------------------- biome JSON
REMOVE = {'minecraft:spring_water', 'minecraft:spring_lava',  # Streams Reflowing owns surface water; waterfalls are ours
          'minecraft:desert_well', 'minecraft:fossil_upper', 'minecraft:fossil_lower'}  # crafted / non-whitelisted blocks


def biome_json(b, write):
    base = vanilla.data('worldgen/biome/' + b['base'])
    feats = [list(s) for s in base['features']]
    feats[VEGETAL] = [f for f in feats[VEGETAL] if f == 'minecraft:glow_lichen' or f.startswith('minecraft:brown_mushroom') or f.startswith('minecraft:red_mushroom')]
    feats[VEGETAL] += b.get('veg', [])
    for step, fl in biome_features(b, write).items():
        feats[step] += fl
    feats = [sort_step(i, [f for f in fl if f not in REMOVE]) for i, fl in enumerate(feats)]
    effects = {'sky_color': b['sky'], 'fog_color': b['fog'], 'water_color': b['water'], 'water_fog_color': b['water_fog'],
               'mood_sound': base['effects'].get('mood_sound', {'block_search_extent': 8, 'offset': 2.0, 'sound': 'minecraft:ambient.cave', 'tick_delay': 6000})}
    if 'grass' in b: effects['grass_color'] = b['grass']
    if 'foliage' in b: effects['foliage_color'] = b['foliage']
    for k in ('music', 'ambient_sound', 'additions_sound', 'particle'):
        if k in base['effects']: effects[k] = base['effects'][k]
    j = {'has_precipitation': b['precipitation'], 'temperature': b['temperature'], 'downfall': b['downfall'], 'effects': effects,
         'spawners': base['spawners'], 'spawn_costs': base.get('spawn_costs', {}), 'carvers': base['carvers'], 'features': feats}
    write('realterra/worldgen/biome/%s.json' % b['id'], j)


# ------------------------------------------------------------------------------------------- surface rules
def dithered(ids, radius=40):
    return {'type': 'realterra:dithered_biome', 'biome_is': ids, 'radius': radius}


def ground_rules(g):
    top = block(g['top'])
    patches = [cond(nthresh(n, lo, hi), block(blk)) for n, lo, hi, blk in g.get('patches', [])]
    top_rule = seq(*(patches + [top])) if patches else top
    above_water = top_rule
    underwater = block(g['underwater']) if g.get('underwater') else top_rule
    top_depth = g.get('top_depth', 1)
    return cond({'type': 'minecraft:above_preliminary_surface'}, seq(
        cond(floor(top_depth - 1, False), seq(cond(water(-1, 0), above_water), underwater)),
        cond(floor(0, True), block(g['under']))))


def biome_surface_rule(b):
    c = b.get('cliff', {})
    rock = strata(c['strata'], amplitude=c.get('amplitude', 10.0)) if 'strata' in c else palette(c['palette'])
    rules = cliff_rules(rock, wet=c.get('wet', False), scree=c.get('scree', True), slope_min=c.get('slope', CLIFF_SLOPE))
    return cond(dithered(['realterra:' + b['id']], b.get('dither', 40)), seq(*(rules + [ground_rules(b['ground'])])))


def surface_rules():
    return [biome_surface_rule(b) for b in BIOMES.values()]


# ------------------------------------------------------------------------------------------- tags
def tags(write):
    t = collections.defaultdict(list)
    for b in BIOMES.values():
        for tag in b.get('tags', []):
            t[tag].append('realterra:' + b['id'])
        if 'minecraft:is_overworld' not in b.get('tags', []): t['minecraft:is_overworld'].append('realterra:' + b['id'])
    for tag, ids in sorted(t.items()):
        ns, path = tag.split(':')
        write('%s/tags/worldgen/biome/%s.json' % (ns, path), {'replace': False, 'values': sorted(set(ids))})
    return t


def generate(write):
    shared_features(write)
    for b in BIOMES.values():
        biome_json(b, write)
    return tags(write)
