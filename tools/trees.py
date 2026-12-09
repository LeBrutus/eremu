"""
Tree species (spec "Trees and vegetation"). Each becomes a configured feature realterra:tree/<name> (built fresh per
tree at generation time). Signature species are also placed from their curated templates:
realterra:tree_template/<name>, files in data/realterra/structure/trees/<name>/ (made with the tree factory:
/realterra treefactory <name> <count>, or TREES=... tools/selftest.sh).
Parameter meanings: worldgen/tree/TreeBuilder.java.
"""
MC = 'minecraft:'
RT = 'realterra:'


def wood(w):
    ns = RT if w in ('redwood', 'baobab', 'dragons_blood', 'palm', 'red_pine', 'frankincense') else MC
    return {'Name': ns + w + '_wood', 'Properties': {'axis': 'y'}}


def slab(w):
    return {'Name': RT + w + '_bark_slab', 'Properties': {'type': 'bottom', 'waterlogged': 'false'}}


def leaves(l):
    ns = MC if l in ('spruce_leaves', 'dark_oak_leaves', 'birch_leaves', 'jungle_leaves', 'acacia_leaves', 'oak_leaves',
                     'mangrove_leaves', 'cherry_leaves') else RT
    return {'Name': ns + l, 'Properties': {'distance': '1', 'persistent': 'false', 'waterlogged': 'false'}}


# name: (style, wood, leaves, accent, params)
SPECIES = {
    # ---- generated species
    'spruce_fir': ('conifer', 'spruce', 'spruce_leaves', None, dict(height_min=14, height_max=28, crown_radius=3.6, crown_base=0.22, dead_top=0.12, tier=3, lean=3)),
    'lodgepole_pine': ('conifer', 'spruce', 'spruce_leaves', None, dict(height_min=16, height_max=26, crown_radius=2.2, crown_base=0.66, tier=0, cone_power=0.8, lean=2)),
    'larch': ('conifer', 'spruce', 'larch_leaves', None, dict(height_min=12, height_max=22, crown_radius=3.0, crown_base=0.3, density=0.55, tier=3)),
    'dwarf_larch': ('conifer', 'spruce', 'larch_leaves', None, dict(height_min=3, height_max=6, crown_radius=1.5, crown_base=0.3, density=0.6, tier=0, lean=10)),
    'japanese_cedar': ('conifer', 'spruce', 'spruce_leaves', None, dict(height_min=18, height_max=30, crown_radius=2.7, crown_base=0.35, density=0.97, tier=0, cone_power=0.65)),
    'japanese_maple': ('broadleaf', 'dark_oak', 'japanese_maple_leaves', None, dict(height_min=5, height_max=8, crown_base=0.35, crown_radius=3.5, flatten=0.45, branches_min=4, branches_max=6, branch_angle=22, branch_length=4, stack=0.8, lean=8)),
    'ginkgo': ('broadleaf', 'oak', 'ginkgo_leaves', None, dict(height_min=10, height_max=16, crown_base=0.4, crown_radius=2.6, flatten=0.9, branches_min=4, branches_max=6, branch_angle=45, branch_length=3.5, stack=0.9, density=0.7)),
    'white_blossom': ('broadleaf', 'cherry', 'white_blossom_leaves', None, dict(height_min=6, height_max=9, lean=18, crown_base=0.4, crown_radius=3.4, flatten=0.6, branches_min=3, branches_max=5, branch_angle=25, branch_length=4.5)),
    'southern_beech': ('broadleaf', 'oak', 'dark_oak_leaves', None, dict(height_min=5, height_max=9, lean=12, wind=0.6, crown_base=0.4, crown_radius=3.2, flatten=0.45, branch_angle=18, branch_length=4)),
    'autumn_red': ('broadleaf', 'dark_oak', 'autumn_red_leaves', 'autumn_orange_leaves', dict(height_min=7, height_max=11, crown_base=0.4, crown_radius=3.4, flatten=0.85, branch_angle=40, branch_length=3, accent_chance=0.25)),
    'autumn_orange': ('broadleaf', 'dark_oak', 'autumn_orange_leaves', 'autumn_gold_leaves', dict(height_min=7, height_max=11, crown_base=0.4, crown_radius=3.4, flatten=0.85, branch_angle=40, branch_length=3, accent_chance=0.25)),
    'autumn_gold': ('broadleaf', 'dark_oak', 'autumn_gold_leaves', 'autumn_orange_leaves', dict(height_min=7, height_max=11, crown_base=0.4, crown_radius=3.4, flatten=0.85, branch_angle=40, branch_length=3, accent_chance=0.2)),
    'birch': ('broadleaf', 'birch', 'birch_leaves', None, dict(height_min=8, height_max=13, crown_base=0.55, crown_radius=2.2, flatten=1.0, branches_min=2, branches_max=3, branch_angle=60, branch_length=2)),
    'umbrella_acacia': ('umbrella', 'acacia', 'acacia_leaves', None, dict(height_min=6, height_max=10, crown_radius=5.5, lean=8, sand=1)),
    'eucalyptus': ('broadleaf', 'birch', 'jungle_leaves', None, dict(height_min=10, height_max=16, crown_base=0.5, crown_radius=2.4, flatten=0.6, branches_min=3, branches_max=5, branch_angle=50, branch_length=4.5, stack=0.6, density=0.6, lean=6, sand=1)),
    'juniper': ('shrub', 'spruce', 'dark_oak_leaves', None, dict(height_min=2, height_max=4, crown_radius=1.8, sand=1)),
    # Socotra's frankincense: a small, twisted, sparse tree of pale peeling bark (wood blocks and bark slabs only)
    'frankincense': ('broadleaf', 'frankincense', 'frankincense_leaves', None, dict(height_min=3, height_max=6, lean=30, wind=0.8, crown_base=0.5, crown_radius=2.4, flatten=0.5, branches_min=2, branches_max=4, branch_angle=55, branch_length=3, density=0.5, sand=1, max_slope=4)),
    'pinyon': ('shrub', 'spruce', 'spruce_leaves', None, dict(height_min=3, height_max=6, crown_radius=2.4, sand=1)),
    'cottonwood': ('broadleaf', 'oak', 'oak_leaves', None, dict(height_min=8, height_max=13, crown_base=0.45, crown_radius=3.6, flatten=0.7, branches_min=3, branches_max=5, branch_angle=40, branch_length=4, lean=8, sand=1)),
    'mangrove': ('mangrove', 'mangrove', 'mangrove_leaves', None, dict(height_min=7, height_max=11, crown_radius=3.5, max_water=3)),
    'tropical_jungle': ('jungle', 'jungle', 'jungle_leaves', None, dict(height_min=16, height_max=28, trunk=2, crown_radius=5.5)),
    'jungle_small': ('jungle', 'jungle', 'jungle_leaves', None, dict(height_min=9, height_max=14, trunk=1, crown_radius=3.5, branches_min=1, branches_max=2)),
    # ---- signature species (templates; generated version kept for the factory and preview)
    'coast_redwood': ('redwood', 'redwood', 'spruce_leaves', 'jungle_leaves', dict(height_min=45, height_max=110, trunk_min=4, trunk_max=7, crown_radius=4, accent_chance=0.25, max_slope=4)),
    'dragons_blood': ('dragons_blood', 'dragons_blood', 'dragons_blood_leaves', None, dict(height_min=10, height_max=18, trunk_min=2, trunk_max=3.4, fork_min=4, fork_max=8, max_slope=3)),
    'baobab': ('baobab', 'baobab', 'jungle_leaves', 'oak_leaves', dict(height_min=12, height_max=25, trunk_min=4, trunk_max=8, accent_chance=0.3, max_slope=5, sand=1)),
    'date_palm': ('palm', 'palm', 'jungle_leaves', None, dict(height_min=10, height_max=18, curve=0.35, fronds_min=8, fronds_max=11, frond_length=7, droop=4.5, sand=1)),
    'coconut_palm': ('palm', 'palm', 'jungle_leaves', None, dict(height_min=11, height_max=20, curve=1.3, fronds_min=7, fronds_max=9, frond_length=9, droop=6, sand=1)),
    'red_pine': ('red_pine', 'red_pine', 'spruce_leaves', None, dict(height_min=12, height_max=22, crown_radius=3, lean=22)),
}
SIGNATURE = ['coast_redwood', 'dragons_blood', 'baobab', 'date_palm', 'coconut_palm', 'red_pine']


