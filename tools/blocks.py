"""
The mod's block table: single source for assets (tools/gen_assets.py) and Java registration
(src/main/resources/realterra_blocks.json, read by com.realterra.block.RealTerraBlocks).
"""
TERRACOTTA_COLOURS = ['red', 'orange', 'yellow', 'white', 'brown', 'black', 'light_blue']
VANILLA_WOODS = ['oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak', 'mangrove', 'cherry']

# New woods (spec "Wood"): id, vanilla log the art is recoloured from, (dark, light) RGB, planks they craft into,
# ringed (palm: horizontal bark rings). Each gets a log, a wood block (bark on all faces) and a bark slab.
NEW_WOODS = [
    ('redwood', 'spruce_log', ((66, 28, 20), (168, 80, 52)), 'mangrove_planks', False),
    ('baobab', 'acacia_log', ((80, 72, 64), (168, 156, 140)), 'spruce_planks', False),
    ('dragons_blood', 'acacia_log', ((118, 116, 110), (208, 205, 198)), 'birch_planks', False),
    ('palm', 'jungle_log', ((72, 60, 46), (156, 136, 104)), 'jungle_planks', True),
    ('red_pine', 'jungle_log', ((104, 42, 24), (218, 122, 70)), 'acacia_planks', False),
    ('frankincense', 'birch_log', ((128, 116, 96), (222, 212, 186)), 'birch_planks', False),
]
WOODS = VANILLA_WOODS + [w[0] for w in NEW_WOODS]

# New leaves (spec "Leaves"): id, vanilla leaves the art comes from, (dark, light) RGB, block class.
# They decay like vanilla leaves and drop nothing (shears or silk touch drop the leaves).
LEAVES = [
    ('japanese_maple_leaves', 'oak_leaves', ((86, 8, 12), (208, 40, 34)), 'leaves'),
    ('ginkgo_leaves', 'oak_leaves', ((150, 108, 10), (252, 214, 72)), 'leaves'),
    ('white_blossom_leaves', 'cherry_leaves', ((198, 192, 188), (255, 255, 252)), 'white_blossom'),
    ('dragons_blood_leaves', 'oak_leaves', ((28, 44, 34), (92, 116, 96)), 'leaves'),
    ('frankincense_leaves', 'azalea_leaves', ((58, 78, 36), (150, 170, 92)), 'leaves'),
    ('larch_leaves', 'spruce_leaves', ((150, 132, 28), (236, 214, 92)), 'leaves'),
    ('autumn_red_leaves', 'oak_leaves', ((108, 14, 10), (216, 56, 30)), 'leaves'),
    ('autumn_orange_leaves', 'oak_leaves', ((150, 58, 10), (246, 142, 40)), 'leaves'),
    ('autumn_gold_leaves', 'oak_leaves', ((160, 114, 14), (246, 202, 60)), 'leaves'),
    # round 2, template swaps (spec Part B 6.2): birch colour variants, olive, juniper
    ('birch_leaves_light_green', 'birch_leaves', ((84, 128, 40), (178, 214, 104)), 'leaves'),
    ('birch_leaves_yellow_green', 'birch_leaves', ((118, 132, 26), (210, 218, 84)), 'leaves'),
    ('birch_leaves_gold', 'birch_leaves', ((168, 120, 14), (252, 206, 64)), 'leaves'),
    ('olive_leaves', 'oak_leaves', ((70, 84, 62), (156, 170, 136)), 'leaves'),
    ('juniper_leaves', 'spruce_leaves', ((70, 84, 58), (150, 162, 126)), 'leaves'),   # G4f: sage grey-green (was dark teal, like dragon's blood)
    # round 2 B7 (spec 3.3 Sagano Bamboo Grove): full-block canopy closing the tops of the densest bamboo stands
    ('bamboo_canopy_leaves', 'jungle_leaves', ((72, 118, 30), (176, 216, 98)), 'leaves'),
]

