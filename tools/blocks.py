"""
The mod's block table: single source for assets (tools/gen_assets.py) and Java registration
(src/main/resources/realterra_blocks.json, read by com.realterra.block.RealTerraBlocks).
"""
TERRACOTTA_COLOURS = ['red', 'orange', 'yellow', 'white', 'brown', 'black', 'light_blue']
VANILLA_WOODS = ['oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak', 'mangrove', 'cherry']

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
  + [('%s_bark_slab' % w, 'minecraft:%s_wood' % w, 'wood') for w in VANILLA_WOODS]

TOOL = {  # base block -> mineable tag
    'shovel': ['grass_block', 'dirt', 'coarse_dirt', 'rooted_dirt', 'podzol', 'mud', 'gravel', 'sand', 'red_sand', 'black_sand', 'white_sand'],
    'hoe': ['moss_block'],
    'axe': ['%s_wood' % w for w in VANILLA_WOODS],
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
            'terracotta', 'obsidian', 'magma_block', 'bedrock'] + ['%s_terracotta' % c for c in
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
    own = ['realterra:snow_slab'] + ['realterra:' + s for s, _, _ in SLABS] + ['realterra:' + s[0] for s in SANDS]
    return ['minecraft:' + b for b in rock + loose + under + natural_slabs + life] + tags + own
