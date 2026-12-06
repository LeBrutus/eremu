"""
Cell-based biome placement (test feedback round 1; replaces the climate bands of tools/biome_layout.py).

Each biome lists the terrain classes it may take, sampled from the base terrain around a cell's centre:
  land:  coast (the cell touches the sea), lowland, highland (mean base height above CONFIG['highland'])
  ocean: shelf (some of the cell is shallow), deep
`rare` biomes are showcase biomes: they take a few cells of a finer grid instead of main cells.
`weight` is the relative chance among the biomes of a class. `sea_reach` (blocks below sea level, of the base
height) lets a coastal biome keep its cells over the shallow water beside them (fjords, bays).
Climate values (-1..1) are what the climate sampler reports for the biome (Streams Reflowing reads them).

src/main/java/com/realterra/worldgen/biome/CellLayout.java reads the generated realterra_cells.json.
"""

CONFIG = {
    'land_spacing': 400,      # main land cells: about 300-600 blocks across
    'ocean_spacing': 450,     # ocean cells: about 500-1000
    'rare_spacing': 200,      # rare cells: about 150-300
    'jitter': 0.8,
    'warp': 0.32,
    'rare_chance': 0.3,       # of the rare-eligible fine cells (one in four) over land
    'ocean_rare_chance': 0.15,
    'highland': 190,
    'shelf': -40,
}

C, L, H, SHELF, DEEP = 'coast', 'lowland', 'highland', 'shelf', 'deep'

# id: (classes, weight, extra)
LAND = {
    # polar
    'antarctic_ice_sheet': ([L, H], 1, {}),
    'antarctic_ice_shelf': ([C], 1, {'sea_reach': 30}),
    'antarctic_peninsula': ([H, C], 1, {}),
    'siberian_tundra': ([L], 1, {}),
    'chukotka_tundra': ([C, L], 1, {}),
    # cold
    'south_iceland_coast': ([C], 1, {'sea_reach': 12}),
    'icelandic_highlands': ([H, L], 1, {}),
    'patagonian_andes': ([H], 1.2, {}),
    'patagonian_steppe': ([L], 1, {}),
    'patagonian_forest': ([L, H], 1, {}),
    'fiordland': ([C], 1, {'sea_reach': 40}),
    'norwegian_fjords': ([C], 1, {'sea_reach': 40}),
    'southern_alps': ([H], 1.2, {}),
    'hokkaido_volcanic_plain': ([L], 1, {}),
    'scandinavian_taiga': ([L, C], 1, {}),
    # temperate
    'aso_grasslands': ([L, C], 1, {}),
    'takachiho_gorge': ([L, H], 1, {}),
    'japanese_ginkgo_forest': ([L], 1, {}),
    'japanese_lily_fields': ([L, C], 1, {}),
    'rocky_mountain_lakes': ([H], 1.2, {}),
    'northern_california_redwoods': ([L, C], 1, {}),
    'sichuan_travertine_lakes': ([L, H], 1, {}),
    # arid
    'saharan_erg': ([L], 1, {}),
    'colorado_plateau': ([L, H], 1, {}),
    'namib_coast': ([C], 1, {}),
    'tuwaiq_escarpment': ([L, H], 1, {}),
    'najd_rocky_desert': ([L], 1, {}),
    'hejaz_wadis': ([L, H], 1, {}),
    'hamersley_gorges': ([L, H], 1, {}),
    'exmouth_peninsula': ([C], 1, {}),
    'socotra_coast': ([C], 1, {}),
    'sahel_scrub': ([L], 1, {}),
    'kimberley_scrubland': ([L], 1, {}),
    # tropical
    'great_rift_valley_savanna': ([L], 1, {}),
    'menabe_baobab_plains': ([C, L], 1, {}),
    'malagasy_highlands': ([H, L], 1, {}),
    'northern_thai_rice_terraces': ([H, L], 1, {}),
    'mu_cang_chai_terraces': ([H], 1.2, {}),
    'ha_long_bay': ([C], 1, {'sea_reach': 50}),
    'phang_nga_bay': ([C], 1, {'sea_reach': 50}),
}

RARE_LAND = {
    'rocky_mountain_geyser_basin': ([L, H], 1, {}),
    'wulingyuan_pillars': ([L, H], 1, {}),
    'guilin_karst': ([L], 1, {}),
    'moab_red_rock_country': ([L, H], 1, {}),
    'socotra_highlands': ([H, L], 1, {}),
    'bungle_bungle_range': ([L, H], 1, {}),
    'maranhao_dunes': ([C], 1.5, {}),
}

OCEAN = {
    'monterey_kelp_forest': ([SHELF], 1, {}),
    'coral_triangle_shallows': ([SHELF], 1, {}),
    'great_barrier_reef': ([SHELF], 1, {}),
    'sargasso_sea': ([SHELF, DEEP], 1, {}),
    'maldivian_atolls': ([DEEP, SHELF], 0.8, {}),
    'abyssal_plain': ([DEEP], 1, {}),
    'mariana_trench': ([DEEP], 1, {}),
    'mid_atlantic_ridge': ([DEEP], 1, {}),
    'gulf_of_mexico_brine_pools': ([DEEP], 1, {}),
    'emperor_seamounts': ([DEEP], 1, {}),
    'polar_ocean': ([DEEP, SHELF], 1, {}),
}

RARE_OCEAN = {
    'great_blue_hole': ([SHELF, DEEP], 1, {}),
}


def climate(defn):
    """Climate parameters (-1..1) of a biome from its JSON temperature and downfall."""
    t = max(-1.0, min(1.0, (defn['temperature'] - 0.65) / 1.35))
    h = max(-1.0, min(1.0, defn['downfall'] * 2 - 1))
    return round(t, 3), round(h, 3)


def entries(defs):
    out = []
    for table, rare, ocean in ((LAND, False, False), (RARE_LAND, True, False), (OCEAN, False, True), (RARE_OCEAN, True, True)):
        for b, (classes, w, extra) in table.items():
            t, h = climate(defs[b])
            out.append(dict(id='realterra:' + b, weight=w, classes=classes, rare=rare, ocean=ocean,
                            sea_reach=extra.get('sea_reach', 0), temperature=t, humidity=h))
    return out


def all_biomes():
    return [*LAND, *RARE_LAND, *OCEAN, *RARE_OCEAN]


def is_ocean(b):
    return b in OCEAN or b in RARE_OCEAN


def sea_reach(b):
    for t in (LAND, RARE_LAND):
        if b in t:
            return t[b][2].get('sea_reach', 0)
    return 0


def config(defs):
    return dict(CONFIG, biomes=entries(defs))