# New plants (spec "Plants"): id, kind, textures recoloured {texture: (vanilla source, (dark, light))}.
# kinds: tall (two-block grass), flower, shrub (on dirt, grass, moss or sand, like a dead bush), rice (two-block,
# lower half in water, ages 0-3)
PLANTS = [
    # spec 4: original drawn art (tools/draw_plants.py), 3 variants picked at random per block
    ('pampas_grass', 'tall', {'drawn': 'pampas'}),
    ('susuki_grass', 'tall', {'drawn': 'susuki'}),
    ('golden_tall_grass', 'tall', {'bottom': ('tall_grass_bottom', ((132, 100, 30), (226, 190, 86))),
                                   'top': ('tall_grass_top', ((146, 110, 32), (240, 206, 96)))}),
    ('red_spider_lily', 'flower', {'flower': ('allium', 'red')}),
    ('tundra_shrub_rust', 'shrub', {'cross': ('dead_bush', ((88, 38, 18), (176, 92, 44)))}),
    ('tundra_shrub_red', 'shrub', {'cross': ('dead_bush', ((98, 14, 14), (192, 50, 40)))}),
    ('spinifex', 'shrub', {'cross': ('short_grass', ((104, 106, 48), (204, 194, 112)))}),
    ('dry_grass', 'shrub', {'cross': ('short_grass', ((118, 96, 54), (222, 196, 132)))}),
    ('succulent_shrub', 'shrub', {'cross': ('sweet_berry_bush_stage1', ((52, 84, 58), (150, 184, 120)))}),
    ('rice_plant', 'rice', {}),
]

# Fallen leaves (spec "Ground"): thin carpet layer. id, vanilla leaves, (dark, light) RGB
FALLEN_LEAVES = [
    ('fallen_gold_leaves', 'oak_leaves', ((168, 118, 16), (250, 210, 70))),
    ('fallen_red_leaves', 'oak_leaves', ((112, 16, 12), (214, 58, 32))),
]

# Ocean blocks (spec "Ocean" and "Ground"): id, kind, vanilla texture, (dark, light) RGB, light level.
# kinds: kelp (head + glow_kelp_plant body), coral_block, coral_fan (floor fan, never dies), tube (waterlogged cross
# plant, never dies), rock (full block), mat (floats on water like a lily pad)
OCEAN = [
    ('glow_kelp', 'kelp', 'kelp', ((18, 92, 84), (120, 255, 214)), 10),
    ('glowing_blue_coral_block', 'coral_block', 'tube_coral_block', ((18, 44, 140), (110, 190, 255)), 10),
    ('glowing_violet_coral_block', 'coral_block', 'bubble_coral_block', ((70, 18, 128), (214, 140, 255)), 10),
    ('glowing_blue_coral_fan', 'coral_fan', 'tube_coral_fan', ((24, 60, 170), (140, 210, 255)), 10),
    ('glowing_violet_coral_fan', 'coral_fan', 'bubble_coral_fan', ((88, 24, 150), (226, 160, 255)), 10),
    ('glowing_tube_worms', 'tube', 'tube_coral', ((150, 20, 26), (255, 236, 226)), 12),
    ('mussel_bed', 'rock', 'blackstone', ((16, 18, 30), (74, 78, 108)), 0),
    # sargassum: a flat floating layer (lily-pad rules) with the fallen-leaves art recoloured golden-brown to olive
    ('sargassum', 'mat', 'oak_leaves', ((74, 62, 12), (204, 156, 50)), 0),
]

# New full blocks
SANDS = [
    # id, dust colour (falling particles), recolour: (dark, light) RGB the sand luminance is mapped between
    ('black_sand', 0x2B2B2E, ((30, 30, 34), (92, 90, 94))),
    ('white_sand', 0xE9E6DC, ((206, 202, 190), (252, 251, 246))),
]

