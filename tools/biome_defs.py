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
biome('chukotka_tundra', band='polar', base='snowy_plains', temperature=0.2, downfall=0.6, precipitation=True,
      sky=0x9DB4CF, fog=0xB7C2CC, water=0x5A7486, water_fog=0x1E2A33, grass=0x948A4C, foliage=0x8A6F3C,
      ground=dict(top=B + 'grass_block', patches=[('minecraft:surface', 0.35, 0.6, B + 'moss_block'), ('minecraft:surface', -0.6, -0.4, B + 'coarse_dirt'),
                                                 ('minecraft:surface_secondary', 0.45, 1e6, B + 'podzol')],
                  under=B + 'dirt', underwater=B + 'gravel'),
      cliff=dict(palette=[(B + 'andesite', 4), (B + 'stone', 3), (B + 'cobblestone', 1)], wet=True),
      veg=['minecraft:patch_berry_common', 'minecraft:patch_grass_taiga_2'],
      lakes=dict(rarity=2, barrier=B + 'grass_block'),   # G4e (owner §7): wet tundra with ponds
      boulders=dict(rock=[(B + 'andesite', 3), (B + 'stone', 2), (B + 'mossy_cobblestone', 1)], rarity=14, moss=True),
      small_stones=8,
      tags=['minecraft:is_overworld', 'c:is_cold', 'c:is_cold/overworld', 'c:is_plains', 'c:is_wet', 'cobblemon:is_tundra', 'cobblemon:is_cold',
            'cobblemon:is_plains', 'cobblemon:is_coast', 'minecraft:has_structure/igloo', 'minecraft:has_structure/village_snowy',
            'minecraft:has_structure/mineshaft', 'minecraft:has_structure/ruined_portal_standard', 'minecraft:has_structure/pillager_outpost',
            'minecraft:has_structure/trail_ruins', 'minecraft:has_structure/stronghold'])

# ---------------------------------------------------------------- cold
biome('norwegian_fjords', band='cold', base='taiga', temperature=0.25, downfall=0.85, precipitation=True,
      sky=0x8EB1D8, fog=0xA9BCC8, water=0x1F5F6B, water_fog=0x0B2E35, grass=0x5F9449, foliage=0x4E7F3A,
      ground=dict(top=B + 'grass_block', patches=[('minecraft:surface', 0.3, 0.55, B + 'podzol'), ('minecraft:surface', -0.55, -0.35, B + 'moss_block')],
                  under=B + 'dirt', underwater=B + 'gravel'),
      cliff=dict(palette=[(B + 'stone', 5), (B + 'andesite', 3), (B + 'tuff', 1), (B + 'mossy_cobblestone', 1)], wet=True, slope=42),
      veg=['minecraft:patch_large_fern', 'minecraft:patch_grass_taiga'],
      trees=[('spruce_fir', 3), ('birch', 0.7)], waterfalls=1.5,
      boulders=dict(rock=[(B + 'stone', 3), (B + 'andesite', 2), (B + 'mossy_cobblestone', 2)], rarity=7, moss=True),
      large_rocks=60, small_stones=6,
      tags=['minecraft:is_overworld', 'minecraft:is_taiga', 'minecraft:is_forest', 'minecraft:is_mountain', 'c:is_cold', 'c:is_cold/overworld', 'c:is_coniferous_tree',
            'c:is_mountain', 'c:is_wet', 'c:is_taiga', 'cobblemon:is_taiga', 'cobblemon:is_cold', 'cobblemon:is_coast', 'cobblemon:is_mountain', 'cobblemon:is_forest',
            'minecraft:has_structure/village_taiga', 'minecraft:has_structure/mineshaft', 'minecraft:has_structure/ruined_portal_mountain',
            'minecraft:has_structure/pillager_outpost', 'minecraft:has_structure/stronghold', 'minecraft:has_structure/trail_ruins'])

# ---------------------------------------------------------------- temperate
biome('aso_grasslands', band='temperate', base='plains', temperature=0.7, downfall=0.6, precipitation=True,
      sky=0x86B0E8, fog=0xD3DCE3, water=0x3F76E4, water_fog=0x050533, grass=0x7DB650, foliage=0x5FA83A,
      ground=dict(top=B + 'grass_block', patches=[], under=B + 'dirt', underwater=B + 'gravel'),
      cliff=dict(palette=[(B + 'andesite', 4), (B + 'tuff', 2), (B + 'stone', 2)], wet=False),
      veg=['minecraft:patch_grass_plain', 'minecraft:flower_plains'],
      # spec 4 / 3.3: mostly susuki in dense clumps with gaps, white pampas patches, short grass, wildflowers
      plants=[('realterra:susuki_grass', 9, 56, dict(clump=-0.25, scale=140)),
              ('realterra:pampas_grass', 4, 40, dict(clump=0.35, scale=90, salt=77))],
      trees=[('red_pine', 0.04, dict(clump=0.3, salt=13))],
      boulders=dict(rock=[(B + 'andesite', 3), (B + 'tuff', 1), (B + 'stone', 1)], rarity=30), small_stones=10,
      tags=['minecraft:is_overworld', 'c:is_plains', 'c:is_temperate', 'c:is_temperate/overworld', 'cobblemon:is_grassland', 'cobblemon:is_plains',
            'cobblemon:is_temperate', 'cobblemon:is_hills', 'minecraft:has_structure/village_plains', 'minecraft:has_structure/mineshaft',
            'minecraft:has_structure/ruined_portal_standard', 'minecraft:has_structure/pillager_outpost', 'minecraft:has_structure/stronghold',
            'minecraft:has_structure/trail_ruins'])

# ---------------------------------------------------------------- arid
biome('saharan_erg', band='arid', base='desert', temperature=2.0, downfall=0.0, precipitation=False,
      sky=0xD8C39A, fog=0xE8C08A, water=0x3D9DB8, water_fog=0x0D3B47, grass=0xBFB755, foliage=0xAEA42A,
      ground=dict(top=B + 'sand', top_depth=3, patches=[('minecraft:surface', 0.62, 0.9, B + 'gravel')], under=B + 'sandstone', underwater=B + 'sand'),
      cliff=dict(palette=[(B + 'sandstone', 1)], wet=False, scree=False, dune=True),
      veg=[], boulders=None, plants=[(B + 'dead_bush', 0.12, 3, dict(clump=0.2, salt=41)), (B + 'short_grass', 4, 24, dict(near_water=4))],
      # date palms at oases only: the near-water filter finds the oasis pools (the erg has no other surface water)
      trees=[('date_palm', 3, dict(near_water=6))],
      tags=['minecraft:is_overworld', 'c:is_desert', 'c:is_hot', 'c:is_hot/overworld', 'c:is_dry', 'c:is_dry/overworld', 'c:is_sandy',
            'cobblemon:is_desert', 'cobblemon:is_arid', 'cobblemon:is_sandy', 'minecraft:has_structure/desert_pyramid',
            'minecraft:has_structure/village_desert', 'minecraft:has_structure/mineshaft', 'minecraft:has_structure/ruined_portal_desert',
            'minecraft:has_structure/pillager_outpost', 'minecraft:has_structure/stronghold'])

COLORADO_STRATA = [(B + 'red_terracotta', 6), (B + 'orange_terracotta', 4), (B + 'white_terracotta', 2), (B + 'brown_terracotta', 3),
                   (B + 'terracotta', 3), (B + 'orange_terracotta', 2), (B + 'red_terracotta', 5), (B + 'white_terracotta', 1), (B + 'brown_terracotta', 2),
                   (B + 'red_terracotta', 3), (B + 'light_gray_terracotta', 1)]
biome('colorado_plateau', band='arid', base='badlands', temperature=2.0, downfall=0.0, precipitation=False,
      sky=0x9FC2E8, fog=0xE7B98F, water=0x4F7F4A, water_fog=0x1E3B1C, grass=0x9E8F54, foliage=0x8A8A4A,
      ground=dict(top=B + 'red_sand', top_depth=1, patches=[('minecraft:surface', 0.25, 0.65, B + 'coarse_dirt')], under=B + 'red_sandstone',
                  underwater=B + 'red_sand'),
      cliff=dict(strata=COLORADO_STRATA, wet=False, slope=40),
      # juniper-pinyon scrub, dry grass and dead bushes on the rims; green strips of grass and cottonwoods along the
      # canyon river (realterra:canyon_river greens its banks)
      veg=['minecraft:patch_dead_bush_badlands'],
      trees=[('juniper', 0.8, dict(clump=0.05)), ('pinyon', 0.5, dict(clump=0.15, salt=29))],
      plants=[('realterra:dry_grass', 4, 24, dict(clump=-0.15, scale=90)),
              (B + 'short_grass', 6, 32, dict(near_water=4)), (B + 'tall_grass', 3, 16, dict(near_water=3)),
              (B + 'fern', 2, 12, dict(near_water=3))],
      boulders=dict(rock=[(B + 'red_terracotta', 2), (B + 'orange_terracotta', 2), (B + 'terracotta', 1)], rarity=40), small_stones=0,
      tags=['minecraft:is_overworld', 'minecraft:is_badlands', 'c:is_badlands', 'c:is_hot', 'c:is_hot/overworld', 'c:is_dry', 'c:is_dry/overworld',
            'c:is_plateau', 'cobblemon:is_badlands', 'cobblemon:is_arid', 'cobblemon:is_plateau', 'minecraft:has_structure/mineshaft_mesa',
            'minecraft:has_structure/ruined_portal_desert', 'minecraft:has_structure/stronghold'])

# ---------------------------------------------------------------- tropical
biome('great_rift_valley_savanna', band='tropical', base='savanna', temperature=1.8, downfall=0.0, precipitation=False,
      sky=0x9EBBE6, fog=0xE5D3A8, water=0x44AFF5, water_fog=0x0C3F5E, grass=0xC8B45A, foliage=0xA8A050,
      ground=dict(top=B + 'grass_block', patches=[('minecraft:surface', 0.4, 0.62, B + 'coarse_dirt')], under=B + 'dirt', underwater=B + 'sand'),
      cliff=dict(palette=[(B + 'granite', 3), (B + 'andesite', 2), (B + 'stone', 1)], wet=False),
      veg=['minecraft:patch_grass_savanna'], trees=[('umbrella_acacia', 0.35)],
      plants=[('realterra:golden_tall_grass', 5, 40, dict(clump=-0.2, scale=200))],
      boulders=dict(rock=[(B + 'granite', 3), (B + 'andesite', 1)], rarity=12), large_rocks=80, small_stones=0,
      tags=['minecraft:is_overworld', 'minecraft:is_savanna', 'c:is_savanna', 'c:is_hot', 'c:is_hot/overworld', 'c:is_sparse_vegetation',
            'cobblemon:is_savanna', 'cobblemon:is_arid', 'cobblemon:is_grassland', 'minecraft:has_structure/village_savanna',
            'minecraft:has_structure/mineshaft', 'minecraft:has_structure/ruined_portal_standard', 'minecraft:has_structure/pillager_outpost',
            'minecraft:has_structure/stronghold'])

