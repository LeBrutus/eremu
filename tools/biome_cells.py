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
    # Round 2 (spec Part B 1.1): biomes 2,000-4,000 blocks across, placed by climate band
    'land_spacing': 2600,     # main land cells (jittered grid, warped borders): about 2,000-3,500 across
    'ocean_spacing': 2600,    # ocean cells, the same size
    'rare_spacing': 1300,     # (round 1 fine grid; unused while the rare chances are 0)
    'jitter': 0.8,
    'warp': 0.32,
    'rare_chance': 0.0,       # rare showcase biomes are now full-size cells with a low weight in their band
    'ocean_rare_chance': 0.0,
    'highland': 190,
    # G4 §1: a highland cell whose probes span more than mountain_span and reach above mountain_top is a mountain cell
    # (only mountain biomes take it; a band without any gives it a highland biome, flattened by its relief envelope)
    'mountain_span': 160,
    'mountain_top': 300,
    'shelf': -40,
    # climate field: a smooth seeded noise folded into the band sequence polar|cold|temperate|hot|temperate|cold|polar...
    # 'band_blocks' is the typical distance between band changes, 'climate_wavelength' the noise wavelength
    # (calibrated with a prototype: ~6,600 blocks between band changes on random lines, 79% of 25k transects cross 3+
    # bands; perpendicular band widths about 4,000-8,000 = 2-3 biomes)
    'climate_scale': 22.0,
    'climate_wavelength': 60000,
    'band_widths': [0.75, 1.2, 1.2, 1.6],   # polar, cold, temperate, hot (hot = arid or tropical by humidity)
    'humidity_wavelength': 22000,
    'humidity_scale': 5.0,      # folded like temperature: arid and tropical alternate on every seed
    'tropical_fraction': 0.45,  # share of the hot band that is tropical
    'transition_width': 420,  # transition biome strips (Part B: 300-800 blocks), centred on the band border
}

C, L, H, SHELF, DEEP, M = 'coast', 'lowland', 'highland', 'shelf', 'deep', 'mountain'
POLAR, COLD, TEMPERATE, ARID, TROPICAL = 'polar', 'cold', 'temperate', 'arid', 'tropical'
RARE_W = 0.45   # weight of a rare showcase biome in its band (main biomes 1)

# id: (classes, weight, extra); extra: band, sea_reach, rare
LAND = {
    # polar
    'antarctic_ice_sheet': ([L, H], 1, {'band': POLAR}),
    'antarctic_ice_shelf': ([C], 1, {'band': POLAR, 'sea_reach': 30}),
    'antarctic_peninsula': ([M, C], 1, {'band': POLAR}),
    'siberian_tundra': ([L, C], 1, {'band': POLAR}),
    'chukotka_tundra': ([C, L], 1, {'band': POLAR}),
    # cold temperate
    'south_iceland_coast': ([C], 1, {'band': COLD, 'sea_reach': 12}),
    'icelandic_highlands': ([M, H], 1, {'band': COLD}),
    'norwegian_fjords': ([C], 1, {'band': COLD, 'sea_reach': 40}),
    'patagonian_andes': ([M], 1.2, {'band': COLD}),
    'patagonian_steppe': ([L, C], 1, {'band': COLD}),
    'fiordland': ([C], 1, {'band': COLD, 'sea_reach': 40}),
    'southern_alps': ([M], 1.2, {'band': COLD}),
    'hokkaido_volcanic_plain': ([L, C], 1, {'band': COLD}),
    'black_forest': ([L, H], 1, {'band': COLD, 'new': True}),
    'karelian_birch_forest': ([L, C], 1, {'band': COLD, 'new': True}),
    # temperate
    'aso_grasslands': ([L, C], 1, {'band': TEMPERATE}),
    'takachiho_gorge': ([L, H], 1, {'band': TEMPERATE}),
    'japanese_ginkgo_forest': ([L], 1, {'band': TEMPERATE}),
    'japanese_lily_fields': ([L, C], 1, {'band': TEMPERATE}),
    'rocky_mountain_lakes': ([M], 1.2, {'band': TEMPERATE}),
    'northern_california_redwoods': ([L, C], 1, {'band': TEMPERATE}),
    'sichuan_travertine_lakes': ([L, H], 1, {'band': TEMPERATE}),
    'sagano_bamboo_grove': ([L], 1, {'band': TEMPERATE, 'new': True}),
    'alabaster_coast': ([C], 1, {'band': TEMPERATE, 'new': True}),
    # arid
    'saharan_erg': ([L], 1, {'band': ARID}),
    'namib_coast': ([C], 1, {'band': ARID}),
    'tuwaiq_escarpment': ([L, H], 1, {'band': ARID}),
    'najd_rocky_desert': ([L], 1, {'band': ARID}),
    'hejaz_wadis': ([L, H], 1, {'band': ARID}),
    'colorado_plateau': ([L, H], 1, {'band': ARID}),
    'hamersley_gorges': ([L, H], 1, {'band': ARID, 'australian': True}),
    'exmouth_peninsula': ([C], 1, {'band': ARID, 'australian': True}),
    # tropical
    'great_rift_valley_savanna': ([L], 1, {'band': TROPICAL}),
    'menabe_baobab_plains': ([C, L], 1, {'band': TROPICAL}),
    'malagasy_highlands': ([H, L], 1, {'band': TROPICAL}),
    'northern_thai_rice_terraces': ([H, L], 1, {'band': TROPICAL}),
    'mu_cang_chai_terraces': ([H], 1.2, {'band': TROPICAL}),
    'ha_long_bay': ([C], 1, {'band': TROPICAL, 'sea_reach': 50}),
    'phang_nga_bay': ([C], 1, {'band': TROPICAL, 'sea_reach': 50}),
}

