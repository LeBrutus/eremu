"""Generators for built biomes: biome JSON, surface rules, features, tags."""
import gradients
import collections
import vanilla, features, rocks
import trees as trees_mod
B = 'minecraft:'
from surface import *
from biome_defs import BIOMES

STEPS = 11
VEGETAL, LAKES, LOCAL, FLUID = 9, 1, 2, 8

# Altitude zones (spec): montane, alpine and nival start Y per band; trees thin out through the montane zone and stop
# at the alpine line. Base values are the temperate band; cold bands shift down, tropical up.
ZONE_BASE = (220, 420, 600)
ZONE_SHIFT = {'polar': -260, 'cold': -120, 'temperate': 0, 'arid': 40, 'tropical': 80}


def zones(b):
    sh = ZONE_SHIFT[b.get('band', 'temperate')]
    return tuple(z + sh for z in ZONE_BASE)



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


LATE = {'realterra:bamboo_grove'}


def sort_step(step, feats):
    global _RANKS
    if _RANKS is None: _RANKS = vanilla_feature_rank()
    r = _RANKS[step]
    van = sorted((f for f in feats if f in r), key=lambda f: r[f])
    own = sorted(f for f in feats if f not in r)
    # Part B 1.8: fallen leaves go down first, on bare ground, before any grass or flowers (their feature ids are per
    # biome, so moving them ahead of shared features cannot create a feature-order cycle)
    first = [f for f in own if '/plant_' in f and '_fallen_' in f]
    own = [f for f in own if f not in first]
    # B9: features that fill the space left between trees (bamboo stands) run after the trees, so they grow around
    # trunks and crowns instead of cutting through templates (each is used by one biome only: no order cycle)
    late = [f for f in own if f in LATE]
    own = [f for f in own if f not in LATE]
    seen, out = set(), []
    for f in first + van + own + late:
        if f not in seen: seen.add(f); out.append(f)
    return out