# =====================================================================================================================
# Phase 5: the remaining land biomes and the transition biomes. Tags come from the band and a few kind words.
# =====================================================================================================================
BAND_TAGS = {
    'polar': ['c:is_cold', 'c:is_cold/overworld', 'c:is_snowy', 'cobblemon:is_cold', 'cobblemon:is_snowy'],
    'cold': ['c:is_cold', 'c:is_cold/overworld', 'cobblemon:is_cold'],
    'temperate': ['c:is_temperate', 'c:is_temperate/overworld', 'cobblemon:is_temperate'],
    'arid': ['c:is_hot', 'c:is_hot/overworld', 'c:is_dry', 'c:is_dry/overworld', 'cobblemon:is_arid'],
    'tropical': ['c:is_hot', 'c:is_hot/overworld', 'c:is_wet', 'c:is_wet/overworld', 'cobblemon:is_tropical'],
}
KIND_TAGS = {
    'forest': ['minecraft:is_forest', 'c:is_forest', 'cobblemon:is_forest'],
    'taiga': ['minecraft:is_taiga', 'c:is_taiga', 'c:is_coniferous_tree', 'cobblemon:is_taiga'],
    'jungle': ['minecraft:is_jungle', 'c:is_jungle', 'cobblemon:is_jungle'],
    'mountain': ['minecraft:is_mountain', 'c:is_mountain', 'cobblemon:is_mountain'],
    'hills': ['minecraft:is_hill', 'c:is_hill', 'cobblemon:is_hills'],
    'plains': ['c:is_plains', 'cobblemon:is_plains', 'cobblemon:is_grassland'],
    'plateau': ['c:is_plateau', 'cobblemon:is_plateau'],
    'desert': ['c:is_desert', 'c:is_sandy', 'cobblemon:is_desert', 'cobblemon:is_sandy'],
    'badlands': ['minecraft:is_badlands', 'c:is_badlands', 'cobblemon:is_badlands'],
    'savanna': ['minecraft:is_savanna', 'c:is_savanna', 'cobblemon:is_savanna'],
    'beach': ['minecraft:is_beach', 'c:is_beach', 'cobblemon:is_beach', 'cobblemon:is_coast'],
    'coast': ['cobblemon:is_coast'],
    'swamp': ['c:is_swamp', 'cobblemon:is_swamp'],
    'icy': ['c:is_icy', 'cobblemon:is_glacial'],
    'tundra': ['cobblemon:is_tundra'],
    'volcanic': ['cobblemon:is_volcanic'],
    'floral': ['c:is_flower_forest', 'cobblemon:is_floral'],
    'sparse': ['c:is_sparse_vegetation'],
    'dense': ['c:is_dense_vegetation'],
    'wet': ['c:is_wet'],
    'magical': ['cobblemon:is_magical'],
    'river': ['minecraft:is_river', 'c:is_river', 'cobblemon:is_river'],
}
STRUCT = {
    'default': ['mineshaft', 'stronghold', 'ruined_portal_standard'],
    'mountain': ['mineshaft', 'stronghold', 'ruined_portal_mountain'],
    'desert': ['mineshaft', 'stronghold', 'ruined_portal_desert'],
    'mesa': ['mineshaft_mesa', 'stronghold', 'ruined_portal_desert'],
    'jungle': ['mineshaft', 'stronghold', 'ruined_portal_jungle', 'jungle_temple'],
    'swamp': ['mineshaft', 'stronghold', 'ruined_portal_swamp'],
}


def land(id, band, kinds=(), structures='default', extra_structures=(), **kw):
    tags = ['minecraft:is_overworld'] + BAND_TAGS[band]
    for k in kinds: tags += KIND_TAGS[k]
    tags += ['minecraft:has_structure/' + x for x in STRUCT[structures] + list(extra_structures)]
    return biome(id, band=band, tags=list(dict.fromkeys(tags)), **kw)


def rock(*entries): return [(B + b if ':' not in b else b, w) for b, w in entries]


RT = 'realterra:'
LAKES, LOCAL, TOP = 1, 2, 10   # generation steps (see tools/biomes.py)
GRASS = B + 'grass_block'

# ---------------------------------------------------------------- polar
land('antarctic_ice_sheet', 'polar', ['icy'], base='snowy_plains', temperature=-0.7, downfall=0.4, precipitation=True,
     sky=0xC4D6EA, fog=0xE4ECF4, water=0x3B5F8A, water_fog=0x0E1E33,
     ground=dict(top=B + 'snow_block', patches=[('minecraft:surface', 0.3, 0.6, B + 'packed_ice'), ('minecraft:surface', 0.62, 1e6, B + 'blue_ice')],
                 under=B + 'packed_ice', underwater=B + 'packed_ice'),
     cliff=dict(palette=rock(('deepslate', 3), ('blackstone', 1)), wet=False, scree=False), veg=[], no_montane_rock=True)
land('antarctic_ice_shelf', 'polar', ['icy', 'coast'], base='snowy_beach', temperature=-0.7, downfall=0.4, precipitation=True,
     sky=0xC4D6EA, fog=0xDCE6F0, water=0x14284B, water_fog=0x050C1A,
     ground=dict(top=B + 'snow_block', patches=[('minecraft:surface', 0.35, 1e6, B + 'packed_ice')], under=B + 'packed_ice', underwater=B + 'packed_ice'),
     cliff=dict(palette=rock(('packed_ice', 3), ('blue_ice', 1)), wet=False, scree=False, slope=40), veg=[], no_montane_rock=True,
     extra_features=[(TOP, 'realterra:ice_shelf_body')])
land('antarctic_peninsula', 'polar', ['icy', 'mountain'], structures='mountain', base='frozen_peaks', temperature=-0.5, downfall=0.5, precipitation=True,
     sky=0xB8CCE2, fog=0xC9D8E8, water=0x2D4F70, water_fog=0x0B1A2A,
     ground=dict(top=B + 'snow_block', patches=[('minecraft:surface', -0.6, -0.35, B + 'gravel'), ('minecraft:surface', 0.4, 1e6, B + 'packed_ice')],
                 under=B + 'snow_block', underwater=B + 'gravel', beach=B + 'gravel'),
     cliff=dict(palette=rock(('deepslate', 3), ('stone', 2), ('blackstone', 1)), wet=False), veg=[], no_montane_rock=True)
land('siberian_tundra', 'polar', ['tundra', 'plains', 'sparse'], extra_structures=['igloo'], base='snowy_plains', temperature=0.0, downfall=0.4,
     precipitation=True, sky=0xA6BACF, fog=0xC2CACF, water=0x5E6E78, water_fog=0x1F262B, grass=0x8E9150, foliage=0x7C7A44,
     ground=dict(top=GRASS, patches=[('minecraft:surface', 0.3, 0.55, B + 'moss_block'), ('minecraft:surface', -0.7, -0.45, B + 'snow_block')],
                 under=B + 'dirt', underwater=B + 'gravel'),
     cliff=dict(palette=rock(('stone', 4), ('gravel', 1), ('andesite', 1)), wet=False),
     veg=['minecraft:patch_grass_taiga_2'], trees=[('dwarf_larch', 0.12, dict(clump=0.2))],
     # G4e (owner §7): flat wet tundra with ponds, as in Chukotka
     lakes=dict(rarity=3, barrier=B + 'grass_block'),
     plants=[(RT + 'tundra_shrub_rust', 3, 24, dict(clump=-0.1)), (RT + 'tundra_shrub_red', 2, 16, dict(clump=0.1, salt=41))],
     boulders=dict(rock=rock(('stone', 3), ('andesite', 1)), rarity=20), small_stones=10)
# Chukotka gets its tundra shrubs now that the blocks exist
BIOMES['chukotka_tundra']['plants'] = [(RT + 'tundra_shrub_rust', 4, 32, dict(clump=-0.2)), (RT + 'tundra_shrub_red', 3, 24, dict(clump=0.0, salt=17))]

# ---------------------------------------------------------------- cold
land('south_iceland_coast', 'cold', ['beach', 'sparse'], base='stony_shore', temperature=0.3, downfall=0.8, precipitation=True,
     sky=0x9AB0C4, fog=0xA9B6BC, water=0x4D6E68, water_fog=0x1A2826, grass=0x6F9A4E,
     ground=dict(top=B + 'moss_block', patches=[('minecraft:surface', 0.2, 1e6, GRASS)], under=B + 'dirt', underwater=RT + 'black_sand',
                 beach=RT + 'black_sand', beach_height=4),
     cliff=dict(palette=rock(('basalt', 3), ('smooth_basalt', 1), ('blackstone', 1), ('deepslate', 1)), wet=True, slope=42),
     veg=['minecraft:patch_grass_plain'], plants=[(B + 'moss_carpet', 3, 24, dict(clump=0.0))], waterfalls=1.5,
     # G4e (owner §7): no black rock blobs scattered over the grass (the boulders were every 10th chunk)
     boulders=None, montane_rock=B + 'basalt')
land('icelandic_highlands', 'cold', ['volcanic', 'hills', 'sparse'], structures='mountain', base='windswept_gravelly_hills', temperature=0.2,
     downfall=0.7, precipitation=True, sky=0x9DB2C6, fog=0xB4C0C8, water=0x5FB3C9, water_fog=0x1D4552, grass=0x6E9A52,
     ground=dict(top=B + 'moss_block', patches=[('minecraft:surface', 0.3, 0.55, B + 'coarse_dirt'), ('minecraft:surface', -0.6, -0.35, B + 'gravel')],
                 under=B + 'dirt', underwater=B + 'gravel'),
     cliff=dict(palette=rock(('basalt', 3), ('tuff', 2), ('blackstone', 1)), wet=True),
     veg=[], plants=[(B + 'moss_carpet', 4, 32, dict(clump=-0.2))], waterfalls=3,
     boulders=dict(rock=rock(('basalt', 3), ('tuff', 1)), rarity=12, moss=True), montane_rock=B + 'basalt')
land('patagonian_andes', 'cold', ['mountain'], structures='mountain', base='jagged_peaks', temperature=0.1, downfall=0.5, precipitation=True,
     sky=0x8DB0DC, fog=0xBFCCD8, water=0x6FC3C0, water_fog=0x24504F, grass=0x7FA05A, foliage=0x5E7F3E,
     ground=dict(top=B + 'gravel', patches=[('minecraft:surface', -0.2, 0.35, GRASS), ('minecraft:surface', 0.6, 1e6, B + 'snow_block')],
                 under=B + 'gravel', underwater=B + 'gravel'),
     cliff=dict(palette=rock(('granite', 4), ('stone', 2), ('diorite', 1)), wet=False, slope=40),
     veg=['minecraft:patch_grass_taiga'], trees=[('southern_beech', 0.8, dict(clump=0.0))], waterfalls=2,
     boulders=dict(rock=rock(('granite', 3), ('diorite', 1)), rarity=8), large_rocks=40, montane_rock=B + 'granite')
land('patagonian_steppe', 'cold', ['plains', 'sparse'], base='plains', temperature=0.4, downfall=0.2, precipitation=True,
     sky=0x93B6E0, fog=0xD6D2BC, water=0x7CC8C0, water_fog=0x2A4A47, grass=0xC9B860, foliage=0xA99E4E,
     ground=dict(top=GRASS, patches=[('minecraft:surface', 0.35, 0.6, B + 'coarse_dirt')], under=B + 'dirt', underwater=B + 'gravel'),
     cliff=dict(palette=rock(('andesite', 3), ('sandstone', 1)), wet=False),
     veg=['minecraft:patch_grass_plain'], plants=[(RT + 'golden_tall_grass', 6, 48, dict(clump=-0.25, scale=180)),
                                                 (RT + 'tundra_shrub_rust', 1, 8, dict(clump=0.2, salt=9))],
     lakes=dict(rarity=12, barrier=GRASS), boulders=dict(rock=rock(('andesite', 2), ('sandstone', 1)), rarity=24), small_stones=12)