def configured(name):
    style, w, l, acc, params = SPECIES[name]
    cfg = {'name': name, 'style': style, 'wood': wood(w), 'slab': slab(w), 'leaves': leaves(l), 'params': params}
    if acc:
        cfg['accent'] = leaves(acc)
    return {'type': 'realterra:tree', 'config': cfg}


def template_configured(name):
    params = SPECIES[name][4]
    return {'type': 'realterra:tree_template', 'config': {'species': name, 'max_slope': int(params.get('max_slope', 3)),
                                                          'sand': bool(params.get('sand', 0))}}


def write_all(write):
    for n in SPECIES:
        write('realterra/worldgen/configured_feature/tree/%s.json' % n, configured(n))
    for n in SIGNATURE:
        write('realterra/worldgen/configured_feature/tree_template/%s.json' % n, template_configured(n))


# ------------------------------------------------------------------------------------------- round 2 templates
# Spec Part B 6.3: trees come from the owner's templates through data/realterra/config/tree_variants.json. Biome
# definitions still use some round 1 species names; they map to section 3 names here (B7 revises the biome lists).
ALIAS = {'spruce_fir': 'spruce', 'cottonwood': 'broadleaf_forest', 'red_pine': 'japanese_red_pine',
         'autumn_red': 'autumn_broadleaf', 'autumn_orange': 'autumn_broadleaf', 'autumn_gold': 'autumn_broadleaf',
         'jungle_small': 'tropical_jungle_small', 'eucalyptus': 'eucalyptus_white'}
# trees that also grow on sand, and how deep in water a tree may stand
SAND = {'umbrella_acacia', 'umbrella_acacia_giant', 'dead_acacia', 'eucalyptus_white', 'juniper', 'frankincense', 'pinyon',
        'baobab', 'baobab_avenue', 'date_palm', 'coconut_palm', 'fan_palm', 'dragons_blood', 'olive'}
WATER = {'mangrove': 3}
# spec Part B 2.1 and the biome catalogue: landmark trees (variant placed from its landmark templates)
LANDMARKS = {'japanese_ginkgo_forest': 'ginkgo', 'northern_california_redwoods': 'coast_redwood_giant',
             'great_rift_valley_savanna': 'umbrella_acacia_giant'}


def variant(sp):
    return ALIAS.get(sp, sp)


def variant_configured(name, landmark=False):
    return {'type': 'realterra:tree_variant', 'config': {'variant': name, 'landmark': landmark, 'sand': name in SAND,
                                                        'max_water': WATER.get(name, 0)}}


def write_variants(write, names):
    for n in sorted(names):
        write('realterra/worldgen/configured_feature/tree_variant/%s.json' % n, variant_configured(n))
