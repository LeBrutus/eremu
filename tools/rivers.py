"""
River network styles per biome (Round 2, spec A5 and Part B 1.4-1.5). Written to src/main/resources/realterra_rivers.json
and read by src/main/java/com/realterra/worldgen/water/RiverNetwork.java.

rain:         how much a node of this biome feeds the rivers (0 = never starts or feeds a river: ice sheet, dune sea)
kind:         valley (gentle valley), floodplain (very gentle, wide), braided (wide gravel bed with bars), canyon (the
              river cuts down to the plain base height under a plateau: stepped walls), gorge (fixed incision, steep walls)
valley_slope: rise of the valley sides per block beyond the banks (0.35 = about 19 degrees)
incision:     extra blocks cut under the routing height (canyon: under the base height; gorge: under the terrain)
width:        width multiplier; depth: depth multiplier
banks:        surface group: temperate, cold, arid, tropical
"""

CONFIG = {
    'threshold': 14,        # rain-weighted nodes (128 x 128 blocks each) draining through a node before it carries a river
    'saturation': 260,      # flow above the threshold at which a river reaches max_width
    'min_width': 4, 'max_width': 36,
    'lake_threshold': 14,
    'jitter': 0.35,
    'max_breach': 24,       # basins with a saddle up to this many blocks over the pit drain out over it; deeper ones are closed lakes
    'min_lake_depth': 14,   # a breached basin this deep or deeper holds a lake (G4 §10: 6 strung lakes along rivers like beads)
}

V, F, B, CY, GO = 'valley', 'floodplain', 'braided', 'canyon', 'gorge'

STYLES = {
    # polar
    'antarctic_ice_sheet': dict(rain=0, banks='cold'), 'antarctic_ice_shelf': dict(rain=0, banks='cold'),
    'antarctic_peninsula': dict(rain=0.2, kind=B, banks='cold', valley_slope=0.6),
    'chukotka_tundra': dict(rain=0.8, kind=F, banks='cold', valley_slope=0.12),
    'siberian_tundra': dict(rain=1.0, kind=F, banks='cold', valley_slope=0.1),
    # cold temperate
    'south_iceland_coast': dict(rain=1.0, kind=B, banks='cold', valley_slope=0.3),
    'icelandic_highlands': dict(rain=1.2, kind=B, banks='cold', valley_slope=0.4),
    'norwegian_fjords': dict(rain=1.2, banks='cold', valley_slope=0.55),
    'patagonian_andes': dict(rain=0.8, kind=B, banks='cold', valley_slope=0.6),
    'patagonian_steppe': dict(rain=0.4, banks='cold', valley_slope=0.25),
    'fiordland': dict(rain=1.5, banks='cold', valley_slope=0.6),
    'southern_alps': dict(rain=1.0, kind=B, banks='cold', valley_slope=0.5, width=1.4),
    'hokkaido_volcanic_plain': dict(rain=1.0, banks='cold', valley_slope=0.3),
    'black_forest': dict(rain=1.1, banks='cold', valley_slope=0.4),
    'karelian_birch_forest': dict(rain=1.0, kind=F, banks='cold', valley_slope=0.2),
    'scandinavian_taiga': dict(rain=1.0, banks='cold', valley_slope=0.3),
    'patagonian_forest': dict(rain=1.0, banks='cold', valley_slope=0.4),
    # temperate
    'aso_grasslands': dict(rain=0.9), 'japanese_ginkgo_forest': dict(rain=1.0), 'japanese_lily_fields': dict(rain=1.0),
    'takachiho_gorge': dict(rain=1.2, kind=GO, incision=50),
    'rocky_mountain_geyser_basin': dict(rain=0.5, valley_slope=0.25),
    'rocky_mountain_lakes': dict(rain=1.0, valley_slope=0.5, banks='cold'),
    'northern_california_redwoods': dict(rain=1.3, valley_slope=0.45),
    'wulingyuan_pillars': dict(rain=1.3, valley_slope=0.5),
    'sichuan_travertine_lakes': dict(rain=1.2, valley_slope=0.45),
    'guilin_karst': dict(rain=1.3, kind=F, valley_slope=0.12, banks='tropical'),
    'sagano_bamboo_grove': dict(rain=1.2),
    'alabaster_coast': dict(rain=0.8),
    # arid
    'saharan_erg': dict(rain=0.05, banks='arid'), 'namib_coast': dict(rain=0.03, banks='arid'),
    'maranhao_dunes': dict(rain=0, banks='arid'),
    'tuwaiq_escarpment': dict(rain=0.1, banks='arid'), 'najd_rocky_desert': dict(rain=0.08, banks='arid'),
    'hejaz_wadis': dict(rain=0.15, banks='arid'),
    'colorado_plateau': dict(rain=1.0, kind=CY, incision=6, banks='arid'),
    'moab_red_rock_country': dict(rain=0.6, kind=GO, incision=25, banks='arid', width=0.7),
    'bungle_bungle_range': dict(rain=0.3, banks='arid'),
    'hamersley_gorges': dict(rain=0.8, kind=GO, incision=35, banks='arid'),
    'exmouth_peninsula': dict(rain=0.5, kind=GO, incision=20, banks='arid'),
    'socotra_highlands': dict(rain=0.15, banks='arid'), 'socotra_coast': dict(rain=0.15, banks='arid'),
    'sahel_scrub': dict(rain=0.3, banks='arid'), 'kimberley_scrubland': dict(rain=0.35, banks='arid'),
    # tropical
    'great_rift_valley_savanna': dict(rain=0.6, kind=F, banks='tropical', valley_slope=0.15),
    'menabe_baobab_plains': dict(rain=0.8, kind=F, banks='tropical', valley_slope=0.12),
    'malagasy_highlands': dict(rain=1.2, banks='tropical'),
    'northern_thai_rice_terraces': dict(rain=1.3, banks='tropical', valley_slope=0.45),
    'mu_cang_chai_terraces': dict(rain=1.3, banks='tropical', valley_slope=0.5),
    'ha_long_bay': dict(rain=1.0, banks='tropical'), 'phang_nga_bay': dict(rain=1.0, kind=F, banks='tropical'),
}


def config():
    biomes = {}
    for b, st in STYLES.items():
        biomes['realterra:' + b] = dict({'rain': 1.0, 'kind': V, 'valley_slope': 0.35, 'incision': 0, 'width': 1, 'depth': 1,
                                         'banks': 'temperate'}, **st)
    return dict(CONFIG, defaults={'rain': 1.0, 'kind': V, 'valley_slope': 0.35, 'incision': 0, 'width': 1, 'depth': 1,
                                  'banks': 'temperate'}, biomes=biomes)