land('fiordland', 'cold', ['forest', 'mountain', 'wet', 'dense'], structures='mountain', base='old_growth_spruce_taiga', temperature=0.4, downfall=1.0,
     precipitation=True, sky=0x7F99AF, fog=0x9AA8AE, water=0x10303A, water_fog=0x041015, grass=0x4F8A3E, foliage=0x3E6E30,
     ground=dict(top=B + 'moss_block', patches=[('minecraft:surface', 0.25, 0.6, B + 'podzol')], under=B + 'dirt', underwater=B + 'gravel'),
     cliff=dict(palette=rock(('stone', 3), ('andesite', 2), ('mossy_cobblestone', 2)), wet=True, slope=42),
     veg=['minecraft:patch_large_fern', 'minecraft:patch_grass_taiga'], trees=[('southern_beech', 6)],
     plants=[(B + 'moss_carpet', 3, 32, dict(clump=-0.3))], fallen_logs=(B + 'oak_log', 3), waterfalls=4,
     boulders=dict(rock=rock(('stone', 2), ('mossy_cobblestone', 2)), rarity=10, moss=True))
land('southern_alps', 'cold', ['mountain', 'hills'], structures='mountain', base='meadow', temperature=0.3, downfall=0.6, precipitation=True,
     sky=0x86AEDF, fog=0xC4D2DE, water=0x58B6D6, water_fog=0x1A4252, grass=0xA8A060, foliage=0x5E7F3E,
     ground=dict(top=GRASS, patches=[('minecraft:surface', 0.35, 0.6, B + 'gravel')], under=B + 'dirt', underwater=B + 'gravel'),
     cliff=dict(palette=rock(('stone', 3), ('andesite', 2), ('diorite', 1)), wet=False),
     veg=['minecraft:patch_grass_taiga'], trees=[('southern_beech', 1.5, dict(clump=-0.1))],
     plants=[(RT + 'golden_tall_grass', 4, 32, dict(clump=-0.1, scale=120))], waterfalls=2,
     boulders=dict(rock=rock(('stone', 2), ('diorite', 1)), rarity=10), large_rocks=60)
land('hokkaido_volcanic_plain', 'cold', ['volcanic', 'plains', 'floral'], base='meadow', temperature=0.4, downfall=0.6, precipitation=True,
     sky=0x8CB4E6, fog=0xD4D8D8, water=0x3F8FE0, water_fog=0x0E2F52, grass=0xB8B04E, foliage=0x7FA046,
     ground=dict(top=GRASS, patches=[('minecraft:surface', 0.35, 0.6, B + 'podzol')], under=B + 'dirt', underwater=B + 'gravel'),
     cliff=dict(palette=rock(('tuff', 3), ('basalt', 2), ('stone', 1)), wet=False),
     veg=['minecraft:patch_grass_plain'], trees=[('white_blossom', 0.4, dict(clump=0.15)), ('red_pine', 0.5, dict(clump=0.0, salt=5))],
     plants=[(RT + 'golden_tall_grass', 6, 48, dict(clump=-0.2, scale=200))],
     boulders=dict(rock=rock(('tuff', 2), ('basalt', 1)), rarity=20), montane_rock=B + 'tuff')
land('scandinavian_taiga', 'cold', ['taiga', 'forest'], extra_structures=['village_taiga'], base='taiga', temperature=0.25, downfall=0.8,
     precipitation=True, sky=0x8EB1D8, fog=0xB0C0CB, water=0x2B5A6E, water_fog=0x0C2430, grass=0x6A9450, foliage=0x55803F,
     ground=dict(top=B + 'podzol', patches=[('minecraft:surface', -0.3, 0.3, GRASS), ('minecraft:surface', 0.55, 1e6, B + 'moss_block')],
                 under=B + 'dirt', underwater=B + 'gravel'),
     cliff=dict(palette=rock(('stone', 4), ('andesite', 2), ('mossy_cobblestone', 1)), wet=True),
     veg=['minecraft:patch_grass_taiga', 'minecraft:patch_berry_common'],
     trees=[('spruce_fir', 5), ('birch', 0.6, dict(clump=0.2)), ('larch', 0.4, dict(clump=0.1, salt=11))],
     fallen_logs=(B + 'spruce_log', 4), boulders=dict(rock=rock(('stone', 3), ('mossy_cobblestone', 2), ('andesite', 1)), rarity=4, moss=True),
     large_rocks=30, small_stones=8)
# Round 2 B7, spec 3.2 (new): Black Forest. Dense dark spruce on rolling hills; clearings 40-100 blocks across
# (tools/biomes.py ZONES) are windthrow (felled and broken spruce trunks, stumps, young spruces) or flower meadows
# (cornflower, oxeye daisy, allium, lily of the valley, lone spruces).
FOREST, CLEAR = ('clearing', False), ('clearing', True)
WINDTHROW, MEADOW = ('windthrow', True), ('windthrow', False)
land('black_forest', 'cold', ['taiga', 'forest', 'dense', 'hills'], base='old_growth_spruce_taiga', temperature=0.3, downfall=0.85,
     precipitation=True, sky=0x84A8D0, fog=0xA4AEB4, water=0x2A4A4C, water_fog=0x0A1A1C, grass=0x4E7A3A, foliage=0x3A6430,
     ground=dict(top=B + 'podzol', patches=[('minecraft:surface', 0.45, 1e6, B + 'moss_block'), ('minecraft:surface', -0.65, -0.42, B + 'coarse_dirt'),
                                            ('minecraft:surface', -0.25, 0.1, GRASS)], under=B + 'dirt', underwater=B + 'gravel'),
     cliff=dict(palette=rock(('granite', 3), ('stone', 2), ('mossy_cobblestone', 1)), wet=True),
     veg=['minecraft:patch_berry_common'],
     trees=[('spruce_tall', 3, dict(zones=[FOREST])), ('spruce_medium', 3, dict(zones=[FOREST])), ('spruce_small', 1.5, dict(zones=[FOREST])),
            ('spruce_small', 1.2, dict(zones=[CLEAR, WINDTHROW], tag='regrowth')),
            ('spruce_medium', 0.12, dict(zones=[CLEAR, MEADOW], tag='meadow'))],
     plants=[(B + 'fern', 5, 24, dict(zones=[FOREST])), (B + 'large_fern', 1.5, 12, dict(zones=[FOREST])),
             (B + 'moss_carpet', 2, 24, dict(clump=0.1, salt=5)), (B + 'brown_mushroom', 0.6, 6, dict(zones=[FOREST])),
             (B + 'short_grass', 6, 32, dict(zones=[CLEAR])),
             (B + 'cornflower', 3, 40, dict(zones=[CLEAR, MEADOW], clump=0.0, salt=61, scale=24)),
             (B + 'oxeye_daisy', 3, 40, dict(zones=[CLEAR, MEADOW], clump=0.0, salt=62, scale=24)),
             (B + 'allium', 2, 32, dict(zones=[CLEAR, MEADOW], clump=0.1, salt=63, scale=24)),
             (B + 'lily_of_the_valley', 2, 32, dict(zones=[CLEAR, MEADOW], clump=0.1, salt=64, scale=24))],
     # spruce wood only; windthrow: many felled trunks, broken trunks and stumps per chunk
     fallen_logs=(B + 'spruce_log', 1, dict(zones=[CLEAR, WINDTHROW], count=3)),
     boulders=dict(rock=rock(('granite', 3), ('mossy_cobblestone', 2)), rarity=6, moss=True))
# Round 2 B7, spec 3.2 (new): Karelian Birch Forest. Low rolling land with many small lakes and glacier-rounded granite
# (the owner's `dome` rock type); birch leaf colours in large patches: fresh birch, early-autumn gold birch_gold.
GOLD = ('gold', True)
land('karelian_birch_forest', 'cold', ['forest', 'plains', 'wet'], base='birch_forest', temperature=0.3, downfall=0.7, precipitation=True,
     sky=0x8DB4E2, fog=0xBCCCD8, water=0x3F76C4, water_fog=0x0E2A4A, grass=0x7FAE56, foliage=0x7EA84A,
     ground=dict(top=GRASS, patches=[('minecraft:surface', 0.35, 0.6, B + 'coarse_dirt'), ('minecraft:surface', -0.7, -0.45, B + 'moss_block')],
                 under=B + 'dirt', underwater=B + 'sand'),
     cliff=dict(palette=rock(('granite', 3), ('stone', 1)), wet=False),
     veg=['minecraft:patch_grass_taiga', 'minecraft:patch_berry_common'],
     trees=[('birch', 2.5, dict(zones=[('gold', False)])), ('birch_gold', 2.5, dict(zones=[GOLD])), ('spruce_small', 0.6, dict(clump=0.1, salt=9))],
     plants=[(B + 'fern', 3, 16, dict(clump=-0.2, salt=3)), (B + 'short_grass', 5, 32),
             (B + 'lily_of_the_valley', 1, 12, dict(clump=0.2, salt=7))],
     lakes=dict(rarity=5, barrier=GRASS), fallen_logs=(B + 'birch_log', 6),
     boulders=dict(rock=rock(('granite', 1)), rarity=10))
land('patagonian_forest', 'cold', ['forest', 'wet'], base='forest', temperature=0.35, downfall=0.85, precipitation=True,
     sky=0x8AAAD0, fog=0xB0BEC4, water=0x3E7A84, water_fog=0x112E33, grass=0x5C8E44, foliage=0x4A7434,
     ground=dict(top=B + 'moss_block', patches=[('minecraft:surface', -0.4, 0.3, GRASS)], under=B + 'dirt', underwater=B + 'gravel'),
     cliff=dict(palette=rock(('stone', 3), ('andesite', 2), ('mossy_cobblestone', 1)), wet=True),
     veg=['minecraft:patch_large_fern'], trees=[('southern_beech', 5), ('larch', 0.8, dict(clump=0.1))],
     plants=[(B + 'moss_carpet', 3, 32, dict(clump=-0.3))], fallen_logs=(B + 'oak_log', 3),
     boulders=dict(rock=rock(('stone', 2), ('mossy_cobblestone', 2)), rarity=10, moss=True))

# ---------------------------------------------------------------- temperate
land('takachiho_gorge', 'temperate', ['forest', 'wet'], base='forest', temperature=0.7, downfall=0.85, precipitation=True,
     sky=0x86AEE0, fog=0xC4D4CC, water=0x1E8C6E, water_fog=0x0A3328, grass=0x5FA040, foliage=0x4E9030,
     ground=dict(top=GRASS, patches=[('minecraft:surface', 0.35, 1e6, B + 'moss_block')], under=B + 'dirt', underwater=B + 'gravel'),
     cliff=dict(palette=rock(('basalt', 3), ('smooth_basalt', 1), ('andesite', 2)), wet=True, slope=42),
     veg=['minecraft:patch_grass_forest', 'minecraft:patch_large_fern'],
     trees=[('japanese_cedar', 2.5), ('japanese_maple', 1.5, dict(clump=-0.1)), ('red_pine', 0.2)],
     plants=[(B + 'moss_carpet', 2, 24, dict(clump=0.0))], fallen_logs=(B + 'spruce_log', 6), waterfalls=4,
     boulders=dict(rock=rock(('basalt', 2), ('andesite', 2)), rarity=12, moss=True), montane_rock=B + 'basalt')
land('japanese_ginkgo_forest', 'temperate', ['forest'], base='birch_forest', temperature=0.7, downfall=0.7, precipitation=True,
     sky=0x93B6E2, fog=0xE8D49A, water=0x4A86C8, water_fog=0x10263B, grass=0x9EB04C, foliage=0xD8B830,
     ground=dict(top=GRASS, patches=[('minecraft:surface', 0.2, 0.6, B + 'podzol')], under=B + 'dirt', underwater=B + 'gravel'),
     cliff=dict(palette=rock(('stone', 3), ('andesite', 2)), wet=False),
     veg=['minecraft:patch_grass_forest'], trees=[('ginkgo', 4)],
     plants=[(RT + 'fallen_gold_leaves', 8, 64, dict(clump=-0.35, scale=48))], fallen_logs=(B + 'oak_log', 8),
     boulders=dict(rock=rock(('stone', 2), ('andesite', 1)), rarity=24), small_stones=10)