# Slabs: (slab id, base block, behaviour). Behaviours: plain, grass, coarse_dirt, rooted_dirt, silk_only, wood, nofall
SLABS = [
    ('grass_slab', 'minecraft:grass_block', 'grass'),
    ('dirt_slab', 'minecraft:dirt', 'plain'),
    ('coarse_dirt_slab', 'minecraft:coarse_dirt', 'coarse_dirt'),
    ('rooted_dirt_slab', 'minecraft:rooted_dirt', 'rooted_dirt'),
    ('podzol_slab', 'minecraft:podzol', 'plain'),
    ('mud_slab', 'minecraft:mud', 'plain'),
    ('moss_slab', 'minecraft:moss_block', 'plain'),
    ('gravel_slab', 'minecraft:gravel', 'nofall'),
    ('sand_slab', 'minecraft:sand', 'nofall'),
    ('red_sand_slab', 'minecraft:red_sand', 'nofall'),
    ('black_sand_slab', 'realterra:black_sand', 'nofall'),
    ('white_sand_slab', 'realterra:white_sand', 'nofall'),
    ('calcite_slab', 'minecraft:calcite', 'plain'),
    ('deepslate_slab', 'minecraft:deepslate', 'plain'),
    ('basalt_slab', 'minecraft:basalt', 'plain'),
    ('smooth_basalt_slab', 'minecraft:smooth_basalt', 'plain'),
    ('dripstone_slab', 'minecraft:dripstone_block', 'plain'),
    ('packed_ice_slab', 'minecraft:packed_ice', 'silk_only'),
    ('terracotta_slab', 'minecraft:terracotta', 'plain'),
] + [('%s_terracotta_slab' % c, 'minecraft:%s_terracotta' % c, 'plain') for c in TERRACOTTA_COLOURS] \
  + [('%s_bark_slab' % w, 'minecraft:%s_wood' % w, 'wood') for w in VANILLA_WOODS] \
  + [('%s_bark_slab' % w[0], 'realterra:%s_wood' % w[0], 'wood') for w in NEW_WOODS]

TOOL = {  # base block -> mineable tag
    'shovel': ['grass_block', 'dirt', 'coarse_dirt', 'rooted_dirt', 'podzol', 'mud', 'gravel', 'sand', 'red_sand', 'black_sand', 'white_sand'],
    'hoe': ['moss_block'],
    'axe': ['%s_wood' % w for w in WOODS],
}

# Natural-stone vanilla slabs the smoothing pass may use (block -> slab)
VANILLA_SLABS = {b: b + '_slab' for b in ['stone', 'cobblestone', 'mossy_cobblestone', 'andesite', 'diorite', 'granite', 'tuff', 'blackstone', 'sandstone', 'red_sandstone']}


# Snow slab: the runtime cap that replaces a smoothing slab when snow falls on it. Its `base` property indexes this
# list to remember the slab underneath. APPEND ONLY: saved worlds store the index.
SNOW_SLAB_BASES = [
    'minecraft:stone_slab', 'minecraft:cobblestone_slab', 'minecraft:mossy_cobblestone_slab', 'minecraft:andesite_slab',
    'minecraft:diorite_slab', 'minecraft:granite_slab', 'minecraft:tuff_slab', 'minecraft:blackstone_slab',
    'minecraft:sandstone_slab', 'minecraft:red_sandstone_slab', 'realterra:grass_slab', 'realterra:dirt_slab',
    'realterra:coarse_dirt_slab', 'realterra:rooted_dirt_slab', 'realterra:podzol_slab', 'realterra:mud_slab',
    'realterra:moss_slab', 'realterra:gravel_slab', 'realterra:sand_slab', 'realterra:red_sand_slab',
    'realterra:black_sand_slab', 'realterra:white_sand_slab', 'realterra:calcite_slab', 'realterra:deepslate_slab',
    'realterra:basalt_slab', 'realterra:smooth_basalt_slab', 'realterra:dripstone_slab', 'realterra:packed_ice_slab',
    'realterra:terracotta_slab', 'realterra:red_terracotta_slab', 'realterra:orange_terracotta_slab',
    'realterra:yellow_terracotta_slab', 'realterra:white_terracotta_slab', 'realterra:brown_terracotta_slab',
    'realterra:black_terracotta_slab', 'realterra:light_blue_terracotta_slab',
]


def new_block_ids():
    ids = []
    for w, *_ in NEW_WOODS:
        ids += ['%s_log' % w, '%s_wood' % w]
    ids += [o[0] for o in OCEAN] + ['glow_kelp_plant']
    ids += [l[0] for l in LEAVES] + [p[0] for p in PLANTS] + [f[0] for f in FALLEN_LEAVES]
    return ['realterra:' + i for i in ids]