# ------------------------------------------------------------------------------------------- features
def biome_features(b, write):
    """Writes the biome's own configured/placed features; returns {step: [placed ids]}."""
    cf, pf, bid = 'realterra/worldgen/configured_feature/', 'realterra/worldgen/placed_feature/', b['id']
    out = collections.defaultdict(list)
    # spec Part B 6.4: rocks come from the standard rock system (realterra_rock_types.json); biomes only choose
    for name, conf, d, hm in rocks.for_biome(b):
        write(cf + bid + '/rock_%s.json' % name, conf)
        cnt, rar = per_chunk(d)
        write(pf + bid + '/rock_%s.json' % name, features.placed('realterra:%s/rock_%s' % (bid, name), rarity=rar, count=cnt, heightmap=hm))
        out[LOCAL].append('realterra:%s/rock_%s' % (bid, name))
    if b.get('small_stones'):
        out[VEGETAL].append('realterra:small_stones_%d' % b['small_stones'])
    mont, alp, niv = zones(b)
    # trees: (species, trees per chunk[, options]); options: clump (noise min), water (max water depth), min_y
    for t in b.get('trees', []):
        sp, d = t[0], t[1]
        o = t[2] if len(t) > 2 else {}
        feat = 'realterra:tree_variant/' + trees_mod.variant(sp)
        extra = [{'type': 'minecraft:surface_water_depth_filter', 'max_water_depth': o.get('water', 0)},
                 {'type': 'realterra:altitude', 'min_y': o.get('min_y', SEA + 1), 'full_below': mont, 'none_above': alp}]
        if 'clump' in o:
            extra.insert(0, clump(o['clump'], o.get('scale', 96), o.get('salt', len(sp)), o.get('clump_max')))
        extra[:0] = zones_of(o)
        if 'near_water' in o:
            extra.append(near_water(o['near_water']))
        cnt, rar = per_chunk(d)
        key = sp + ('_' + o['tag'] if 'tag' in o else '')      # tag: a second entry of the same species (B7 zones)
        write(pf + bid + '/tree_%s.json' % key, features.placed(feat, rarity=rar, count=cnt, extra=extra))
        out[VEGETAL].append('realterra:%s/tree_%s' % (bid, key))
    # spec Part B 2.1: landmark trees, about one per 1000 x 1000 blocks, from the landmark templates
    lm = trees_mod.LANDMARKS.get(bid)
    if lm:
        write(cf + bid + '/landmark_tree.json', trees_mod.variant_configured(lm, landmark=True))
        write(pf + bid + '/landmark_tree.json', features.placed('realterra:%s/landmark_tree' % bid, rarity=3900, heightmap='WORLD_SURFACE_WG'))
        out[VEGETAL].insert(0, 'realterra:%s/landmark_tree' % bid)
    # plants: (block, patches per chunk, tries per patch[, options]); options: clump, scale, on ('air' or 'water')
    for i, pl in enumerate(b.get('plants', [])):
        blk, d, tries = pl[0], pl[1], pl[2]
        o = pl[3] if len(pl) > 3 else {}
        name = 'plant_%d_%s' % (i, blk.split(':')[1])
        write(cf + bid + '/' + name + '.json', plant_patch(blk, tries, o.get('spread', 7), o.get('on', 'air'), o.get('states')))
        extra = [{'type': 'realterra:altitude', 'min_y': o.get('min_y', -2048), 'full_below': alp, 'none_above': niv}]
        if 'clump' in o:
            extra.insert(0, clump(o['clump'], o.get('scale', 64), o.get('salt', i * 7 + 3), o.get('clump_max')))
        extra[:0] = zones_of(o)
        if 'near_water' in o:
            extra.append(near_water(o['near_water']))
        cnt, rar = per_chunk(d)
        write(pf + bid + '/' + name + '.json', features.placed('realterra:%s/%s' % (bid, name), rarity=rar, count=cnt, extra=extra,
                                                            heightmap='OCEAN_FLOOR_WG' if o.get('on') == 'water' else 'WORLD_SURFACE_WG'))
        out[VEGETAL].append('realterra:%s/%s' % (bid, name))
    fl = b.get('fallen_logs')
    if fl:
        # spec Part B 6.5: fallen logs, stumps and broken trunks from the templates, in the wood of the biome's main tree
        wood = fl[0].rsplit('_log', 1)[0]
        fo = fl[2] if len(fl) > 2 else {}      # options: zones (B7 windthrow clearings), count (logs per chunk there)
        for kind, rarity in (('fallen', fl[1]), ('stump', fl[1]), ('broken_trunk', fl[1] * 2)):
            write(cf + bid + '/log_%s.json' % kind, {'type': 'realterra:log_template', 'config': {'kind': kind, 'wood': wood, 'max_slope': 2}})
            write(pf + bid + '/log_%s.json' % kind, features.placed('realterra:%s/log_%s' % (bid, kind), rarity=rarity, count=fo.get('count'),
                                                                 heightmap='WORLD_SURFACE_WG', extra=zones_of(fo) + [
                                                                     {'type': 'realterra:altitude', 'min_y': SEA + 1, 'full_below': mont, 'none_above': alp}]))
            out[VEGETAL].append('realterra:%s/log_%s' % (bid, kind))
    wf = b.get('waterfalls')
    if wf:
        cnt, rar = per_chunk(wf)
        write(pf + bid + '/waterfall.json', features.placed('realterra:waterfall', rarity=rar, count=cnt, heightmap='WORLD_SURFACE_WG'))
        out[FLUID].append('realterra:%s/waterfall' % bid)
    # Phase 6 ocean features
    ar = b.get('arches')
    if ar:
        write(cf + bid + '/rock_arch.json', {'type': 'realterra:rock_arch', 'config': {'rock': weighted(ar['rock'])}})
        write(pf + bid + '/rock_arch.json', features.placed('realterra:%s/rock_arch' % bid, rarity=ar['rarity'], heightmap='OCEAN_FLOOR_WG'))
        out[LOCAL].append('realterra:%s/rock_arch' % bid)
    gl = b.get('glow')
    if gl:
        write(cf + bid + '/glow_life.json', {'type': 'realterra:glow_life', 'config': {
            'floor': weighted(gl['floor']), 'wall': weighted(gl['wall']), 'tries': gl['tries'], 'wall_chance': gl['wall_chance'], 'max_y': gl['max_y']}})
        cnt, rar = per_chunk(1.0 / gl['rarity'])
        write(pf + bid + '/glow_life.json', features.placed('realterra:%s/glow_life' % bid, rarity=rar, count=cnt, heightmap='OCEAN_FLOOR_WG'))
        out[VEGETAL].append('realterra:%s/glow_life' % bid)
    sg = b.get('sargassum')
    if sg:
        # once per chunk: the feature covers the chunk's own columns
        write(cf + bid + '/sargassum.json', {'type': 'realterra:sargassum', 'config': dict(block='realterra:sargassum', **sg)})
        write(pf + bid + '/sargassum.json', {'feature': 'realterra:%s/sargassum' % bid, 'placement': [
            {'type': 'minecraft:heightmap', 'heightmap': 'WORLD_SURFACE_WG'}, {'type': 'minecraft:biome'}]})
        out[VEGETAL].append('realterra:%s/sargassum' % bid)
    for i, gk in enumerate(b.get('giant_kelp', [])):
        cfg = {'kelp': gk.get('kelp', 'minecraft:kelp'), 'to_surface': gk.get('to_surface', 0.75), 'min_height': gk.get('min_height', 12)}
        if 'max_floor' in gk: cfg['max_floor'] = gk['max_floor']
        write(cf + bid + '/giant_kelp_%d.json' % i, {'type': 'realterra:giant_kelp', 'config': cfg})
        write(pf + bid + '/giant_kelp_%d.json' % i, features.placed('realterra:%s/giant_kelp_%d' % (bid, i), rarity=gk.get('rarity'),
                                                                 count=gk.get('count'), heightmap='OCEAN_FLOOR_WG'))
        out[VEGETAL].append('realterra:%s/giant_kelp_%d' % (bid, i))
    for step, pid in b.get('extra_features', []):
        out[step].append(pid)
    lk = b.get('lakes')
    if lk:
        write(cf + bid + '/lake.json', {'type': 'minecraft:lake', 'config': {
            'fluid': {'type': 'minecraft:simple_state_provider', 'state': {'Name': 'minecraft:water', 'Properties': {'level': '0'}}},
            'barrier': {'type': 'minecraft:simple_state_provider', 'state': {'Name': lk['barrier']}}}})
        write(pf + bid + '/lake.json', {'feature': 'realterra:%s/lake' % bid, 'placement': [
            {'type': 'minecraft:rarity_filter', 'chance': lk['rarity']},  # no in_square: LakeFeature's ice pass reads biomes 31 blocks out

            {'type': 'minecraft:heightmap', 'heightmap': 'WORLD_SURFACE_WG'}, {'type': 'minecraft:biome'},
            {'type': 'realterra:outside_structures', 'margin': 16}]})
        out[LAKES].append('realterra:%s/lake' % bid)
    return out