# Round 2 B7, spec 3.3 (new): Sagano Bamboo Grove. Gentle hills; realterra:bamboo_grove places the 20-30 block bamboo
# stands, the canopy leaves and the coarse dirt / gravel / moss paths; streams with mossy boulders (rivers, owner rocks).
land('sagano_bamboo_grove', 'temperate', ['forest', 'dense', 'wet'], base='bamboo_jungle', temperature=0.7, downfall=0.9, precipitation=True,
     sky=0x9CC0E0, fog=0xC8DCC8, water=0x4FA0B0, water_fog=0x123A40, grass=0x76B04A, foliage=0x6AA83E,
     ground=dict(top=B + 'podzol', patches=[('minecraft:surface', 0.3, 1e6, B + 'moss_block'), ('minecraft:surface', -0.7, -0.4, GRASS)],
                 under=B + 'dirt', underwater=B + 'gravel'),
     cliff=dict(palette=rock(('stone', 3), ('mossy_cobblestone', 2), ('andesite', 1)), wet=True),
     veg=[], extra_features=[(9, 'realterra:bamboo_grove')],
     trees=[('red_pine', 0.06, dict(clump=0.3, salt=13))],
     plants=[(B + 'fern', 4, 24, dict(clump=-0.2, salt=3)), (B + 'moss_carpet', 3, 24, dict(clump=0.0, salt=5))],
     boulders=dict(rock=rock(('stone', 2), ('mossy_cobblestone', 2)), rarity=10, moss=True))
# Round 2 B7, spec 3.3 (new): Alabaster Coast (Etretat). A grassy plateau lifted sharply at the coast into white chalk
# cliffs 30-80 tall (plateau archetype with a hard land mask); chalk mixed with diorite and white concrete, flint bands
# (andesite, tuff) every 5-10 blocks; a cliff coast (no beach); owner rocks: sea stacks, arches, boulders.
CHALK_STRATA = [(B + 'calcite', 6), (B + 'andesite', 1), (B + 'white_concrete', 5), (B + 'diorite', 2), (B + 'calcite', 3), (B + 'tuff', 1),
                (B + 'calcite', 4), (B + 'white_concrete', 3), (B + 'andesite', 1), (B + 'diorite', 3), (B + 'calcite', 5), (B + 'tuff', 1)]
land('alabaster_coast', 'temperate', ['plains', 'coast', 'floral'], base='plains', temperature=0.6, downfall=0.7, precipitation=True,
     sky=0x8FB8E6, fog=0xD4DEE6, water=0x3FA8A8, water_fog=0x0F3A3A, grass=0x79AE4E, foliage=0x5E9A3E,
     ground=dict(top=GRASS, top_depth=1, patches=[('minecraft:surface', 0.45, 0.65, B + 'coarse_dirt')], under=B + 'coarse_dirt',
                 underwater=B + 'gravel', beach=B + 'gravel'),
     cliff=dict(strata=CHALK_STRATA, wet=False, slope=40),
     veg=['minecraft:patch_grass_plain'],
     trees=[('broadleaf_forest', 0.08, dict(clump=0.25, salt=21))],
     plants=[(B + 'poppy', 2, 24, dict(clump=0.1, salt=31)), (B + 'oxeye_daisy', 2, 24, dict(clump=0.1, salt=32)),
             (B + 'cornflower', 2, 24, dict(clump=0.1, salt=33)), (B + 'short_grass', 4, 32)])
land('japanese_lily_fields', 'temperate', ['plains', 'floral', 'hills'], base='flower_forest', temperature=0.7, downfall=0.8, precipitation=True,
     sky=0x9CB6D4, fog=0xBFC3C6, water=0x4A7FB0, water_fog=0x13243A, grass=0x6EA448, foliage=0x5C9038,
     ground=dict(top=GRASS, patches=[], under=B + 'dirt', underwater=B + 'gravel'),
     cliff=dict(palette=rock(('stone', 3), ('tuff', 2)), wet=False),
     veg=['minecraft:patch_grass_plain'], trees=[('japanese_maple', 0.4, dict(clump=0.1))],
     plants=[(RT + 'red_spider_lily', 10, 64, dict(clump=-0.15, scale=110))],
     boulders=dict(rock=rock(('stone', 2), ('tuff', 1)), rarity=30), small_stones=12)
land('rocky_mountain_geyser_basin', 'temperate', ['volcanic', 'plains', 'sparse'], base='meadow', temperature=0.5, downfall=0.4, precipitation=True,
     sky=0x8DB4E8, fog=0xD8DEE2, water=0x4A9BD8, water_fog=0x123049, grass=0x9AA560, foliage=0x6F8C44,
     ground=dict(top=B + 'coarse_dirt', patches=[('minecraft:surface', -0.15, 0.25, B + 'calcite'), ('minecraft:surface', 0.25, 0.5, B + 'white_terracotta'),
                                               ('minecraft:surface', -0.7, -0.35, GRASS)], under=B + 'calcite', underwater=B + 'calcite'),
     cliff=dict(palette=rock(('calcite', 2), ('diorite', 2), ('tuff', 1)), wet=False),
     veg=[], trees=[('lodgepole_pine', 2, dict(clump=0.25, scale=128))], extra_features=[(TOP, 'realterra:hot_spring')],
     surface_also=['realterra:rocky_mountain_hot_spring'], montane_rock=B + 'diorite')
land('rocky_mountain_hot_spring', 'temperate', ['volcanic', 'sparse'], base='meadow', temperature=0.5, downfall=0.4, precipitation=True,
     sky=0x8DB4E8, fog=0xD8DEE2, water=0x1FA9E5, water_fog=0x0B4A6A, grass=0x9AA560, foliage=0x6F8C44,
     ground=BIOMES['rocky_mountain_geyser_basin']['ground'], cliff=BIOMES['rocky_mountain_geyser_basin']['cliff'],
     veg=[], extra_features=[(TOP, 'realterra:hot_spring')], sub_biome=True)
land('rocky_mountain_lakes', 'temperate', ['mountain', 'forest', 'taiga'], structures='mountain', base='taiga', temperature=0.4, downfall=0.6,
     precipitation=True, sky=0x7FAEEA, fog=0xC6D6E4, water=0x2F7FD8, water_fog=0x0B2547, grass=0x6E9A52, foliage=0x55803F,
     ground=dict(top=GRASS, patches=[('minecraft:surface', 0.3, 0.6, B + 'podzol')], under=B + 'dirt', underwater=B + 'gravel', beach=B + 'gravel', beach_height=1),
     cliff=dict(palette=rock(('granite', 3), ('stone', 2), ('andesite', 1)), wet=False, slope=42),
     veg=['minecraft:patch_grass_taiga'], trees=[('spruce_fir', 3), ('lodgepole_pine', 1)], fallen_logs=(B + 'spruce_log', 4),
     lakes=dict(rarity=3, barrier=B + 'gravel'), waterfalls=3,
     boulders=dict(rock=rock(('granite', 2), ('stone', 2)), rarity=8), large_rocks=50, montane_rock=B + 'granite')
land('northern_california_redwoods', 'temperate', ['forest', 'taiga', 'dense', 'wet'], base='old_growth_spruce_taiga', temperature=0.6, downfall=0.9,
     precipitation=True, sky=0x9AB8DC, fog=0xE6D3A3, water=0x3D6E8A, water_fog=0x10222E, grass=0x5E8C40, foliage=0x4A7A34,
     ground=dict(top=B + 'podzol', patches=[('minecraft:surface', -0.3, 0.25, B + 'coarse_dirt'), ('minecraft:surface', 0.5, 1e6, GRASS)],
                 under=B + 'rooted_dirt', underwater=B + 'gravel'),
     cliff=dict(palette=rock(('stone', 3), ('andesite', 2)), wet=True),
     veg=['minecraft:patch_large_fern', 'minecraft:patch_grass_taiga'], trees=[('coast_redwood', 0.7), ('spruce_fir', 0.6)],
     plants=[(B + 'fern', 6, 48, dict(clump=-0.4))], fallen_logs=(RT + 'redwood_log', 4),
     boulders=dict(rock=rock(('stone', 2), ('mossy_cobblestone', 1)), rarity=20, moss=True))
AUTUMN = [('autumn_red', 1.0), ('autumn_orange', 1.0, dict(clump=-0.2, salt=3)), ('autumn_gold', 1.0, dict(clump=-0.2, salt=8))]
land('guilin_karst', 'temperate', ['forest', 'hills', 'wet'], base='forest', temperature=0.7, downfall=0.8, precipitation=True,
     sky=0x9BB8D6, fog=0xC9D3D0, water=0x3C8C5A, water_fog=0x123620, grass=0x7FA048, foliage=0x4F9A35,
     ground=dict(top=GRASS, patches=[('minecraft:surface', 0.45, 1e6, B + 'moss_block')], under=B + 'dirt', underwater=B + 'gravel'),
     cliff=dict(palette=rock(('stone', 3), ('calcite', 1), ('diorite', 1)), wet=True, slope=42),
     veg=['minecraft:patch_grass_forest'], trees=AUTUMN, plants=[(RT + 'fallen_red_leaves', 3, 32, dict(clump=0.0)),
                                                                (RT + 'fallen_gold_leaves', 3, 32, dict(clump=0.0, salt=23))],
     fallen_logs=(B + 'dark_oak_log', 6), boulders=dict(rock=rock(('stone', 2), ('calcite', 1)), rarity=20, moss=True))
land('wulingyuan_pillars', 'temperate', ['forest', 'mountain', 'dense', 'magical'], structures='mountain', base='forest', temperature=0.7, downfall=0.9,
     precipitation=True, sky=0xA8BCCF, fog=0xE0E4E6, water=0x3E8A78, water_fog=0x12302A, grass=0x5E9A3E, foliage=0x4A8A30,
     ground=dict(top=GRASS, patches=[('minecraft:surface', 0.35, 1e6, B + 'moss_block')], under=B + 'dirt', underwater=B + 'gravel'),
     cliff=dict(palette=rock(('stone', 3), ('andesite', 2), ('sandstone', 1)), wet=True, slope=42),
     veg=['minecraft:patch_grass_forest', 'minecraft:patch_large_fern'],
     trees=[('red_pine', 1.5), ('japanese_cedar', 1), ('jungle_small', 1.5)], waterfalls=2,
     boulders=dict(rock=rock(('stone', 2), ('sandstone', 1)), rarity=16, moss=True))
land('sichuan_travertine_lakes', 'temperate', ['forest', 'wet'], base='forest', temperature=0.6, downfall=0.8, precipitation=True,
     sky=0x8EB4E4, fog=0xCAD6D8, water=0x2FD3D0, water_fog=0x0E5E5C, grass=0x7A9E48, foliage=0xC08A30,
     ground=dict(top=GRASS, patches=[('minecraft:surface', 0.4, 1e6, B + 'calcite')], under=B + 'dirt', underwater=B + 'calcite'),
     cliff=dict(palette=rock(('calcite', 3), ('diorite', 2)), wet=True),
     veg=['minecraft:patch_grass_forest'], trees=AUTUMN + [('larch', 0.8, dict(clump=0.1, salt=31))],
     extra_features=[(TOP, 'realterra:travertine_pools')], fallen_logs=(B + 'dark_oak_log', 6), waterfalls=1.5,
     boulders=dict(rock=rock(('calcite', 2), ('diorite', 1)), rarity=20), montane_rock=B + 'diorite')