def tool_for(base):
    name = base.split(':')[1]
    for tool, names in TOOL.items():
        if name in names:
            return tool
    return 'pickaxe'


def slab_map():
    m = {'minecraft:' + b: 'minecraft:' + s for b, s in VANILLA_SLABS.items()}
    for sid, base, _ in SLABS:
        m[base] = 'realterra:' + sid
    m['minecraft:dirt_path'] = 'realterra:dirt_slab'
    m['minecraft:mycelium'] = 'realterra:dirt_slab'
    return m


# Blocks terrain generation may place (spec "Natural block whitelist") plus ores, fluids and cave/geode blocks
# vanilla worldgen places underground. Structures are not terrain and are reported separately.
def whitelist():
    rock = ['stone', 'cobblestone', 'mossy_cobblestone', 'andesite', 'diorite', 'granite', 'tuff', 'calcite', 'deepslate',
            'dripstone_block', 'pointed_dripstone', 'basalt', 'smooth_basalt', 'blackstone', 'sandstone', 'red_sandstone',
            'terracotta', 'obsidian', 'magma_block', 'bedrock',
            # spec Part B 0.4 (owner decision): concrete is allowed in generation; the owner's chalk rock palette uses it
            'white_concrete'] + ['%s_terracotta' % c for c in
            ['white', 'orange', 'magenta', 'light_blue', 'yellow', 'lime', 'pink', 'gray', 'light_gray', 'cyan', 'purple',
             'blue', 'brown', 'green', 'red', 'black']]
    loose = ['gravel', 'sand', 'red_sand', 'clay', 'mud', 'dirt', 'coarse_dirt', 'rooted_dirt', 'podzol', 'grass_block',
             'moss_block', 'moss_carpet', 'mycelium', 'snow', 'snow_block', 'powder_snow', 'ice', 'packed_ice', 'blue_ice']
    ores = ['coal', 'iron', 'copper', 'gold', 'redstone', 'emerald', 'lapis', 'diamond']
    under = [o + '_ore' for o in ores] + ['deepslate_%s_ore' % o for o in ores] + [
        'raw_iron_block', 'raw_copper_block', 'infested_stone', 'infested_deepslate', 'amethyst_block', 'budding_amethyst',
        'amethyst_cluster', 'large_amethyst_bud', 'medium_amethyst_bud', 'small_amethyst_bud', 'sculk', 'sculk_vein',
        'sculk_sensor', 'sculk_shrieker', 'sculk_catalyst', 'water', 'lava', 'bubble_column']
    natural_slabs = ['%s_slab' % b for b in VANILLA_SLABS]
    tags = ['#minecraft:logs', '#minecraft:leaves', '#minecraft:saplings', '#minecraft:flowers', '#minecraft:replaceable_by_trees',
            '#minecraft:coral_blocks', '#minecraft:corals', '#minecraft:wall_corals', '#minecraft:cave_vines', '#minecraft:replaceable',
            '#minecraft:crops', '#minecraft:snow', '#minecraft:ice']
    life = ['kelp', 'kelp_plant', 'seagrass', 'tall_seagrass', 'sea_pickle', 'glow_lichen', 'vine', 'hanging_roots', 'moss_carpet',
            'big_dripleaf', 'big_dripleaf_stem', 'small_dripleaf', 'spore_blossom', 'azalea', 'flowering_azalea', 'cactus',
            'sugar_cane', 'bamboo', 'pumpkin', 'melon', 'sweet_berry_bush', 'cocoa', 'lily_pad', 'mangrove_roots',
            'muddy_mangrove_roots', 'mangrove_propagule', 'brown_mushroom', 'red_mushroom', 'brown_mushroom_block',
            'red_mushroom_block', 'mushroom_stem', 'pink_petals', 'pitcher_plant', 'dead_bush', 'fern', 'large_fern',
            'short_grass', 'tall_grass', 'sniffer_egg', 'frogspawn', 'twisting_vines', 'twisting_vines_plant']
    own = ['realterra:snow_slab'] + ['realterra:' + s for s, _, _ in SLABS] + new_block_ids() + ['realterra:' + s[0] for s in SANDS]
    return ['minecraft:' + b for b in rock + loose + under + natural_slabs + life] + tags + own
