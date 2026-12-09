import collections
"""
Climate layout of the Overworld biome source. tools/gen_worldgen.py turns it into the multi_noise list in
data/minecraft/worldgen/world_preset/*.json.

Parameters (noise values, roughly -1..1): T temperature, H humidity, C continentalness, E erosion, W weirdness
(W is the ridge noise: |W| small = on a mountain chain). Continentalness bands as vanilla:
deep ocean < -0.455 < shelf < -0.13 < land (coast to -0.11, inland after).
Heights: -0.19 is Y 10 and -0.13 is Y 46, so land biomes start at -0.13 and shelf oceans own the shallow band. Low erosion = mountains.

Every biome of the spec has its slot already. Until a biome is built (see BUILT in tools/biomes.py) its slot is
filled by the stand-in named in STAND_IN, so the layout never changes shape between phases.
"""
FULL = (-1.0, 1.0)
DEEP = (-1.2, -0.455)
SHELF = (-0.455, -0.13)
COAST = (-0.13, -0.11)
LAND = -0.13
NEAR = (-0.11, 0.03)
INLAND = (-0.11, 1.0)
MID_IN = (0.03, 1.0)
FAR = (0.3, 1.0)

# temperature bands
POLAR, COLD, TEMPERATE, HOT = (-1.0, -0.45), (-0.45, -0.15), (-0.15, 0.2), (0.2, 1.0)
DEEP_POLAR, TUNDRA_T = (-1.0, -0.72), (-0.72, -0.45)
# hot splits by humidity into the arid and tropical bands; arid splits by temperature into Arabian/Saharan and Australian
ARID_H, TROPICAL_H = (-1.0, 0.0), (0.0, 1.0)
SAHARA_T, AUSTRALIA_T = (0.2, 0.62), (0.62, 1.0)

# erosion
MOUNTAIN, HILLS, FLAT = (-1.0, -0.22), (-0.22, 0.2), (0.2, 1.0)
NOT_MOUNTAIN = (-0.22, 1.0)

STAND_IN = {
    # polar
    'antarctic_ice_sheet': 'minecraft:ice_spikes', 'antarctic_ice_shelf': 'minecraft:snowy_beach', 'antarctic_peninsula': 'minecraft:frozen_peaks',
    'siberian_tundra': 'minecraft:snowy_plains',
    # cold
    'south_iceland_coast': 'minecraft:stony_shore', 'icelandic_highlands': 'minecraft:windswept_gravelly_hills',
    'patagonian_andes': 'minecraft:jagged_peaks', 'patagonian_steppe': 'minecraft:plains', 'fiordland': 'minecraft:old_growth_spruce_taiga',
    'southern_alps': 'minecraft:snowy_slopes', 'hokkaido_volcanic_plain': 'minecraft:meadow', 'scandinavian_taiga': 'minecraft:taiga',
    'patagonian_forest': 'minecraft:old_growth_pine_taiga',
    'azores_volcanic_islands': 'minecraft:meadow', 'aeolian_volcanic_islands': 'minecraft:stony_shore',
    # temperate
    'takachiho_gorge': 'minecraft:forest', 'japanese_ginkgo_forest': 'minecraft:birch_forest', 'japanese_lily_fields': 'minecraft:flower_forest',
    'rocky_mountain_geyser_basin': 'minecraft:meadow', 'rocky_mountain_lakes': 'minecraft:grove', 'northern_california_redwoods': 'minecraft:old_growth_spruce_taiga',
    'wulingyuan_pillars': 'minecraft:dark_forest', 'sichuan_travertine_lakes': 'minecraft:forest', 'guilin_karst': 'minecraft:forest',
    'moab_red_rock_country': 'minecraft:badlands',
    # arid
    'namib_coast': 'minecraft:desert', 'maranhao_dunes': 'minecraft:beach', 'tuwaiq_escarpment': 'minecraft:badlands',
    'najd_rocky_desert': 'minecraft:eroded_badlands', 'hejaz_wadis': 'minecraft:wooded_badlands', 'bungle_bungle_range': 'minecraft:badlands',
    'hamersley_gorges': 'minecraft:eroded_badlands', 'exmouth_peninsula': 'minecraft:desert', 'socotra_highlands': 'minecraft:savanna_plateau',
    'socotra_coast': 'minecraft:beach', 'sahel_scrub': 'minecraft:savanna', 'kimberley_scrubland': 'minecraft:windswept_savanna',
    # tropical
    'menabe_baobab_plains': 'minecraft:savanna', 'malagasy_highlands': 'minecraft:meadow', 'northern_thai_rice_terraces': 'minecraft:sparse_jungle',
    'mu_cang_chai_terraces': 'minecraft:jungle', 'ha_long_bay': 'minecraft:warm_ocean', 'phang_nga_bay': 'minecraft:mangrove_swamp',
    # oceans
    'coral_triangle_shallows': 'minecraft:warm_ocean', 'maldivian_atolls': 'minecraft:warm_ocean', 'great_barrier_reef': 'minecraft:warm_ocean',
    'sargasso_sea': 'minecraft:lukewarm_ocean', 'emperor_seamounts': 'minecraft:deep_ocean', 'great_blue_hole': 'minecraft:deep_lukewarm_ocean',
    'mid_atlantic_ridge': 'minecraft:deep_cold_ocean', 'gulf_of_mexico_brine_pools': 'minecraft:deep_lukewarm_ocean',
    'mariana_trench': 'minecraft:deep_ocean', 'polar_ocean': 'minecraft:deep_frozen_ocean',
}