# ---------------------------------------------------------------- arid
land('namib_coast', 'arid', ['desert', 'beach'], structures='desert', base='desert', temperature=1.6, downfall=0.0, precipitation=False,
     sky=0xB9CCE0, fog=0xD9D4C9, water=0x2A6F8A, water_fog=0x0B2630,
     ground=dict(top=B + 'red_sand', top_depth=3, patches=[('minecraft:surface', -0.2, 0.25, B + 'sand'), ('minecraft:surface', 0.5, 0.85, B + 'gravel')],
                 under=B + 'red_sandstone', underwater=B + 'sand'),
     cliff=dict(palette=rock(('red_sandstone', 1)), wet=False, scree=False, dune=True), veg=[], no_montane_rock=True,
     trees=[('dead_acacia', 0.03, dict(clump=0.3, salt=23))], plants=[(B + 'dead_bush', 0.5, 4, dict(clump=0.0, salt=19))])
land('maranhao_dunes', 'arid', ['desert', 'beach'], structures='desert', base='beach', temperature=1.4, downfall=0.6, precipitation=True,
     sky=0x86B6EA, fog=0xDDE8EE, water=0x21D1C6, water_fog=0x0B5A55,
     ground=dict(top=RT + 'white_sand', top_depth=3, patches=[], under=B + 'sandstone', underwater=RT + 'white_sand'),
     cliff=dict(palette=rock(('calcite', 1)), wet=False, scree=False, dune=True), veg=[], no_montane_rock=True,
     # G4c: sand shores round the lagoons, no grass ring
     plants=[])
TUWAIQ_STRATA = [(B + 'orange_terracotta', 5), (B + 'yellow_terracotta', 3), (B + 'white_terracotta', 2), (B + 'sandstone', 3),
                 (B + 'orange_terracotta', 3), (B + 'white_terracotta', 1), (B + 'yellow_terracotta', 2)]
land('tuwaiq_escarpment', 'arid', ['desert', 'plateau'], structures='desert', base='badlands', temperature=2.0, downfall=0.0, precipitation=False,
     sky=0xC6CEDA, fog=0xD9C29A, water=0x3D8EA8, water_fog=0x0F2F3A,
     ground=dict(top=B + 'sand', patches=[('minecraft:surface', 0.25, 0.55, B + 'coarse_dirt'), ('minecraft:surface', -0.6, -0.35, B + 'gravel')],
                 under=B + 'sandstone', underwater=B + 'sand'),
     cliff=dict(strata=TUWAIQ_STRATA, wet=False, slope=40), veg=[], boulders=dict(rock=rock(('sandstone', 2), ('orange_terracotta', 1)), rarity=30),
     trees=[('umbrella_acacia', 0.03)], plants=[(B + 'dead_bush', 0.5, 4, dict(clump=0.0, salt=13))])
land('najd_rocky_desert', 'arid', ['desert', 'sparse'], structures='desert', base='desert', temperature=2.0, downfall=0.0, precipitation=False,
     sky=0xC6CEDA, fog=0xD9C29A, water=0x3D8EA8, water_fog=0x0F2F3A, grass=0xBFB755, foliage=0xAEA42A,
     ground=dict(top=B + 'gravel', patches=[('minecraft:surface', 0.2, 0.5, B + 'coarse_dirt'), ('minecraft:surface', -0.55, -0.25, B + 'red_sand')],
                 under=B + 'gravel', underwater=B + 'gravel'),
     cliff=dict(palette=rock(('granite', 3), ('red_sandstone', 2)), wet=False),
     veg=[], trees=[('umbrella_acacia', 0.06)], boulders=dict(rock=rock(('granite', 3), ('red_sandstone', 1)), rarity=6), large_rocks=20,
     plants=[(B + 'dead_bush', 0.6, 4, dict(clump=0.0, salt=13))])
land('hejaz_wadis', 'arid', ['desert'], structures='desert', base='desert', temperature=2.0, downfall=0.0, precipitation=False,
     sky=0xA8C4E6, fog=0xE2D0A8, water=0x3D9DB8, water_fog=0x0D3B47, grass=0xBFB755, foliage=0xAEA42A,
     ground=dict(top=B + 'sand', patches=[('minecraft:surface', 0.25, 0.6, B + 'coarse_dirt')], under=B + 'sandstone', underwater=B + 'sand'),
     cliff=dict(palette=rock(('red_sandstone', 3), ('orange_terracotta', 1)), wet=False, slope=40),
     veg=[], trees=[('umbrella_acacia', 0.25), ('date_palm', 0.5, dict(clump=0.15, scale=80))],
     plants=[(B + 'dead_bush', 0.6, 4, dict(clump=0.0, salt=13)), (B + 'short_grass', 3, 16, dict(near_water=4))],
     boulders=dict(rock=rock(('red_sandstone', 2), ('orange_terracotta', 1)), rarity=16))
MOAB_STRATA = [(B + 'red_sandstone', 5), (B + 'orange_terracotta', 3), (B + 'red_terracotta', 3), (B + 'red_sandstone', 3),
               (B + 'sandstone', 1), (B + 'orange_terracotta', 2), (B + 'red_terracotta', 2)]
land('moab_red_rock_country', 'arid', ['badlands', 'plateau'], structures='mesa', base='badlands', temperature=2.0, downfall=0.0, precipitation=False,
     sky=0x7FAEEA, fog=0xE6C3A0, water=0x4F7F4A, water_fog=0x1E3B1C, grass=0x9E8F54, foliage=0x7F8A4A,
     ground=dict(top=B + 'red_sand', patches=[('minecraft:surface', 0.25, 0.6, B + 'coarse_dirt')], under=B + 'red_sandstone', underwater=B + 'red_sand'),
     cliff=dict(strata=MOAB_STRATA, wet=False, slope=40),
     veg=['minecraft:patch_dead_bush_badlands'], trees=[('juniper', 0.5, dict(clump=0.0))],
     plants=[(RT + 'dry_grass', 2, 16, dict(clump=-0.1, salt=7))],
     boulders=dict(rock=rock(('red_sandstone', 2), ('orange_terracotta', 1)), rarity=24))
BUNGLE_STRATA = [(B + 'orange_terracotta', 4), (B + 'black_terracotta', 2), (B + 'orange_terracotta', 3), (B + 'black_terracotta', 1),
                 (B + 'orange_terracotta', 5), (B + 'black_terracotta', 2)]
land('bungle_bungle_range', 'arid', ['badlands', 'sparse'], structures='mesa', base='badlands', temperature=2.0, downfall=0.1, precipitation=False,
     sky=0x86B0E6, fog=0xE6C79A, water=0x4AA0B0, water_fog=0x103A40, grass=0xB5A55A, foliage=0x9E9A4A,
     ground=dict(top=B + 'red_sand', patches=[('minecraft:surface', -0.2, 0.3, GRASS)], under=B + 'red_sandstone', underwater=B + 'red_sand'),
     cliff=dict(strata=BUNGLE_STRATA, wet=False, slope=40, amplitude=4.0),
     veg=[], trees=[('fan_palm', 0.12, dict(clump=0.1, salt=31))],
     plants=[(RT + 'spinifex', 4, 32, dict(clump=-0.3)), (RT + 'dry_grass', 2, 16, dict(clump=0.0, salt=5))])
HAMERSLEY_STRATA = [(B + 'red_terracotta', 2), (B + 'brown_terracotta', 1), (B + 'red_terracotta', 2), (B + 'granite', 1),
                    (B + 'brown_terracotta', 2), (B + 'red_terracotta', 1)]
land('hamersley_gorges', 'arid', ['badlands'], structures='mesa', base='badlands', temperature=2.0, downfall=0.1, precipitation=False,
     sky=0x86B0E6, fog=0xE2BE94, water=0x3FC7C5, water_fog=0x0F4A48, grass=0xB5A55A, foliage=0x9E9A4A,
     ground=dict(top=B + 'red_sand', patches=[('minecraft:surface', 0.25, 0.6, B + 'coarse_dirt')], under=B + 'red_sandstone', underwater=B + 'red_sand'),
     cliff=dict(strata=HAMERSLEY_STRATA, wet=False, slope=40, amplitude=3.0),
     veg=[], trees=[('eucalyptus', 0.3, dict(clump=0.0))], plants=[(RT + 'spinifex', 4, 32, dict(clump=-0.3))], waterfalls=1)
land('exmouth_peninsula', 'arid', ['desert', 'beach', 'sparse'], structures='desert', base='desert', temperature=2.0, downfall=0.1, precipitation=False,
     sky=0x86B6EA, fog=0xE6D6B4, water=0x3BD0D6, water_fog=0x0F5054,
     ground=dict(top=B + 'sand', patches=[('minecraft:surface', 0.3, 0.6, B + 'coarse_dirt')], under=B + 'sandstone', underwater=B + 'sand'),
     cliff=dict(palette=rock(('calcite', 3), ('orange_terracotta', 1)), wet=False, slope=40),
     veg=[], trees=[('eucalyptus_white', 0.06, dict(clump=0.1))],
     plants=[(RT + 'spinifex', 2, 16, dict(clump=0.0)), (B + 'dead_bush', 0.4, 4, dict(clump=0.1, salt=11))])
land('socotra_highlands', 'arid', ['plateau', 'sparse', 'magical'], structures='mountain', base='savanna_plateau', temperature=1.6, downfall=0.2,
     precipitation=False, sky=0xB4BEDC, fog=0xD8CCE0, water=0x4A9AB8, water_fog=0x123040, grass=0xA8A060, foliage=0x8A9A4A,
     ground=dict(top=B + 'coarse_dirt', patches=[('minecraft:surface', 0.25, 0.6, B + 'gravel'), ('minecraft:surface', -0.6, -0.35, GRASS)],
                 under=B + 'coarse_dirt', underwater=B + 'gravel'),
     cliff=dict(palette=rock(('diorite', 3), ('calcite', 2), ('stone', 1)), wet=False, slope=40),
     veg=[], trees=[('dragons_blood', 0.7, dict(clump=-0.1)), ('frankincense', 0.4, dict(clump=0.0, salt=17))],
     plants=[(RT + 'dry_grass', 4, 24, dict(clump=-0.2)), (B + 'dead_bush', 0.6, 4, dict(clump=0.0, salt=13)),
             (RT + 'succulent_shrub', 2, 12, dict(clump=0.0, salt=11))],
     boulders=dict(rock=rock(('diorite', 2), ('calcite', 1)), rarity=12), montane_rock=B + 'diorite')
land('socotra_coast', 'arid', ['beach', 'sparse'], structures='desert', base='beach', temperature=1.6, downfall=0.2, precipitation=False,
     sky=0x9EC0E6, fog=0xDCD4E4, water=0x2FCFD0, water_fog=0x0D5050,
     # rocky limestone (calcite) and diorite coast: stony ground, outcrops and boulders, white sand only on the beach
     ground=dict(top=B + 'coarse_dirt', patches=[('minecraft:surface', 0.25, 0.6, B + 'stone'), ('minecraft:surface', -0.6, -0.3, B + 'calcite'),
                                              ('minecraft:surface', 0.6, 1.0, B + 'diorite'), ('minecraft:surface', -0.3, -0.05, RT + 'white_sand')],
                 under=B + 'diorite', underwater=RT + 'white_sand'),
     cliff=dict(palette=rock(('calcite', 3), ('diorite', 3), ('stone', 1)), wet=False, slope=28),
     boulders=dict(rock=rock(('calcite', 2), ('diorite', 2), ('stone', 1)), rarity=3, max_size=6), large_rocks=14,
     veg=['minecraft:patch_dead_bush'],
     trees=[('dragons_blood', 0.45, dict(clump=-0.2, scale=120)), ('frankincense', 0.9, dict(clump=-0.1, salt=17))],
     plants=[(B + 'cactus', 1.2, 10, dict(clump=0.2, salt=5, spread=3)), (RT + 'dry_grass', 5, 28, dict(clump=-0.3)),
             (RT + 'succulent_shrub', 3, 16, dict(clump=-0.1, salt=11)), (RT + 'spinifex', 2, 12, dict(clump=0.1))])