SEA = 63


def per_chunk(d):
    """(count, rarity) for a density in features per chunk."""
    if d >= 1: return int(round(d)), None
    return None, max(2, int(round(1 / d)))


def weighted(entries):
    if len(entries) == 1:
        return {'type': 'minecraft:simple_state_provider', 'state': {'Name': entries[0][0]}}
    return {'type': 'minecraft:weighted_state_provider', 'entries': [{'data': {'Name': e[0]}, 'weight': e[1]} for e in entries]}


def clump(lo, scale, salt, hi=None):
    f = {'type': 'realterra:noise_mask', 'noise': 'realterra:ground_cover', 'scale': float(scale), 'salt': float(salt), 'min': float(lo)}
    if hi is not None:
        f['max'] = float(hi)
    return f


# Round 2 B7: named forest zones (large noise patches) shared by a biome's trees, plants and logs, so clearings and
# leaf-colour patches line up: option 'zones': [(zone name, inside)], each zone (min, max, scale, salt) of the
# ground_cover noise; inside=False places outside the zone.
ZONES = {
    'clearing': (-1e9, -0.3, 110, 501),     # Black Forest: windthrow and meadow clearings, 40-100 blocks across
    'windthrow': (0.0, 1e9, 150, 502),      # which clearings are windthrow (the rest are flower meadows)
    'gold': (-1e9, -0.05, 220, 503),        # Karelia: early-autumn gold birch patches
}