RARE_LAND = {
    'rocky_mountain_geyser_basin': ([L, H], RARE_W, {'band': TEMPERATE}),
    'wulingyuan_pillars': ([L, H], RARE_W, {'band': TEMPERATE}),
    'guilin_karst': ([L, C], RARE_W, {'band': TEMPERATE, 'new': True}),
    'moab_red_rock_country': ([L, H], RARE_W, {'band': ARID, 'new': True}),
    'bungle_bungle_range': ([L, H], RARE_W, {'band': ARID, 'australian': True}),
    'maranhao_dunes': ([C], RARE_W * 1.5, {'band': ARID}),
}

# island biomes (Part B 1.10): placed only by the island system (IslandField), never as cells (weight 0)
ISLAND = {
    'socotra_coast': ([C], 0, {'band': ARID}),
    'socotra_highlands': ([H, L], 0, {'band': ARID}),
    'azores_volcanic_islands': ([C, H], 0, {'band': TEMPERATE}),
    'aeolian_volcanic_islands': ([C, H], 0, {'band': ARID}),
}

# transition biomes: strips along band (or biome) borders, never cells of their own
TRANSITIONS = {
    # G4d (owner §8, climate-compatible neighbours): the taiga strip runs only between the tundras and the cold band,
    # never along an Antarctic ice sheet, shelf or peninsula
    'scandinavian_taiga': {'between': [['siberian_tundra', 'chukotka_tundra'], [COLD]]},
    'sahel_scrub': {'between': [[ARID], [TROPICAL]]},
    'patagonian_forest': {'between': [['patagonian_andes'], ['patagonian_steppe', 'icelandic_highlands', 'southern_alps', 'black_forest', 'hokkaido_volcanic_plain', 'karelian_birch_forest']]},
    'kimberley_scrubland': {'between': [['@australian'], ['@arid_not_australian']]},
}

OCEAN = {
    'polar_ocean': ([DEEP, SHELF], 1.5, {'bands': [POLAR]}),
    'monterey_kelp_forest': ([SHELF], 1, {'bands': [COLD, TEMPERATE]}),
    'abyssal_plain': ([DEEP], 1, {'bands': [POLAR, COLD, TEMPERATE, ARID, TROPICAL]}),
    'mid_atlantic_ridge': ([DEEP], 1, {'bands': [COLD, TEMPERATE]}),
    'mariana_trench': ([DEEP], 0.8, {'bands': [COLD, TEMPERATE, ARID, TROPICAL]}),
    'emperor_seamounts': ([DEEP], 1, {'bands': [COLD, TEMPERATE, ARID, TROPICAL]}),
    'gulf_of_mexico_brine_pools': ([DEEP], 1, {'bands': [TEMPERATE, ARID, TROPICAL]}),
    'sargasso_sea': ([SHELF, DEEP], 1, {'bands': [TEMPERATE, ARID]}),
    'coral_triangle_shallows': ([SHELF], 1, {'bands': [ARID, TROPICAL]}),
    'great_barrier_reef': ([SHELF], 1, {'bands': [ARID, TROPICAL]}),
    'maldivian_atolls': ([DEEP, SHELF], 0.8, {'bands': [TROPICAL, ARID]}),
}

RARE_OCEAN = {
    'great_blue_hole': ([SHELF, DEEP], RARE_W, {'bands': [TROPICAL, ARID]}),
}

BANDS = [POLAR, COLD, TEMPERATE, ARID, TROPICAL]