# round 2 island biomes (Part B 1.10): placed only by the island system (IslandField)
land('azores_volcanic_islands', 'temperate', ['volcanic', 'coast', 'wet'], base='meadow', temperature=0.7, downfall=0.85, precipitation=True,
     sky=0x86AEE0, fog=0xC4D2DC, water=0x2E6FD0, water_fog=0x0A2448, grass=0x5FA848, foliage=0x4E9A3C,
     # green eroded volcano: grass, moss and podzol; black sand and pebbles at the coast; basalt and tuff sea cliffs
     ground=dict(top=GRASS, patches=[('minecraft:surface', 0.3, 0.6, B + 'moss_block'), ('minecraft:surface', -0.6, -0.35, B + 'podzol')],
                 under=B + 'dirt', underwater=RT + 'black_sand', beach=RT + 'black_sand', beach_height=3),
     cliff=dict(palette=rock(('basalt', 3), ('tuff', 2), ('blackstone', 1)), wet=True, slope=38),
     veg=['minecraft:patch_large_fern', 'minecraft:patch_grass_forest'], waterfalls=1.5,
     trees=[('japanese_cedar', 0.6, dict(clump=0.25))],
     plants=[(B + 'moss_carpet', 3, 20, dict(clump=0.1)), (B + 'fern', 6, 32, dict(clump=-0.2, salt=3))],
     boulders=dict(rock=rock(('basalt', 2), ('tuff', 1)), rarity=14, moss=True), montane_rock=B + 'tuff')
land('aeolian_volcanic_islands', 'arid', ['volcanic', 'coast', 'sparse'], base='stony_shore', temperature=1.2, downfall=0.3, precipitation=True,
     sky=0x9CB8E4, fog=0xD6D2CC, water=0x2A62C8, water_fog=0x0A2044, grass=0xA4A458, foliage=0x8C9448,
     # young dark cone: black sand, basalt and gravel high up, coarse dirt and sparse grass low down, pale tuff patches
     ground=dict(top=B + 'coarse_dirt', patches=[('minecraft:surface', 0.15, 0.55, GRASS), ('minecraft:surface', -0.55, -0.3, B + 'tuff'),
                                              ('minecraft:surface', 0.7, 1.0, B + 'calcite')],
                 under=B + 'basalt', underwater=RT + 'black_sand', beach=RT + 'black_sand', beach_height=3),
     cliff=dict(palette=rock(('basalt', 3), ('blackstone', 2), ('smooth_basalt', 1), ('tuff', 1)), wet=False, slope=30),
     veg=['minecraft:patch_dead_bush'], montane_rock=B + 'basalt',
     plants=[(RT + 'dry_grass', 4, 24, dict(clump=-0.2))],
     boulders=dict(rock=rock(('basalt', 2), ('blackstone', 1)), rarity=10))
land('sahel_scrub', 'arid', ['savanna', 'sparse'], extra_structures=['village_savanna'], base='savanna', temperature=1.8, downfall=0.1,
     precipitation=False, sky=0xA9C2E2, fog=0xE6D4AC, water=0x44A0C8, water_fog=0x0C344A, grass=0xC8B45A, foliage=0xA8A050,
     ground=dict(top=GRASS, patches=[('minecraft:surface', 0.2, 0.5, B + 'sand'), ('minecraft:surface', -0.55, -0.3, B + 'coarse_dirt')],
                 under=B + 'dirt', underwater=B + 'sand'),
     cliff=dict(palette=rock(('sandstone', 2), ('granite', 1)), wet=False),
     veg=['minecraft:patch_grass_savanna'], trees=[('umbrella_acacia', 0.3)], plants=[(RT + 'golden_tall_grass', 2, 24, dict(clump=0.0))])
land('kimberley_scrubland', 'arid', ['savanna', 'sparse'], base='savanna', temperature=2.0, downfall=0.2, precipitation=False,
     sky=0x86B0E6, fog=0xE2C29A, water=0x4AA0B0, water_fog=0x103A40, grass=0xB5A55A, foliage=0x9E9A4A,
     ground=dict(top=B + 'red_sand', patches=[('minecraft:surface', -0.3, 0.2, GRASS)], under=B + 'red_sandstone', underwater=B + 'red_sand'),
     cliff=dict(palette=rock(('red_sandstone', 3), ('granite', 1)), wet=False),
     veg=[], trees=[('eucalyptus', 0.4)], plants=[(RT + 'spinifex', 5, 32, dict(clump=-0.3))],
     boulders=dict(rock=rock(('red_sandstone', 2), ('granite', 1)), rarity=20))

# ---------------------------------------------------------------- tropical
land('menabe_baobab_plains', 'tropical', ['savanna', 'plains', 'sparse'], base='savanna', temperature=1.8, downfall=0.3, precipitation=True,
     sky=0x93B8E6, fog=0xE6CFA8, water=0x5CA0B8, water_fog=0x173440, grass=0xB8A85A, foliage=0x9E9A4A,
     # G4e (owner §7: a dry flat red plain): red laterite (red sand) over half the ground, dry grass between
     ground=dict(top=GRASS, patches=[('minecraft:surface', -1e6, -0.05, B + 'red_sand'), ('minecraft:surface', 0.3, 0.6, B + 'coarse_dirt')],
                 under=B + 'red_sand', underwater=B + 'red_sand'),
     cliff=dict(palette=rock(('red_sandstone', 1)), wet=False),
     veg=['minecraft:patch_grass_savanna'], trees=[('baobab', 0.45, dict(clump=-0.2))], plants=[(RT + 'spinifex', 2, 16, dict(clump=0.1))])
land('malagasy_highlands', 'tropical', ['plains', 'hills'], base='plains', temperature=1.2, downfall=0.7, precipitation=True,
     sky=0x86B4EC, fog=0xCFE0E6, water=0x3F86D0, water_fog=0x0E2A44, grass=0x6EAE44, foliage=0x55943A,
     ground=dict(top=GRASS, patches=[], under=B + 'dirt', underwater=B + 'gravel'),
     cliff=dict(palette=rock(('granite', 1)), wet=False, slope=55),   # G3: grassy hills; red lavaka and granite tors stand out
     veg=['minecraft:patch_grass_plain'], trees=[('jungle_small', 0.08, dict(clump=0.3))],
     boulders=dict(rock=rock(('granite', 1)), rarity=30), small_stones=14, montane_rock=B + 'granite')
land('northern_thai_rice_terraces', 'tropical', ['jungle', 'hills', 'wet'], structures='jungle', base='sparse_jungle', temperature=1.2, downfall=0.9,
     precipitation=True, sky=0x93B8DC, fog=0xC8D2CC, water=0x4A9A8C, water_fog=0x123A33, grass=0x6EB040, foliage=0x4E9A30,
     ground=dict(top=GRASS, patches=[('minecraft:surface', 0.45, 1e6, B + 'mud')], under=B + 'dirt', underwater=B + 'mud'),
     cliff=dict(palette=rock(('stone', 1)), wet=True),
     veg=['minecraft:patch_grass_jungle'], trees=[('tropical_jungle', 1.2, dict(clump=0.0))],   # G4f: the small jungle templates read as acacias
     plants=[(RT + 'rice_plant', 6, 64, dict(on='water', spread=6, states=[({'age': '1', 'half': 'lower'}, 1), ({'age': '2', 'half': 'lower'}, 2),
                                                                            ({'age': '3', 'half': 'lower'}, 3)]))])
land('mu_cang_chai_terraces', 'tropical', ['hills', 'wet'], structures='jungle', base='sparse_jungle', temperature=1.1, downfall=0.9,
     precipitation=True, sky=0x93B8DC, fog=0xC8D2CC, water=0x4A9A8C, water_fog=0x123A33, grass=0x7EB848, foliage=0x5EA038,
     ground=dict(top=GRASS, patches=[('minecraft:surface', 0.5, 1e6, B + 'mud')], under=B + 'dirt', underwater=B + 'mud'),
     cliff=dict(palette=rock(('stone', 1)), wet=True),
     veg=['minecraft:patch_grass_jungle'], trees=[('tropical_jungle', 0.25, dict(clump=0.2))],   # G4f: the small jungle templates read as acacias
     plants=[(RT + 'rice_plant', 8, 64, dict(on='water', spread=6, states=[({'age': '2', 'half': 'lower'}, 1), ({'age': '3', 'half': 'lower'}, 3)]))])
land('ha_long_bay', 'tropical', ['jungle', 'coast', 'wet'], structures='jungle', base='sparse_jungle', temperature=1.3, downfall=0.9, precipitation=True,
     sky=0x9CBAD6, fog=0xCCD8D4, water=0x1F9E8A, water_fog=0x0A3E36, grass=0x5EAA3E, foliage=0x4A9A30,
     ground=dict(top=GRASS, patches=[('minecraft:surface', 0.4, 1e6, B + 'moss_block')], under=B + 'dirt', underwater=B + 'sand', beach=B + 'sand', beach_height=2),
     cliff=dict(palette=rock(('stone', 3), ('calcite', 1), ('diorite', 1)), wet=True, slope=42),
     veg=['minecraft:patch_grass_jungle'], trees=[('tropical_jungle', 1), ('jungle_small', 1.5), ('coconut_palm', 0.15, dict(clump=0.2))])
land('phang_nga_bay', 'tropical', ['jungle', 'swamp', 'coast', 'wet'], structures='swamp', base='mangrove_swamp', temperature=1.3, downfall=0.9,
     precipitation=True, sky=0x9CBAD6, fog=0xC6D4CC, water=0x3A8F6E, water_fog=0x103628, grass=0x5EAA3E, foliage=0x4A9A30,
     ground=dict(top=B + 'mud', patches=[('minecraft:surface', -0.2, 0.4, GRASS)], under=B + 'mud', underwater=B + 'mud'),
     cliff=dict(palette=rock(('stone', 3), ('calcite', 1)), wet=True, slope=42),
     veg=['minecraft:patch_grass_jungle'], trees=[('mangrove', 2, dict(water=3, min_y=60)), ('tropical_jungle', 0.7, dict(min_y=66))])


# =====================================================================================================================
# Phase 6: ocean biomes, their sub-biomes, and the giant cavern layer's cave biome.
# Floors are shaped by the 'seabed' archetype (tools/archetypes.py); features are listed per biome.
# =====================================================================================================================
VEGETAL = 9
OCEAN_TAGS = ['minecraft:is_ocean', 'minecraft:is_overworld', 'c:is_ocean', 'c:is_aquatic', 'cobblemon:is_ocean']
SHALLOW_TAGS = ['c:is_shallow_ocean']
DEEP_TAGS = ['minecraft:is_deep_ocean', 'c:is_deep_ocean', 'cobblemon:is_deep_ocean', 'minecraft:required_ocean_monument_surrounding']
TEMP_TAGS = {'warm': ['cobblemon:is_warm_ocean', 'c:is_hot', 'c:is_hot/overworld'],
             'lukewarm': ['cobblemon:is_lukewarm_ocean', 'c:is_temperate', 'c:is_temperate/overworld'],
             'cold': ['cobblemon:is_cold_ocean', 'c:is_cold', 'c:is_cold/overworld'],
             'frozen': ['cobblemon:is_frozen_ocean', 'c:is_cold', 'c:is_cold/overworld', 'c:is_icy', 'c:is_snowy']}
