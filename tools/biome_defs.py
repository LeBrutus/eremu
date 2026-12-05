"""
Per-biome definitions for built biomes. Each entry drives the biome JSON, its surface rules, its features and its tags.
Colours are 0xRRGGBB. Vegetation lists name vanilla placed features (stand-ins until the Phase 5 blocks and trees)
and/or realterra ones. See tools/biomes.py for the generators.
"""

def rgb(h): return h

# rock palettes, (block, weight[, props])
B = 'minecraft:'

BIOMES = {}


def biome(id, **kw):
    kw['id'] = id
    BIOMES[id] = kw
    return kw


# ---------------------------------------------------------------- polar
biome('chukotka_tundra', base='snowy_plains', temperature=0.2, downfall=0.6, precipitation=True,
      sky=0x9DB4CF, fog=0xB7C2CC, water=0x5A7486, water_fog=0x1E2A33, grass=0x948A4C, foliage=0x8A6F3C,
      ground=dict(top=B + 'grass_block', patches=[('minecraft:surface', 0.35, 0.6, B + 'moss_block'), ('minecraft:surface', -0.6, -0.4, B + 'coarse_dirt'),
                                                 ('minecraft:surface_secondary', 0.45, 1e6, B + 'podzol')],
                  under=B + 'dirt', underwater=B + 'gravel'),
      cliff=dict(palette=[(B + 'andesite', 4), (B + 'stone', 3), (B + 'cobblestone', 1)], wet=True),
      veg=['minecraft:patch_berry_common', 'minecraft:patch_grass_taiga_2'],
      lakes=dict(rarity=4, barrier=B + 'grass_block'),
      boulders=dict(rock=[(B + 'andesite', 3), (B + 'stone', 2), (B + 'mossy_cobblestone', 1)], rarity=14, moss=True),
      small_stones=8,
      tags=['minecraft:is_overworld', 'c:is_cold', 'c:is_cold/overworld', 'c:is_plains', 'c:is_wet', 'cobblemon:is_tundra', 'cobblemon:is_cold',
            'cobblemon:is_plains', 'cobblemon:is_coast', 'minecraft:has_structure/igloo', 'minecraft:has_structure/village_snowy',
            'minecraft:has_structure/mineshaft', 'minecraft:has_structure/ruined_portal_standard', 'minecraft:has_structure/pillager_outpost',
            'minecraft:has_structure/trail_ruins', 'minecraft:has_structure/stronghold'])

# ---------------------------------------------------------------- cold
biome('norwegian_fjords', base='taiga', temperature=0.25, downfall=0.85, precipitation=True,
      sky=0x8EB1D8, fog=0xA9BCC8, water=0x1F5F6B, water_fog=0x0B2E35, grass=0x5F9449, foliage=0x4E7F3A,
      ground=dict(top=B + 'grass_block', patches=[('minecraft:surface', 0.3, 0.55, B + 'podzol'), ('minecraft:surface', -0.55, -0.35, B + 'moss_block')],
                  under=B + 'dirt', underwater=B + 'gravel'),
      cliff=dict(palette=[(B + 'stone', 5), (B + 'andesite', 3), (B + 'tuff', 1), (B + 'mossy_cobblestone', 1)], wet=True, slope=42),
      veg=['minecraft:trees_taiga', 'minecraft:trees_birch', 'minecraft:patch_large_fern', 'minecraft:patch_grass_taiga'],
      boulders=dict(rock=[(B + 'stone', 3), (B + 'andesite', 2), (B + 'mossy_cobblestone', 2)], rarity=7, moss=True),
      large_rocks=60, small_stones=6,
      tags=['minecraft:is_overworld', 'minecraft:is_taiga', 'minecraft:is_forest', 'minecraft:is_mountain', 'c:is_cold', 'c:is_cold/overworld', 'c:is_coniferous_tree',
            'c:is_mountain', 'c:is_wet', 'c:is_taiga', 'cobblemon:is_taiga', 'cobblemon:is_cold', 'cobblemon:is_coast', 'cobblemon:is_mountain', 'cobblemon:is_forest',
            'minecraft:has_structure/village_taiga', 'minecraft:has_structure/mineshaft', 'minecraft:has_structure/ruined_portal_mountain',
            'minecraft:has_structure/pillager_outpost', 'minecraft:has_structure/stronghold', 'minecraft:has_structure/trail_ruins'])