# G4 §1 (owner review of gallery G5): relief envelope of every land biome. The family sets how much relief the base
# landscape may keep in the biome's cells (ReliefEnvelope.java); landforms (dunes, terraces, towers, canyons) add their
# own planned relief afterwards. Envelope targets: max local relief per 500 blocks.
RELIEF_FAMILIES = {
    #            level: share of the cell's mean relief kept as plateau height; gain and cap: relief around it;
    #            flatten: share of the continental base's tilt replaced by the cell's mean base (a flat biome is level)
    'flat':     dict(max_relief=25, level=0.25, gain=0.08, cap=8, flatten=1.0),
    'rolling':  dict(max_relief=60, level=0.6, gain=0.2, cap=20, flatten=0.6),
    'hilly':    dict(max_relief=150, level=0.85, gain=0.6, cap=70, flatten=0.3),
    'mountain': dict(max_relief=None, level=1.0, gain=1.0, cap=0, flatten=0.0),
}
RELIEF = {
    'flat': ['chukotka_tundra', 'siberian_tundra', 'patagonian_steppe', 'menabe_baobab_plains', 'sahel_scrub',
             'great_rift_valley_savanna', 'kimberley_scrubland', 'japanese_lily_fields', 'exmouth_peninsula',
             'antarctic_ice_shelf', 'maranhao_dunes', 'saharan_erg', 'namib_coast'],   # dune fields: flat base, dune relief only
    'rolling': ['aso_grasslands', 'malagasy_highlands', 'black_forest', 'karelian_birch_forest', 'japanese_ginkgo_forest',
                'sagano_bamboo_grove', 'hokkaido_volcanic_plain', 'najd_rocky_desert',
                'scandinavian_taiga', 'socotra_highlands', 'socotra_coast', 'antarctic_ice_sheet', 'rocky_mountain_geyser_basin',
                'alabaster_coast', 'south_iceland_coast'],
    'hilly': ['northern_california_redwoods', 'northern_thai_rice_terraces', 'mu_cang_chai_terraces', 'takachiho_gorge',
              'colorado_plateau', 'moab_red_rock_country', 'hamersley_gorges', 'tuwaiq_escarpment', 'bungle_bungle_range',
              'wulingyuan_pillars', 'guilin_karst', 'hejaz_wadis', 'sichuan_travertine_lakes', 'patagonian_forest',
              'ha_long_bay', 'phang_nga_bay'],
    'mountain': ['norwegian_fjords', 'fiordland', 'southern_alps', 'patagonian_andes', 'icelandic_highlands',
                 'antarctic_peninsula', 'rocky_mountain_lakes', 'azores_volcanic_islands', 'aeolian_volcanic_islands'],
}


def relief_family(b):
    for fam, bs in RELIEF.items():
        if b in bs:
            return fam
    return None


def relief_fields(b):
    fam = relief_family(b)
    if fam is None:
        return {}
    f = RELIEF_FAMILIES[fam]
    return dict(relief=fam, relief_level=f['level'], relief_gain=f['gain'], relief_cap=f['cap'], relief_flatten=f['flatten'])


def climate(defn):
    """Climate parameters (-1..1) of a biome from its JSON temperature and downfall."""
    t = max(-1.0, min(1.0, (defn['temperature'] - 0.65) / 1.35))
    h = max(-1.0, min(1.0, defn['downfall'] * 2 - 1))
    return round(t, 3), round(h, 3)


def entries(defs):
    out = []
    for table, rare, ocean in ((LAND, False, False), (RARE_LAND, True, False), (ISLAND, False, False), (OCEAN, False, True), (RARE_OCEAN, True, True)):
        for b, (classes, w, extra) in table.items():
            if b not in defs:
                continue          # a planned biome not built yet (Round 2 batch 7)
            t, h = climate(defs[b])
            bands = extra.get('bands', [extra['band']] if 'band' in extra else [])
            if ocean:
                import archetypes
                extra = dict(extra, floor=archetypes._floor(b))
            out.append(dict(id='realterra:' + b, weight=w, classes=classes, rare=rare, ocean=ocean, bands=bands,
                            **({'floor': extra['floor']} if ocean else {}),
                            sea_reach=extra.get('sea_reach', 0), temperature=t, humidity=h, australian=extra.get('australian', False),
                            **relief_fields(b)))
    for b, rule in TRANSITIONS.items():
        t, h = climate(defs[b])
        out.append(dict(id='realterra:' + b, weight=0, classes=[], rare=False, ocean=False, bands=[], sea_reach=0,
                        temperature=t, humidity=h, transition=rule['between'], **relief_fields(b)))
    return out


def all_biomes():
    return [*LAND, *RARE_LAND, *ISLAND, *TRANSITIONS, *OCEAN, *RARE_OCEAN]


def is_ocean(b):
    return b in OCEAN or b in RARE_OCEAN


def sea_reach(b):
    for t in (LAND, RARE_LAND, ISLAND):
        if b in t:
            return t[b][2].get('sea_reach', 0)
    return 0


def config(defs):
    return dict(CONFIG, bands=BANDS, biomes=entries(defs))