SEA_STRUCT = {'warm': ['shipwreck', 'ocean_ruin_warm', 'ruined_portal_ocean', 'mineshaft', 'stronghold'],
              'lukewarm': ['shipwreck', 'ocean_ruin_warm', 'ruined_portal_ocean', 'mineshaft', 'stronghold'],
              'cold': ['shipwreck', 'ocean_ruin_cold', 'ruined_portal_ocean', 'mineshaft', 'stronghold'],
              'frozen': ['shipwreck', 'ocean_ruin_cold', 'ruined_portal_ocean', 'mineshaft', 'stronghold']}


def sea(id, temp, deep, extra_tags=(), monument=False, **kw):
    tags = OCEAN_TAGS + (DEEP_TAGS if deep else SHALLOW_TAGS) + TEMP_TAGS[temp] + list(extra_tags)
    tags += ['minecraft:has_structure/' + s for s in SEA_STRUCT[temp] + (['ocean_monument'] if monument else [])]
    if not deep: tags.append('minecraft:required_ocean_monument_surrounding')
    kw.setdefault('small_stones', 0)
    kw.setdefault('precipitation', True)
    kw.setdefault('downfall', 0.5)
    return biome(id, ocean=True, band={'warm': 'tropical', 'lukewarm': 'temperate', 'cold': 'cold', 'frozen': 'polar'}[temp],
                 tags=list(dict.fromkeys(tags)), **kw)


def glow(floor, wall, rarity, max_y=-50, tries=10, wall_chance=0.3):
    """A glowing-life feature spec for biome 'glow' (see tools/biomes.py)."""
    return dict(floor=floor, wall=wall, rarity=rarity, max_y=max_y, tries=tries, wall_chance=wall_chance)


WARM_REEF = ['minecraft:warm_ocean_vegetation', 'minecraft:seagrass_warm', 'minecraft:sea_pickle']
FANS = [(RT + 'glowing_blue_coral_fan', 2), (RT + 'glowing_violet_coral_fan', 2)]
CORAL_BLOCKS = [(RT + 'glowing_blue_coral_block', 1), (RT + 'glowing_violet_coral_block', 1)]
WORMS = [(RT + 'glowing_tube_worms', 1)]
REEF_ROCK = rock(('calcite', 3), ('stone', 2), ('diorite', 1))

sea('coral_triangle_shallows', 'warm', False, base='warm_ocean', temperature=0.8,
    sky=0x78B8F0, fog=0xC8E6F5, water=0x2BD9C9, water_fog=0x0E7F86,
    ground=dict(top=B + 'sand', patches=[('minecraft:surface', 0.35, 0.7, RT + 'white_sand'), ('minecraft:surface', -0.7, -0.45, B + 'gravel')],
                under=B + 'sand', underwater=None),
    cliff=dict(palette=REEF_ROCK, wet=False, scree=False),
    veg=WARM_REEF, arches=dict(rock=rock(('stone', 3), ('calcite', 2), ('tuff', 1)), rarity=3))

sea('maldivian_atolls', 'warm', True, base='warm_ocean', temperature=0.8,
    sky=0x6FB2F2, fog=0xC8E6F5, water=0x1B3C8C, water_fog=0x071A40,
    ground=dict(top=B + 'sand', patches=[('minecraft:surface', 0.0, 1e6, RT + 'white_sand')], under=B + 'sand', underwater=None,
                beach=RT + 'white_sand', beach_height=6),
    cliff=dict(palette=REEF_ROCK, wet=False, scree=False),
    veg=WARM_REEF, trees=[('coconut_palm', 0.4)], surface_also=['realterra:maldivian_atoll_lagoon'])
sea('maldivian_atoll_lagoon', 'warm', False, base='warm_ocean', temperature=0.8,
    sky=0x6FB2F2, fog=0xC8E6F5, water=0x3EE6D6, water_fog=0x17A5A8,
    ground=BIOMES['maldivian_atolls']['ground'], cliff=BIOMES['maldivian_atolls']['cliff'],
    veg=WARM_REEF, trees=[('coconut_palm', 0.4)], sub_biome=True, extra_tags=['c:is_beach', 'cobblemon:is_coast'])

sea('great_barrier_reef', 'warm', False, base='warm_ocean', temperature=0.8,
    sky=0x74B4F0, fog=0xC8E6F5, water=0x2E9BE6, water_fog=0x0F5CA0,
    ground=dict(top=B + 'sand', patches=[('minecraft:surface', 0.3, 1e6, RT + 'white_sand'), ('minecraft:surface', -0.8, -0.55, B + 'gravel')],
                under=B + 'sand', underwater=None),
    cliff=dict(palette=REEF_ROCK, wet=False, scree=False),
    veg=WARM_REEF + ['realterra:dense_reef'],
    # glowing coral in the reef cracks: the spec's per-biome table puts it here, above the general -50 line
    glow=glow(FANS, CORAL_BLOCKS, rarity=2, max_y=40, wall_chance=0.6))

biome('monterey_kelp_forest', base='cold_ocean', temperature=0.5, downfall=0.5, precipitation=True, ocean=True,
      sky=0x8AAFD6, fog=0xC0D8FF, water=0x2E7F78, water_fog=0x0F3D3A,
      ground=dict(top=B + 'gravel', patches=[('minecraft:surface', 0.2, 0.6, B + 'stone'), ('minecraft:surface', -0.6, -0.3, B + 'andesite'),
                                             ('minecraft:surface_secondary', 0.5, 1e6, B + 'sand')], under=B + 'gravel', underwater=None),
      cliff=dict(palette=[(B + 'stone', 3), (B + 'andesite', 2), (B + 'tuff', 1)], wet=False, scree=False),
      veg=['minecraft:seagrass_cold', 'minecraft:seagrass_simple'],
      giant_kelp=[dict(count=10, to_surface=0.8), dict(count=2, kelp=RT + 'glow_kelp', max_floor=-50, to_surface=0.5)],
      boulders=dict(rock=[(B + 'stone', 2), (B + 'andesite', 2), (B + 'mossy_cobblestone', 1)], rarity=6), small_stones=0,
      tags=['minecraft:required_ocean_monument_surrounding', 'minecraft:is_ocean', 'minecraft:is_overworld', 'c:is_ocean', 'c:is_aquatic', 'c:is_shallow_ocean', 'cobblemon:is_ocean', 'cobblemon:is_cold_ocean',
            'minecraft:has_structure/shipwreck', 'minecraft:has_structure/ocean_ruin_cold', 'minecraft:has_structure/ruined_portal_ocean',
            'minecraft:has_structure/mineshaft', 'minecraft:has_structure/stronghold', 'minecraft:has_structure/buried_treasure',
            'minecraft:has_structure/ocean_monument'])

sea('sargasso_sea', 'lukewarm', False, base='lukewarm_ocean', temperature=0.6,
    sky=0x6EA8F0, fog=0xC4DDF5, water=0x1446B8, water_fog=0x0A2E80,
    ground=dict(top=B + 'sand', patches=[('minecraft:surface', 0.3, 0.65, B + 'gravel'), ('minecraft:surface', -0.65, -0.4, B + 'clay')],
                under=B + 'sand', underwater=None),
    cliff=dict(palette=rock(('stone', 3), ('andesite', 1)), wet=False, scree=False),
    veg=['minecraft:seagrass_deep', 'minecraft:seagrass_normal', 'minecraft:seagrass_deep_warm'],
    sargassum=dict(clump=0.63, line=0.05, density=0.75),
    giant_kelp=[dict(rarity=2, kelp=RT + 'glow_kelp', min_height=5, to_surface=0.0, max_floor=-50)])

sea('emperor_seamounts', 'lukewarm', True, base='deep_lukewarm_ocean', temperature=0.6,
    sky=0x6FA6E8, fog=0xC4DDF5, water=0x1F4FA0, water_fog=0x0A1F50,
    ground=dict(top=B + 'gravel', patches=[('minecraft:surface', 0.2, 0.6, B + 'basalt'), ('minecraft:surface', -0.6, -0.35, B + 'tuff')],
                under=B + 'stone', underwater=None, beach=B + 'gravel', beach_height=3),
    cliff=dict(palette=rock(('basalt', 3), ('stone', 2), ('blackstone', 1)), wet=False, scree=False),
    veg=['realterra:summit_coral', 'realterra:summit_kelp'],
    glow=glow(FANS, CORAL_BLOCKS, rarity=4, max_y=-50, wall_chance=0.4))

sea('great_blue_hole', 'warm', False, base='warm_ocean', temperature=0.8,
    sky=0x74B4F0, fog=0xC8E6F5, water=0x0E2A66, water_fog=0x020A24,
    ground=dict(top=RT + 'white_sand', patches=[('minecraft:surface', 0.3, 1e6, B + 'sand')], under=B + 'sand', underwater=None),
    cliff=dict(palette=rock(('stone', 3), ('calcite', 2), ('tuff', 1)), wet=False, scree=False),
    veg=['minecraft:seagrass_warm', 'minecraft:sea_pickle'], extra_features=[(VEGETAL, 'realterra:shaft_stalactites')])

sea('mid_atlantic_ridge', 'cold', True, base='deep_cold_ocean', temperature=0.4,
    sky=0x7BA4D6, fog=0xC0D8FF, water=0x1A2B3A, water_fog=0x2A1508,
    ground=dict(top=B + 'basalt', patches=[('minecraft:surface', 0.2, 0.6, B + 'blackstone'), ('minecraft:surface', -0.7, -0.4, B + 'gravel')],
                under=B + 'basalt', underwater=None),
    cliff=dict(palette=rock(('basalt', 4), ('blackstone', 3), ('smooth_basalt', 1)), wet=False, scree=False),
    veg=[], extra_features=[(LOCAL, 'realterra:vent')],
    glow=glow(WORMS, rock(('magma_block', 1)), rarity=3, wall_chance=0.15))

sea('gulf_of_mexico_brine_pools', 'lukewarm', True, base='deep_lukewarm_ocean', temperature=0.6,
    sky=0x6FA6E8, fog=0xC4DDF5, water=0x2B4A3A, water_fog=0x0B1E14,
    ground=dict(top=B + 'gravel', patches=[('minecraft:surface', 0.25, 0.7, B + 'tuff'), ('minecraft:surface', -0.7, -0.4, B + 'clay')],
                under=B + 'tuff', underwater=None),
    cliff=dict(palette=rock(('tuff', 3), ('deepslate', 2)), wet=False, scree=False),
    veg=[], extra_features=[(TOP, 'realterra:brine_pool')], surface_also=['realterra:gulf_of_mexico_brine_pool'],
    glow=glow([(B + 'glow_lichen', 1)], [(RT + 'mussel_bed', 1)], rarity=3, wall_chance=0.5))
sea('gulf_of_mexico_brine_pool', 'lukewarm', True, base='deep_lukewarm_ocean', temperature=0.6,
    sky=0x6FA6E8, fog=0xC4DDF5, water=0x6A8A30, water_fog=0x1E2E08,
    ground=BIOMES['gulf_of_mexico_brine_pools']['ground'], cliff=BIOMES['gulf_of_mexico_brine_pools']['cliff'],
    veg=[], extra_features=[(TOP, 'realterra:brine_pool')], sub_biome=True)