# ---------------------------------------------------------------- temperate
biome('aso_grasslands', base='plains', temperature=0.7, downfall=0.6, precipitation=True,
      sky=0x86B0E8, fog=0xD3DCE3, water=0x3F76E4, water_fog=0x050533, grass=0x7DB650, foliage=0x5FA83A,
      ground=dict(top=B + 'grass_block', patches=[], under=B + 'dirt', underwater=B + 'gravel'),
      cliff=dict(palette=[(B + 'andesite', 4), (B + 'tuff', 2), (B + 'stone', 2)], wet=False),
      veg=['minecraft:patch_tall_grass', 'minecraft:patch_tall_grass_2', 'minecraft:patch_grass_plain', 'minecraft:flower_plains'],
      boulders=dict(rock=[(B + 'andesite', 3), (B + 'tuff', 1), (B + 'stone', 1)], rarity=30), small_stones=10,
      tags=['minecraft:is_overworld', 'c:is_plains', 'c:is_temperate', 'c:is_temperate/overworld', 'cobblemon:is_grassland', 'cobblemon:is_plains',
            'cobblemon:is_temperate', 'cobblemon:is_hills', 'minecraft:has_structure/village_plains', 'minecraft:has_structure/mineshaft',
            'minecraft:has_structure/ruined_portal_standard', 'minecraft:has_structure/pillager_outpost', 'minecraft:has_structure/stronghold',
            'minecraft:has_structure/trail_ruins'])

# ---------------------------------------------------------------- arid
biome('saharan_erg', base='desert', temperature=2.0, downfall=0.0, precipitation=False,
      sky=0xD8C39A, fog=0xE8C08A, water=0x3D9DB8, water_fog=0x0D3B47, grass=0xBFB755, foliage=0xAEA42A,
      ground=dict(top=B + 'sand', top_depth=3, patches=[], under=B + 'sandstone', underwater=B + 'sand'),
      cliff=dict(palette=[(B + 'sandstone', 1)], wet=False, scree=False),
      veg=[], boulders=None,
      tags=['minecraft:is_overworld', 'c:is_desert', 'c:is_hot', 'c:is_hot/overworld', 'c:is_dry', 'c:is_dry/overworld', 'c:is_sandy',
            'cobblemon:is_desert', 'cobblemon:is_arid', 'cobblemon:is_sandy', 'minecraft:has_structure/desert_pyramid',
            'minecraft:has_structure/village_desert', 'minecraft:has_structure/mineshaft', 'minecraft:has_structure/ruined_portal_desert',
            'minecraft:has_structure/pillager_outpost', 'minecraft:has_structure/stronghold'])

COLORADO_STRATA = [(B + 'red_terracotta', 6), (B + 'orange_terracotta', 4), (B + 'white_terracotta', 2), (B + 'brown_terracotta', 3),
                   (B + 'terracotta', 3), (B + 'orange_terracotta', 2), (B + 'red_terracotta', 5), (B + 'white_terracotta', 1), (B + 'brown_terracotta', 2),
                   (B + 'red_terracotta', 3), (B + 'light_gray_terracotta', 1)]
biome('colorado_plateau', base='badlands', temperature=2.0, downfall=0.0, precipitation=False,
      sky=0x9FC2E8, fog=0xE7B98F, water=0x4F7F4A, water_fog=0x1E3B1C, grass=0x9E8F54, foliage=0x8A8A4A,
      ground=dict(top=B + 'red_sand', top_depth=1, patches=[('minecraft:surface', 0.25, 0.65, B + 'coarse_dirt')], under=B + 'red_sandstone',
                  underwater=B + 'red_sand'),
      cliff=dict(strata=COLORADO_STRATA, wet=False, slope=40),
      veg=['minecraft:patch_dead_bush_badlands', 'minecraft:trees_badlands'],
      boulders=dict(rock=[(B + 'red_terracotta', 2), (B + 'orange_terracotta', 2), (B + 'terracotta', 1)], rarity=40), small_stones=0,
      tags=['minecraft:is_overworld', 'minecraft:is_badlands', 'c:is_badlands', 'c:is_hot', 'c:is_hot/overworld', 'c:is_dry', 'c:is_dry/overworld',
            'c:is_plateau', 'cobblemon:is_badlands', 'cobblemon:is_arid', 'cobblemon:is_plateau', 'minecraft:has_structure/mineshaft_mesa',
            'minecraft:has_structure/ruined_portal_desert', 'minecraft:has_structure/stronghold'])