def slot(biome, T=FULL, H=FULL, C=INLAND, E=FULL, W=FULL, depth=None, offset=0.0):
    return dict(biome=biome, T=T, H=H, C=C, E=E, W=W, depth=depth, offset=offset)


def layout():
    s = []
    # ------------------------------------------------------------ oceans
    # The coldest seas. Temperature and humidity sit near their extremes over whole 10-15 km regions, so the ridge
    # noise splits them (Phase 7, patch size): along its ridges (|W| < 0.22) open abyssal plain, on the shelf cold kelp forest.
    s.append(slot('polar_ocean', T=(-1.0, -0.62), C=(-1.2, LAND)))
    s.append(slot('abyssal_plain', T=(-1.0, -0.62), C=(-1.2, -0.455), W=(-0.22, 0.22)))
    s.append(slot('monterey_kelp_forest', T=(-1.0, -0.62), C=(-0.455, LAND), W=(-0.22, 0.22)))
    s.append(slot('abyssal_plain', T=(-0.62, 1.0), C=DEEP))
    # deep ocean (continentalness below -0.455 is about a tenth of the world, mostly -0.47..-0.6): split by ridge noise
    s.append(slot('mariana_trench', T=(-0.62, 1.0), C=(-1.2, -0.47), W=(-1.0, -0.36)))
    s.append(slot('gulf_of_mexico_brine_pools', T=(0.3, 1.0), C=(-1.2, -0.47), W=(-0.36, -0.14)))
    s.append(slot('mid_atlantic_ridge', T=(-0.62, 0.3), C=(-1.2, -0.47), W=(-0.09, 0.09)))
    s.append(slot('emperor_seamounts', T=(-0.15, 1.0), C=(-1.2, -0.47), W=(0.28, 1.0)))
    s.append(slot('monterey_kelp_forest', T=(-0.62, 0.2), C=SHELF))
    s.append(slot('sargasso_sea', T=HOT, H=(-1.0, 0.0), C=SHELF))
    s.append(slot('coral_triangle_shallows', T=(0.2, 0.62), H=(0.0, 1.0), C=SHELF))
    s.append(slot('great_barrier_reef', T=(0.62, 1.0), H=(0.0, 1.0), C=SHELF, W=(-1.0, 0.3)))
    s.append(slot('maldivian_atolls', T=(0.62, 1.0), H=(0.0, 1.0), C=SHELF, W=(0.3, 1.0)))
    s.append(slot('great_blue_hole', T=(0.62, 0.85), H=(0.1, 0.45), C=(-0.4, -0.2), W=(-0.3, 0.0)))          # rare, in the reef
    # ------------------------------------------------------------ polar
    s.append(slot('antarctic_ice_shelf', T=DEEP_POLAR, C=(LAND, -0.05), E=NOT_MOUNTAIN))
    s.append(slot('antarctic_ice_sheet', T=DEEP_POLAR, C=INLAND, E=NOT_MOUNTAIN))
    # (the ice sheet is split into peninsula and shelf patches by the sub-biome 'cells' rule: see gen_worldgen.biome_source)
    s.append(slot('antarctic_peninsula', T=POLAR, C=(LAND, 1.0), E=MOUNTAIN))
    s.append(slot('chukotka_tundra', T=TUNDRA_T, H=(-0.25, 1.0), C=(LAND, 0.12), E=NOT_MOUNTAIN))
    s.append(slot('siberian_tundra', T=TUNDRA_T, H=(-1.0, -0.25), C=(LAND, 1.0), E=NOT_MOUNTAIN))
    s.append(slot('siberian_tundra', T=TUNDRA_T, H=(-0.25, 1.0), C=(0.12, 1.0), E=NOT_MOUNTAIN))
    # ------------------------------------------------------------ cold
    DRY, MIDH, WET = (-1.0, -0.25), (-0.25, 0.2), (0.2, 1.0)
    s.append(slot('patagonian_steppe', T=COLD, H=DRY, C=(LAND, 1.0), E=(-0.05, 1.0)))
    s.append(slot('patagonian_forest', T=COLD, H=(-0.4, -0.1), C=INLAND, E=(-0.3, -0.05)))
    s.append(slot('patagonian_andes', T=COLD, H=DRY, C=INLAND, E=MOUNTAIN))
    s.append(slot('south_iceland_coast', T=COLD, H=MIDH, C=(LAND, -0.05), E=NOT_MOUNTAIN))
    s.append(slot('icelandic_highlands', T=COLD, H=MIDH, C=(-0.05, 0.35), E=NOT_MOUNTAIN))
    s.append(slot('hokkaido_volcanic_plain', T=(-0.3, -0.15), H=MIDH, C=(0.35, 1.0), E=NOT_MOUNTAIN))
    s.append(slot('icelandic_highlands', T=(-0.45, -0.3), H=MIDH, C=(0.35, 1.0), E=NOT_MOUNTAIN))
    s.append(slot('southern_alps', T=COLD, H=MIDH, C=INLAND, E=MOUNTAIN))
    s.append(slot('norwegian_fjords', T=COLD, H=WET, C=(LAND, 0.25), E=(-1.0, 0.0), W=(-1.0, 0.0)))
    s.append(slot('fiordland', T=COLD, H=WET, C=(LAND, 0.25), E=(-1.0, 0.0), W=(0.0, 1.0)))
    s.append(slot('scandinavian_taiga', T=COLD, H=WET, C=(LAND, 1.0), E=(0.0, 1.0)))
    s.append(slot('scandinavian_taiga', T=COLD, H=WET, C=(0.25, 1.0), E=(-1.0, 0.0)))
    # ------------------------------------------------------------ temperate
    s.append(slot('northern_california_redwoods', T=TEMPERATE, H=(0.3, 1.0), C=(LAND, 0.2), E=NOT_MOUNTAIN))
    s.append(slot('aso_grasslands', T=TEMPERATE, H=(-1.0, -0.1), C=(LAND, 1.0), E=NOT_MOUNTAIN))
    s.append(slot('japanese_lily_fields', T=TEMPERATE, H=(-0.1, 0.3), C=(LAND, 0.25), E=NOT_MOUNTAIN))
    s.append(slot('japanese_ginkgo_forest', T=TEMPERATE, H=(-0.1, 0.3), C=(0.25, 1.0), E=NOT_MOUNTAIN))
    s.append(slot('sichuan_travertine_lakes', T=TEMPERATE, H=(0.3, 1.0), C=(0.2, 1.0), E=NOT_MOUNTAIN))
    s.append(slot('takachiho_gorge', T=TEMPERATE, H=(0.0, 1.0), C=INLAND, E=(-0.45, -0.22)))
    s.append(slot('rocky_mountain_lakes', T=TEMPERATE, H=(-1.0, 0.0), C=INLAND, E=MOUNTAIN))
    s.append(slot('rocky_mountain_lakes', T=TEMPERATE, H=(0.0, 1.0), C=INLAND, E=(-1.0, -0.45)))
    s.append(slot('rocky_mountain_geyser_basin', T=(-0.05, 0.08), H=(-0.55, -0.35), C=(0.3, 1.0), E=(0.1, 1.0)))   # rare
    s.append(slot('wulingyuan_pillars', T=(0.05, 0.18), H=(0.55, 0.8), C=(0.1, 1.0), E=(-0.5, -0.1)))                # rare
    s.append(slot('guilin_karst', T=(-0.08, 0.12), H=(0.2, 0.5), C=(-0.08, 0.3), E=(-0.1, 0.5)))                   # rare
    # ------------------------------------------------------------ arid (hot, dry)
    s.append(slot('saharan_erg', T=SAHARA_T, H=(-1.0, -0.5), C=MID_IN, E=(-0.1, 1.0)))
    s.append(slot('namib_coast', T=SAHARA_T, H=(-1.0, -0.5), C=(LAND, 0.03), E=NOT_MOUNTAIN))
    s.append(slot('najd_rocky_desert', T=SAHARA_T, H=(-1.0, -0.5), C=INLAND, E=(-1.0, -0.1)))
    s.append(slot('colorado_plateau', T=SAHARA_T, H=(-0.5, -0.2), C=MID_IN, E=(-0.45, 0.3)))
    s.append(slot('tuwaiq_escarpment', T=SAHARA_T, H=(-0.5, -0.2), C=MID_IN, E=(0.3, 1.0)))
    s.append(slot('moab_red_rock_country', T=(0.3, 0.5), H=(-0.45, -0.25), C=(0.1, 1.0), E=(-0.2, 0.25)))         # rare
    s.append(slot('socotra_coast', T=SAHARA_T, H=(-0.5, 0.0), C=(LAND, 0.03), E=NOT_MOUNTAIN))
    s.append(slot('hejaz_wadis', T=SAHARA_T, H=(-0.2, 0.0), C=MID_IN, E=(-1.0, 0.1)))
    s.append(slot('sahel_scrub', T=SAHARA_T, H=(-0.2, 0.0), C=MID_IN, E=(0.1, 1.0)))
    s.append(slot('socotra_highlands', T=(0.45, 0.6), H=(-0.15, -0.02), C=(0.1, 1.0), E=(-0.6, -0.15)))          # rare
    s.append(slot('hamersley_gorges', T=AUSTRALIA_T, H=(-1.0, -0.35), C=INLAND, E=(-1.0, 0.2)))
    s.append(slot('kimberley_scrubland', T=AUSTRALIA_T, H=(-0.35, 0.0), C=INLAND, E=NOT_MOUNTAIN))
    s.append(slot('kimberley_scrubland', T=AUSTRALIA_T, H=(-1.0, -0.35), C=INLAND, E=(0.2, 1.0)))
    s.append(slot('exmouth_peninsula', T=AUSTRALIA_T, H=ARID_H, C=(LAND, 0.03), E=FULL))
    s.append(slot('bungle_bungle_range', T=(0.7, 0.85), H=(-0.3, -0.12), C=(0.15, 1.0), E=(-0.3, 0.1)))           # rare
    s.append(slot('maranhao_dunes', T=(0.25, 0.55), H=(-0.48, -0.2), C=(LAND, 0.05), E=(0.1, 1.0)))               # rare, after the coast slots it sits in
    # ------------------------------------------------------------ tropical (hot, wet)
    s.append(slot('great_rift_valley_savanna', T=HOT, H=(0.0, 0.35), C=MID_IN, E=NOT_MOUNTAIN))
    s.append(slot('menabe_baobab_plains', T=HOT, H=(0.0, 0.35), C=(LAND, 0.03), E=NOT_MOUNTAIN))
    s.append(slot('malagasy_highlands', T=HOT, H=(0.0, 0.35), C=INLAND, E=MOUNTAIN))
    s.append(slot('malagasy_highlands', T=HOT, H=(0.35, 0.65), C=MID_IN, E=FLAT))
    s.append(slot('northern_thai_rice_terraces', T=HOT, H=(0.35, 0.65), C=INLAND, E=(-1.0, 0.2)))
    s.append(slot('mu_cang_chai_terraces', T=HOT, H=(0.65, 1.0), C=INLAND, E=(-1.0, 0.0)))
    s.append(slot('northern_thai_rice_terraces', T=HOT, H=(0.65, 1.0), C=MID_IN, E=(0.0, 1.0)))
    s.append(slot('ha_long_bay', T=(0.62, 1.0), H=(0.35, 1.0), C=(LAND, 0.03), E=FULL))
    s.append(slot('phang_nga_bay', T=(0.2, 0.62), H=(0.35, 1.0), C=(LAND, 0.03), E=FULL))
    # ------------------------------------------------------------ caves (vanilla until Phase 6)
    s.append(slot('minecraft:dripstone_caves', C=(0.8, 1.0), depth=(0.2, 0.9)))
    s.append(slot('minecraft:lush_caves', H=(0.7, 1.0), depth=(0.2, 0.9)))
    s.append(slot('minecraft:deep_dark', E=(-1.0, -0.375), depth=(1.1, 1.1)))
    return s


def check(step=0.05):
    """Report surface climate points no slot covers, and points two slots claim (tie = arbitrary winner)."""
    import itertools
    surf = [x for x in layout() if x['depth'] is None]
    grid = lambda lo, hi: [round(lo + step * (i + 0.437), 4) for i in range(int(round((hi - lo) / step)))]
    gaps, ties = collections.Counter(), collections.Counter()
    for t, h, c, e, w in itertools.product(grid(-1, 1), grid(-1, 1), grid(-1.2, 1), grid(-1, 1), grid(-1, 1)):
        hit = [x['biome'] for x in surf if all(x[k][0] <= v <= x[k][1] for k, v in zip('THCEW', (t, h, c, e, w)))]
        if not hit: gaps[(t, h, c, e)] += 1
        elif len(set(hit)) > 1: ties[tuple(sorted(set(hit)))] += 1
    return gaps, ties


if __name__ == '__main__':
    g, t = check(0.1)
    print('gaps', len(g), sorted(g)[:20]); print('ties'); [print(' ', n, k) for k, n in t.most_common(30)]