def zones_of(o):
    out = []
    for name, inside in o.get('zones', []):
        lo, hi, scale, salt = ZONES[name]
        if inside:
            out.append(clump(lo, scale, salt, hi if hi < 1e8 else None))
        elif lo < -1e8:
            out.append(clump(hi, scale, salt))
        else:
            out.append(clump(-1e9, scale, salt, lo))
    return out


def near_water(r):
    """Placement filter: water within about r blocks, level with the ground or 1-2 below it (riverside strips)."""
    preds = []
    for d in sorted({2, max(2, r // 2), r}):
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (1, -1), (-1, 1), (-1, -1)):
            s = d if dx == 0 or dz == 0 else max(1, round(d * 0.7071))
            for dy in (-1, -2):
                preds.append({'type': 'minecraft:matching_fluids', 'offset': [dx * s, dy, dz * s], 'fluids': 'minecraft:water'})
    return {'type': 'minecraft:block_predicate_filter', 'predicate': {'type': 'minecraft:any_of', 'predicates': preds}}


def plant_patch(blk, tries, spread, on, states=None):
    """Noise-free random patch of one plant; double plants place both halves (simple_block does)."""
    provider = {'type': 'minecraft:simple_state_provider', 'state': {'Name': blk}} if not states else \
        {'type': 'minecraft:weighted_state_provider', 'entries': [{'data': {'Name': blk, 'Properties': p}, 'weight': w} for p, w in states]}
    here = {'type': 'minecraft:matching_blocks', 'blocks': 'minecraft:air'} if on == 'air' else \
        {'type': 'minecraft:matching_fluids', 'fluids': 'minecraft:water'}
    return {'type': 'minecraft:random_patch', 'config': {'tries': tries, 'xz_spread': spread, 'y_spread': 3, 'feature': {
        'feature': {'type': 'minecraft:simple_block', 'config': {'to_place': provider}},
        'placement': [{'type': 'minecraft:block_predicate_filter', 'predicate': {'type': 'minecraft:all_of', 'predicates': [
            here, {'type': 'minecraft:would_survive', 'state': {'Name': blk}}]}}]}}}


def shared_features(write):
    # clumped ground cover: one world-seeded noise, sampled per plant with its own scale and offset
    write('realterra/worldgen/noise/ground_cover.json', {'firstOctave': 0, 'amplitudes': [1.0, 0.6, 0.3]})
    cf, pf = 'realterra/worldgen/configured_feature/', 'realterra/worldgen/placed_feature/'
    write(cf + 'waterfall.json', {'type': 'realterra:waterfall', 'config': {'min_drop': 12, 'reach': 6}})
    write(cf + 'hot_spring.json', {'type': 'realterra:hot_spring', 'config': {}})
    write(pf + 'hot_spring.json', {'feature': 'realterra:hot_spring', 'placement': []})
    write(cf + 'bamboo_grove.json', {'type': 'realterra:bamboo_grove', 'config': {}})
    write(pf + 'bamboo_grove.json', {'feature': 'realterra:bamboo_grove', 'placement': [{'type': 'minecraft:biome'}]})
    write(cf + 'travertine_pools.json', {'type': 'realterra:travertine_pools', 'config': {}})
    write(pf + 'travertine_pools.json', {'feature': 'realterra:travertine_pools', 'placement': [
        {'type': 'minecraft:rarity_filter', 'chance': 2}, {'type': 'minecraft:heightmap', 'heightmap': 'WORLD_SURFACE_WG'},
        {'type': 'realterra:altitude', 'min_y': SEA + 2, 'full_below': 420, 'none_above': 421}, {'type': 'minecraft:biome'},
        {'type': 'realterra:outside_structures', 'margin': 12}]})
    ocean_shared(write)
    for rarity in sorted({b.get('small_stones') for b in BIOMES.values() if b.get('small_stones')}):
        write('realterra/worldgen/placed_feature/small_stones_%d.json' % rarity, {'feature': 'realterra:placeholder_small_stones', 'placement': [
            {'type': 'minecraft:rarity_filter', 'chance': rarity}, {'type': 'minecraft:in_square'},
            {'type': 'minecraft:heightmap', 'heightmap': 'WORLD_SURFACE_WG'}, {'type': 'minecraft:biome'}]})
    # Lone acacias of the East African plains: about one tree per three chunks (vanilla savanna is denser).
    write('realterra/worldgen/placed_feature/sparse_acacia.json', features.placed('minecraft:acacia', rarity=3, extra=[
        {'type': 'minecraft:surface_water_depth_filter', 'max_water_depth': 0},
        {'type': 'minecraft:block_predicate_filter', 'predicate': {'type': 'minecraft:would_survive',
                                                                  'state': {'Name': 'minecraft:acacia_sapling', 'Properties': {'stage': '0'}}}}]))


def ocean_shared(write):
    cf, pf = 'realterra/worldgen/configured_feature/', 'realterra/worldgen/placed_feature/'
    floor = lambda extra=(): [{'type': 'minecraft:in_square'}, {'type': 'minecraft:heightmap', 'heightmap': 'OCEAN_FLOOR_WG'}] + list(extra) + [{'type': 'minecraft:biome'}]
    alt = lambda lo: {'type': 'realterra:altitude', 'min_y': lo, 'full_below': 2048, 'none_above': 2049}
    below = lambda hi: {'type': 'minecraft:block_predicate_filter', 'predicate': {'type': 'minecraft:not', 'predicate': {
        'type': 'minecraft:matching_blocks', 'offset': [0, hi, 0], 'blocks': 'minecraft:water'}}}
    # denser coral on the Great Barrier Reef
    write(pf + 'dense_reef.json', {'feature': 'minecraft:warm_ocean_vegetation', 'placement': [{'type': 'minecraft:count', 'count': 6}] + floor()})
    # coral and kelp on seamount summits only
    write(pf + 'summit_coral.json', {'feature': 'minecraft:warm_ocean_vegetation', 'placement': [{'type': 'minecraft:count', 'count': 4}] + floor([alt(-15)])})
    write(pf + 'summit_kelp.json', {'feature': 'minecraft:kelp', 'placement': [{'type': 'minecraft:count', 'count': 10}] + floor([alt(-70)])})
    # kelp at the shallower edges of the polar ocean
    write(pf + 'edge_kelp.json', {'feature': 'minecraft:kelp', 'placement': [{'type': 'minecraft:count', 'count': 8}] + floor([alt(-90)])})
    write(cf + 'vent.json', {'type': 'realterra:vent', 'config': {}})
    write(pf + 'vent.json', {'feature': 'realterra:vent', 'placement': [{'type': 'minecraft:rarity_filter', 'chance': 3}] + floor()})
    write(cf + 'brine_pool.json', {'type': 'realterra:brine_pool', 'config': {}})
    write(pf + 'brine_pool.json', {'feature': 'realterra:brine_pool', 'placement': []})
    write(cf + 'pack_ice.json', {'type': 'realterra:pack_ice', 'config': {}})
    write(cf + 'ice_shelf_body.json', {'type': 'realterra:ice_shelf_body', 'config': {}})
    write(pf + 'ice_shelf_body.json', {'feature': 'realterra:ice_shelf_body', 'placement': []})
    write(pf + 'pack_ice.json', {'feature': 'realterra:pack_ice', 'placement': []})
    write(cf + 'shaft_stalactites.json', {'type': 'realterra:shaft_stalactites', 'config': {}})
    write(pf + 'shaft_stalactites.json', {'feature': 'realterra:shaft_stalactites', 'placement': [
        {'type': 'minecraft:count', 'count': 48}, {'type': 'minecraft:in_square'},
        {'type': 'minecraft:height_range', 'height': {'type': 'minecraft:uniform', 'min_inclusive': {'absolute': -300}, 'max_inclusive': {'absolute': -50}}},
        {'type': 'minecraft:biome'}]})
    # giant cavern layer: hanging and standing spikes, and small dripstone on floors and roofs
    write(cf + 'cavern_spikes.json', {'type': 'realterra:cavern_spikes', 'config': {}})
    write(pf + 'cavern_spikes.json', {'feature': 'realterra:cavern_spikes', 'placement': [
        {'type': 'minecraft:count', 'count': 10}, {'type': 'minecraft:in_square'},
        {'type': 'minecraft:height_range', 'height': {'type': 'minecraft:uniform', 'min_inclusive': {'absolute': -390}, 'max_inclusive': {'absolute': -160}}},
        {'type': 'minecraft:biome'}]})
    write(pf + 'cavern_pointed_dripstone.json', {'feature': 'minecraft:pointed_dripstone', 'placement': [
        {'type': 'minecraft:count', 'count': {'type': 'minecraft:uniform', 'min_inclusive': 96, 'max_inclusive': 160}}, {'type': 'minecraft:in_square'},
        {'type': 'minecraft:height_range', 'height': {'type': 'minecraft:uniform', 'min_inclusive': {'absolute': -400}, 'max_inclusive': {'absolute': -150}}},
        {'type': 'minecraft:count', 'count': {'type': 'minecraft:uniform', 'min_inclusive': 1, 'max_inclusive': 5}},
        {'type': 'minecraft:random_offset', 'xz_spread': {'type': 'minecraft:clamped_normal', 'mean': 0.0, 'deviation': 3.0, 'min_inclusive': -10, 'max_inclusive': 10},
         'y_spread': {'type': 'minecraft:clamped_normal', 'mean': 0.0, 'deviation': 0.6, 'min_inclusive': -2, 'max_inclusive': 2}},
        {'type': 'minecraft:biome'}]})


# ------------------------------------------------------------------------------------------- biome JSON
REMOVE = {'minecraft:spring_water', 'minecraft:spring_lava',  # Streams Reflowing owns surface water; waterfalls are ours
          'minecraft:lake_lava_surface',  # no lava pools lying about on real-world landscapes (underground ones stay)
          'minecraft:desert_well', 'minecraft:fossil_upper', 'minecraft:fossil_lower'}  # crafted / non-whitelisted blocks


def biome_json(b, write):
    base = vanilla.data('worldgen/biome/' + b['base'])
    feats = [list(s) for s in base['features']]
    feats[VEGETAL] = [f for f in feats[VEGETAL] if f == 'minecraft:glow_lichen' or f.startswith('minecraft:brown_mushroom') or f.startswith('minecraft:red_mushroom')]
    feats[VEGETAL] += b.get('veg', [])
    for step, fl in biome_features(b, write).items():
        feats[step] += fl
    drop = REMOVE | set(b.get('remove', ()))
    feats = [sort_step(i, [f for f in fl if f not in drop]) for i, fl in enumerate(feats)]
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


# Alpine ground: grass, moss and scree, no trees. Dry bands get coarse dirt instead of grass. Nival: snow, ice, rock.
ALPINE = dict(top=B + 'grass_block', patches=[('minecraft:surface', 0.25, 0.55, B + 'gravel'), ('minecraft:surface', -0.55, -0.3, B + 'moss_block'),
                                              ('minecraft:surface', 0.55, 1e6, B + 'stone')], under=B + 'dirt', underwater=B + 'gravel')
ALPINE_DRY = dict(top=B + 'coarse_dirt', patches=[('minecraft:surface', 0.2, 0.55, B + 'gravel'), ('minecraft:surface', 0.55, 1e6, B + 'stone')],
                  under=B + 'coarse_dirt', underwater=B + 'gravel')
NIVAL = dict(top=B + 'snow_block', patches=[('minecraft:surface', 0.45, 0.7, B + 'packed_ice'), ('minecraft:surface', 0.7, 1e6, B + 'stone')],
             under=B + 'snow_block', underwater=B + 'packed_ice')


def altitude_rules(b):
    """Zone rules above the biome's own ground (cliffs stay rock): nival, alpine, and rock patches in the montane zone."""
    if b.get('ocean'): return []
    mont, alp, niv = zones(b)
    dry = b.get('band') == 'arid' or b['ground']['top'] not in (B + 'grass_block', B + 'podzol', B + 'moss_block')
    rock = b.get('montane_rock', B + 'stone')
    # Part B 1.2: no snow in deserts; arid peaks stay bare rock and gravel above the alpine line
    # spec A4.7: the nival line by aspect and in three coverage steps (realterra:snow_line); arid peaks keep the plain line
    niv_c = y_above(niv, 2) if b.get('band') == 'arid' else {'type': 'realterra:snow_line', 'y': int(niv), 'noise': 'realterra:rock_patches'}
    rules = [cond(niv_c, ground_rules(ALPINE_DRY if b.get('band') == 'arid' else NIVAL)),
             cond(y_above(alp, 2), ground_rules(ALPINE_DRY if dry else ALPINE))]
    if not b.get('no_montane_rock'):
        rules.append(cond(y_above(mont, 2), ground_rules(dict(b['ground'], patches=[('minecraft:surface', 0.45, 1e6, rock)] + b['ground'].get('patches', [])))))
    return rules


# Coasts with intended cliffs instead of beaches (round 1): their own y-based beach rule only, if any.
CLIFF_COASTS = {'norwegian_fjords', 'fiordland', 'ha_long_bay', 'phang_nga_bay', 'antarctic_ice_shelf', 'alabaster_coast'}
SANDS = {B + 'sand', B + 'red_sand', 'realterra:white_sand', 'realterra:black_sand'}


def shore_block(b):
    """The beach of a land biome: its own beach block, else its sand, else gravel in cold lands and sand elsewhere."""
    g = b['ground']
    if g.get('beach'): return g['beach']
    if g['top'] in SANDS: return g['top']
    return B + 'gravel' if b.get('band') in ('polar', 'cold') else B + 'sand'


def beach_rules(b):
    """Beaches. Land biomes: every shore gets a beach 4-12 blocks wide (realterra:shore), of the biome's own sand
    (black next to South Iceland, white next to Socotra and Maranhao), except the cliff coasts. Ocean biomes and
    the cliff coasts keep the old rule: their beach block on ground near sea level (atoll islands, bay shores)."""
    g = b['ground']
    if b.get('ocean') or b['id'] in CLIFF_COASTS:
        if 'beach' not in g: return []
        return [cond(NOT(y_above(SEA + g.get('beach_height', 3), 1)), ground_rules(dict(g, top=g['beach'], patches=[], under=g.get('beach_under', g['beach']))))]
    sand = shore_block(b)
    return [cond({'type': 'realterra:shore', 'min_width': 4, 'max_width': 12, 'above': max(3, g.get('beach_height', 3)), 'below': 4},
                 ground_rules(dict(g, top=sand, patches=[], under=g.get('beach_under', sand), underwater=sand)))]


def biome_surface_rule(b):
    c = b.get('cliff', {})
    # spec A4.8: exposed rock as an index into an ordered (light to dark) gradient driven by a smooth field
    rock = strata(c['strata'], amplitude=c.get('amplitude', 10.0)) if 'strata' in c else gradients.rule(c['palette'])
    rules = cliff_rules(rock, wet=c.get('wet', False), scree=c.get('scree', True), slope_min=c.get('slope', CLIFF_SLOPE))
    # G4c (owner review §3.1): dunes are sand on every slope, slip faces included; no rock, calcite or talus on them
    if c.get('dune'): rules = []
    # B7: the owner's dome / inselberg hills (realterra:rock_hills) are bare rock where they rise 4+ blocks
    import archetypes
    if any(k == 'rock_hills' and b['id'] in bs for k, bs, *_ in archetypes.INSTANCES):
        rules.insert(0, cond({'type': 'realterra:rock_hill', 'min': 4.0}, cond(near_surface(3), cond(floor(), rock))))
    # G3: lavaka gullies are bare red earth, their sediment fans coarse red ground
    if any(k == 'lavaka' and b['id'] in bs for k, bs, *_ in archetypes.INSTANCES):
        red = seq(cond(nthresh('minecraft:surface', 0.25, 1e6), block(B + 'orange_terracotta')),
                  cond(nthresh('minecraft:surface', -1e6, -0.45), block(B + 'terracotta')), block(B + 'red_terracotta'))
        rules.insert(0, cond({'type': 'realterra:lavaka', 'fan': True}, cond(near_surface(1), cond(floor(),
                     seq(cond(nthresh('minecraft:surface', 0.0, 1e6), block(B + 'red_sand')), block(B + 'coarse_dirt'))))))
        rules.insert(0, cond({'type': 'realterra:lavaka'}, cond(near_surface(4), red)))
    # B13: rock landmarks (granite towers, domes, spires, stacks, tors) are bare rock where they rise 3+ blocks
    import landmarks
    if 'realterra:' + b['id'] in landmarks.rock_biomes():
        rules.insert(0, cond({'type': 'realterra:landmark_rock', 'min': 3.0}, cond(near_surface(3), cond(floor(), rock))))
    rules += altitude_rules(b) + beach_rules(b)
    return cond(dithered(['realterra:' + b['id']] + b.get('surface_also', []), b.get('dither', 40)), seq(*(rules + [ground_rules(b['ground'])])))


def surface_rules():
    return [biome_surface_rule(b) for b in BIOMES.values() if not b.get('cave')]


def rock_gradients():
    """Biome -> its cliff gradient (light first), for the self test's step-skip check (spec A9). Strata biomes: none."""
    out = {}
    for b in BIOMES.values():
        c = b.get('cliff', {})
        if 'palette' in c and not b.get('cave'): out['realterra:' + b['id']] = gradients.gradient(c['palette'])[0]
    return out


# ------------------------------------------------------------------------------------------- tags
# Tags this mod owns outright. Vanilla puts ocean monuments in every #is_deep_ocean biome; here deep floors are 150 to
# 480 blocks below the monument, which would stand on prismarine pillars that tall, so monuments go only where the
# floor is near vanilla depth (Monterey Kelp Forest, floor -40..20).
REPLACE_TAGS = {'minecraft:has_structure/ocean_monument'}


def tags(write):
    t = collections.defaultdict(list)
    for b in BIOMES.values():
        for tag in b.get('tags', []):
            t[tag].append('realterra:' + b['id'])
        if 'minecraft:is_overworld' not in b.get('tags', []): t['minecraft:is_overworld'].append('realterra:' + b['id'])
    for tag, ids in sorted(t.items()):
        ns, path = tag.split(':')
        write('%s/tags/worldgen/biome/%s.json' % (ns, path), {'replace': tag in REPLACE_TAGS, 'values': sorted(set(ids))})
    return t


def tag_table():
    """docs/biome_tags.md: every biome and its tags in one table (spec "Compatibility": one mapping to review)."""
    rows = ['# Biome tags', '', 'Generated by `tools/gen_worldgen.py` from `tools/biome_defs.py` (the single source of these tags);',
            'the tag files are under `src/main/resources/data/{minecraft,c,cobblemon}/tags/worldgen/biome/`.', '',
            '| Biome | Cobblemon | Conventional (c) | Vanilla | Structures |', '| --- | --- | --- | --- | --- |']
    for b in BIOMES.values():
        t = b.get('tags', [])
        col = lambda pre: ', '.join(x.split(':', 1)[1] for x in t if x.startswith(pre) and 'has_structure' not in x)
        st = ', '.join(x.split('/', 1)[1] for x in t if 'has_structure/' in x)
        rows.append('| %s | %s | %s | %s | %s |' % (b['id'], col('cobblemon:'), col('c:'), col('minecraft:'), st))
    return '\n'.join(rows) + '\n'


def generate(write):
    shared_features(write)
    for b in BIOMES.values():
        biome_json(b, write)
    import os
    open(os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'docs', 'biome_tags.md'), 'w').write(tag_table())
    return tags(write)