# ---------------------------------------------------------------- tropical
biome('great_rift_valley_savanna', base='savanna', temperature=1.8, downfall=0.0, precipitation=False,
      sky=0x9EBBE6, fog=0xE5D3A8, water=0x44AFF5, water_fog=0x0C3F5E, grass=0xC8B45A, foliage=0xA8A050,
      ground=dict(top=B + 'grass_block', patches=[('minecraft:surface', 0.4, 0.62, B + 'coarse_dirt')], under=B + 'dirt', underwater=B + 'sand'),
      cliff=dict(palette=[(B + 'granite', 3), (B + 'andesite', 2), (B + 'stone', 1)], wet=False),
      veg=['realterra:sparse_acacia', 'minecraft:patch_tall_grass_2', 'minecraft:patch_tall_grass', 'minecraft:patch_grass_savanna'],
      boulders=dict(rock=[(B + 'granite', 3), (B + 'andesite', 1)], rarity=12), large_rocks=80, small_stones=0,
      tags=['minecraft:is_overworld', 'minecraft:is_savanna', 'c:is_savanna', 'c:is_hot', 'c:is_hot/overworld', 'c:is_sparse_vegetation',
            'cobblemon:is_savanna', 'cobblemon:is_arid', 'cobblemon:is_grassland', 'minecraft:has_structure/village_savanna',
            'minecraft:has_structure/mineshaft', 'minecraft:has_structure/ruined_portal_standard', 'minecraft:has_structure/pillager_outpost',
            'minecraft:has_structure/stronghold'])

# ---------------------------------------------------------------- oceans
biome('monterey_kelp_forest', base='cold_ocean', temperature=0.5, downfall=0.5, precipitation=True, ocean=True,
      sky=0x8AAFD6, fog=0xC0D8FF, water=0x2E7F78, water_fog=0x0F3D3A,
      ground=dict(top=B + 'gravel', patches=[('minecraft:surface', 0.2, 0.6, B + 'stone'), ('minecraft:surface', -0.6, -0.3, B + 'andesite'),
                                             ('minecraft:surface_secondary', 0.5, 1e6, B + 'sand')], under=B + 'gravel', underwater=None),
      cliff=dict(palette=[(B + 'stone', 3), (B + 'andesite', 2), (B + 'tuff', 1)], wet=False, scree=False),
      veg=['minecraft:seagrass_cold', 'minecraft:kelp_cold', 'minecraft:seagrass_simple'],
      boulders=dict(rock=[(B + 'stone', 2), (B + 'andesite', 2), (B + 'mossy_cobblestone', 1)], rarity=6), small_stones=0,
      tags=['minecraft:required_ocean_monument_surrounding', 'minecraft:is_ocean', 'minecraft:is_overworld', 'c:is_ocean', 'c:is_aquatic', 'c:is_shallow_ocean', 'cobblemon:is_ocean', 'cobblemon:is_cold_ocean',
            'minecraft:has_structure/shipwreck', 'minecraft:has_structure/ocean_ruin_cold', 'minecraft:has_structure/ruined_portal_ocean',
            'minecraft:has_structure/mineshaft', 'minecraft:has_structure/stronghold', 'minecraft:has_structure/buried_treasure'])

biome('abyssal_plain', base='deep_ocean', temperature=0.5, downfall=0.5, precipitation=True, ocean=True,
      sky=0x7BA4D6, fog=0xC0D8FF, water=0x0B1F3A, water_fog=0x02060E,
      ground=dict(top=B + 'deepslate', patches=[('minecraft:surface', 0.25, 0.7, B + 'gravel'), ('minecraft:surface', -0.7, -0.35, B + 'tuff'),
                                                ('minecraft:surface_secondary', 0.6, 1e6, B + 'gravel')], under=B + 'deepslate', underwater=None),
      cliff=dict(palette=[(B + 'deepslate', 4), (B + 'tuff', 2), (B + 'basalt', 1)], wet=False, scree=False),
      veg=[], boulders=dict(rock=[(B + 'deepslate', 3), (B + 'tuff', 2), (B + 'basalt', 1)], rarity=10, min_size=3, max_size=10), small_stones=0,
      tags=['minecraft:required_ocean_monument_surrounding', 'minecraft:is_ocean', 'minecraft:is_deep_ocean', 'minecraft:is_overworld', 'c:is_ocean', 'c:is_deep_ocean', 'c:is_aquatic',
            'cobblemon:is_ocean', 'cobblemon:is_deep_ocean', 'minecraft:has_structure/ocean_monument', 'minecraft:has_structure/shipwreck',
            'minecraft:has_structure/ocean_ruin_cold', 'minecraft:has_structure/ruined_portal_ocean', 'minecraft:has_structure/mineshaft',
            'minecraft:has_structure/stronghold'])