biome('abyssal_plain', base='deep_ocean', temperature=0.5, downfall=0.5, precipitation=True, ocean=True,
      sky=0x7BA4D6, fog=0xC0D8FF, water=0x0B1F3A, water_fog=0x02060E,
      ground=dict(top=B + 'deepslate', patches=[('minecraft:surface', 0.25, 0.7, B + 'gravel'), ('minecraft:surface', -0.7, -0.35, B + 'tuff'),
                                                ('minecraft:surface_secondary', 0.6, 1e6, B + 'gravel')], under=B + 'deepslate', underwater=None),
      cliff=dict(palette=[(B + 'deepslate', 4), (B + 'tuff', 2), (B + 'basalt', 1)], wet=False, scree=False),
      veg=[], boulders=dict(rock=[(B + 'deepslate', 3), (B + 'tuff', 2), (B + 'basalt', 1)], rarity=10, min_size=3, max_size=10), small_stones=0,
      glow=glow(FANS + WORMS, CORAL_BLOCKS, rarity=12, tries=6, wall_chance=0.2),
      tags=['minecraft:required_ocean_monument_surrounding', 'minecraft:is_ocean', 'minecraft:is_deep_ocean', 'minecraft:is_overworld', 'c:is_ocean', 'c:is_deep_ocean', 'c:is_aquatic',
            'cobblemon:is_ocean', 'cobblemon:is_deep_ocean', 'minecraft:has_structure/shipwreck',
            'minecraft:has_structure/ocean_ruin_cold', 'minecraft:has_structure/ruined_portal_ocean', 'minecraft:has_structure/mineshaft',
            'minecraft:has_structure/stronghold'])

sea('mariana_trench', 'cold', True, base='deep_cold_ocean', temperature=0.4,
    sky=0x7BA4D6, fog=0xC0D8FF, water=0x050B18, water_fog=0x010204,
    ground=dict(top=B + 'deepslate', patches=[('minecraft:surface', 0.3, 0.7, B + 'blackstone'), ('minecraft:surface', -0.6, -0.4, B + 'gravel')],
                under=B + 'deepslate', underwater=None),
    cliff=dict(palette=rock(('deepslate', 4), ('blackstone', 2), ('basalt', 1)), wet=False, scree=False),
    veg=[], glow=glow(FANS + WORMS, CORAL_BLOCKS, rarity=30, tries=5, wall_chance=0.3))

sea('polar_ocean', 'frozen', True, base='deep_frozen_ocean', temperature=-0.5, downfall=0.5,
    sky=0x8FA9C9, fog=0xC9D6E4, water=0x2B4C78, water_fog=0x0C1A2E,
    ground=dict(top=B + 'gravel', patches=[('minecraft:surface', 0.35, 0.7, B + 'stone'), ('minecraft:surface', -0.7, -0.45, B + 'clay')],
                under=B + 'gravel', underwater=None),
    cliff=dict(palette=rock(('stone', 3), ('andesite', 2), ('packed_ice', 1)), wet=False, scree=False),
    veg=['realterra:edge_kelp', 'minecraft:seagrass_cold'], extra_features=[(TOP, 'realterra:pack_ice')])

# The giant cavern layer's cave biome (Y -400..-150, below the surface everywhere): blue-grey fog, dripstone.
biome('son_doong_caverns', base='dripstone_caves', temperature=0.8, downfall=0.4, precipitation=True, ocean=True, cave=True,
      sky=0x7C8C9E, fog=0x7C8C9E, water=0x3F6E8C, water_fog=0x0F2433,
      ground=dict(top=B + 'stone', under=B + 'stone', underwater=None),
      cliff=dict(palette=rock(('stone', 3), ('tuff', 1)), wet=False, scree=False),
      veg=['realterra:cavern_spikes', 'realterra:cavern_pointed_dripstone'], small_stones=0,
      # vanilla's large dripstone grows to the far roof of a giant cavern and writes outside its chunk window
      remove=['minecraft:large_dripstone'],
      tags=['minecraft:is_overworld', 'c:is_cave', 'c:is_underground', 'cobblemon:is_cave', 'minecraft:has_structure/mineshaft',
            'minecraft:has_structure/stronghold'])


# =====================================================================================================================
# Phase 7: vanilla structures in the new biomes (spec "Compatibility": villages, temples, ruins must still place).
# Villages and outposts go to open, gentle ground of the matching climate; mansions to the darkest forests; buried
# treasure and beached shipwrecks to the sandy coasts.
# =====================================================================================================================
VILLAGE = lambda kind: ['village_' + kind, 'pillager_outpost']
EXTRA_STRUCTURES = {
    'patagonian_steppe': VILLAGE('plains'), 'hokkaido_volcanic_plain': VILLAGE('plains'), 'japanese_lily_fields': VILLAGE('plains'),
    'malagasy_highlands': VILLAGE('plains'),
    'rocky_mountain_lakes': VILLAGE('taiga') + ['trail_ruins'], 'patagonian_forest': VILLAGE('taiga') + ['trail_ruins'],
    'scandinavian_taiga': ['pillager_outpost', 'trail_ruins'],
    'siberian_tundra': VILLAGE('snowy'), 'antarctic_ice_sheet': ['igloo'],
    'menabe_baobab_plains': VILLAGE('savanna'), 'kimberley_scrubland': VILLAGE('savanna'),
    'najd_rocky_desert': VILLAGE('desert') + ['desert_pyramid'], 'namib_coast': VILLAGE('desert') + ['desert_pyramid'],
    'exmouth_peninsula': VILLAGE('desert'),
    'northern_california_redwoods': ['woodland_mansion', 'trail_ruins'], 'japanese_ginkgo_forest': ['woodland_mansion', 'trail_ruins'],
    'phang_nga_bay': ['swamp_hut'],
}
for _bid in ['socotra_coast', 'maranhao_dunes', 'south_iceland_coast', 'namib_coast', 'exmouth_peninsula', 'maldivian_atoll_lagoon']:
    EXTRA_STRUCTURES.setdefault(_bid, [])
    EXTRA_STRUCTURES[_bid] = EXTRA_STRUCTURES[_bid] + ['buried_treasure', 'shipwreck_beached']
for _bid, _ss in EXTRA_STRUCTURES.items():
    _t = BIOMES[_bid]['tags']
    _t += ['minecraft:has_structure/' + s for s in _ss if 'minecraft:has_structure/' + s not in _t]

# ---------------------------------------------------------------- river biomes (round 2, Part B 1.4)
# Swapped in over the river network's channels, lakes and the 3 blocks of bank beside them (realterra:sub_biomes rule
# 'river', by the host biome's bank group in tools/rivers.py). Tagged #minecraft:is_river, so Streams Reflowing ends
# its streams in them (its outletBiomes setting).
land('river_temperate', 'temperate', ['river', 'wet'], base='river', temperature=0.6, downfall=0.6, precipitation=True,
     sky=0x7BA4E8, fog=0xC0D8FF, water=0x3F76E4, water_fog=0x050533, grass=0x7CB45A, foliage=0x5C9A3C,
     ground=dict(top=B + 'sand', patches=[('minecraft:surface', 0.35, 0.6, B + 'coarse_dirt'), ('minecraft:surface', -0.6, -0.3, GRASS)],
                 under=B + 'sand', underwater=B + 'gravel', beach=B + 'sand'),
     cliff=dict(palette=rock(('stone', 3), ('andesite', 1)), wet=True),
     veg=['minecraft:seagrass_river', 'minecraft:patch_grass_plain', 'minecraft:patch_sugar_cane'], sub_biome=True)
land('river_cold', 'cold', ['river', 'wet'], base='river', temperature=0.2, downfall=0.6, precipitation=True,
     sky=0x839EC8, fog=0xC0D0E0, water=0x3D6EA8, water_fog=0x050533, grass=0x6E9A60, foliage=0x5A8550,
     ground=dict(top=B + 'gravel', patches=[('minecraft:surface', 0.3, 0.6, B + 'cobblestone'), ('minecraft:surface', 0.6, 1e6, B + 'mossy_cobblestone')],
                 under=B + 'gravel', underwater=B + 'gravel', beach=B + 'gravel'),
     cliff=dict(palette=rock(('stone', 3), ('cobblestone', 1)), wet=True),
     veg=['minecraft:seagrass_river'], boulders=dict(rock=rock(('mossy_cobblestone', 2), ('cobblestone', 1)), rarity=10), sub_biome=True)
land('river_arid', 'arid', ['river'], base='river', temperature=1.2, downfall=0.3, precipitation=True,
     sky=0x7FA9E0, fog=0xD6D8D0, water=0x3A8FBF, water_fog=0x07263A, grass=0x8FB04A, foliage=0x7AA040,
     ground=dict(top=B + 'sand', patches=[('minecraft:surface', 0.3, 1e6, B + 'red_sand'), ('minecraft:surface', -0.6, -0.35, GRASS)],
                 under=B + 'sand', underwater=B + 'sand', beach=B + 'sand'),
     cliff=dict(palette=rock(('sandstone', 2), ('terracotta', 1)), wet=False),
     veg=['minecraft:patch_grass_plain', 'minecraft:patch_sugar_cane'], sub_biome=True)
land('river_tropical', 'tropical', ['river', 'wet', 'swamp'], base='river', temperature=1.0, downfall=0.9, precipitation=True,
     sky=0x77A8FF, fog=0xC0D8FF, water=0x3A7A6A, water_fog=0x0A2A24, grass=0x59C93C, foliage=0x30BB0B,
     ground=dict(top=B + 'mud', patches=[('minecraft:surface', 0.35, 1e6, B + 'muddy_mangrove_roots'), ('minecraft:surface', -0.6, -0.3, GRASS)],
                 under=B + 'mud', underwater=B + 'mud', beach=B + 'mud'),
     cliff=dict(palette=rock(('stone', 2), ('mossy_cobblestone', 1)), wet=True),
     veg=['minecraft:seagrass_river', 'minecraft:patch_sugar_cane', 'minecraft:patch_grass_jungle'], sub_biome=True)

# ---------------------------------------------------------------- round 2 B7: tree lists checked against section 3
# (species folders of the owner's templates; round 1 names replaced, species not in the entry removed, missing ones added)
_T = {
    'chukotka_tundra': [('dwarf_larch', 0.05, dict(clump=0.3))],                                       # in sheltered valleys, very rare
    'patagonian_steppe': [('southern_beech_windbent', 0.02, dict(clump=0.3, salt=7))],                 # very rare
    'takachiho_gorge': [('japanese_cedar', 2.5), ('japanese_maple', 1.5, dict(clump=-0.1))],
    'azores_volcanic_islands': [('japanese_cedar', 0.6, dict(clump=0.25)), ('broadleaf_forest', 0.8, dict(clump=0.1, salt=11))],
    'aeolian_volcanic_islands': [('olive', 0.04, dict(clump=0.2, salt=5))],                             # rare, low slopes
    'rocky_mountain_geyser_basin': [('lodgepole_pine', 2, dict(clump=0.25, scale=128)), ('dead_pine', 0.3, dict(clump=0.0, salt=19))],
    'northern_california_redwoods': [('coast_redwood', 1.0)],
    'wulingyuan_pillars': [('red_pine', 1.5), ('broadleaf_forest', 1.5, dict(clump=-0.1, salt=3))],
    # G4f (owner §9: autumn multi-colour forests in Guilin): evergreen broadleaf and jungle, autumn trees only as accents
    'guilin_karst': [('broadleaf_forest', 1.5), ('tropical_jungle', 0.6, dict(clump=0.1, salt=5)), ('autumn_broadleaf', 0.12, dict(clump=0.3, salt=3))],
    'sichuan_travertine_lakes': [('autumn_broadleaf', 2.0), ('spruce', 0.8, dict(clump=0.1, salt=31))],
    'menabe_baobab_plains': [('baobab', 0.45, dict(clump=-0.2)), ('baobab_avenue', 0.08, dict(clump=0.35, salt=23))],
    'malagasy_highlands': [('broadleaf_forest', 0.08, dict(clump=0.3))],
    'ha_long_bay': [('tropical_jungle', 1.5)],
}
for _bid, _trees in _T.items():
    if _bid in BIOMES:
        BIOMES[_bid]['trees'] = _trees
