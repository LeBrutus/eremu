"""
Climate layout of the Overworld biome source. One row per biome slot; tools/gen_worldgen.py turns this
into the multi_noise biome list in data/minecraft/worldgen/world_preset/*.json.

Parameter ranges (all noise values, roughly -1..1):
  T  temperature    H  humidity (vegetation)    C  continentalness    E  erosion    W  weirdness
Continentalness bands (as vanilla): deep ocean < -0.455 < ocean < -0.19 < coast < -0.11 < inland.
Erosion: low = mountains, high = plains. Surface biomes are emitted at depth 0 and 1 (as vanilla does),
cave biomes take a depth range.
"""
FULL = (-1.0, 1.0)
DEEP_OCEAN = (-1.2, -0.455)
OCEAN = (-0.455, -0.19)
COAST = (-0.19, -0.11)
INLAND = (-0.11, 1.0)

# Temperature bands, coldest to hottest
T_POLAR, T_COLD, T_MILD, T_ARID, T_TROPICAL = (-1.0, -0.45), (-0.45, -0.15), (-0.15, 0.2), (0.2, 0.55), (0.55, 1.0)


def slot(biome, T=FULL, H=FULL, C=INLAND, E=FULL, W=FULL, depth=None, offset=0.0):
    return dict(biome=biome, T=T, H=H, C=C, E=E, W=W, depth=depth, offset=offset)


# ---------------------------------------------------------------------------------------------
# Phase 1 placeholder layout: vanilla biomes, no rivers (Streams Reflowing supplies rivers).
# Replaced band by band from Phase 3 on.
# ---------------------------------------------------------------------------------------------
def placeholder():
    s = []
    oceans = [('frozen_ocean', 'deep_frozen_ocean', T_POLAR), ('cold_ocean', 'deep_cold_ocean', T_COLD),
              ('ocean', 'deep_ocean', T_MILD), ('lukewarm_ocean', 'deep_lukewarm_ocean', T_ARID),
              ('warm_ocean', 'warm_ocean', T_TROPICAL)]
    for shallow, deep, t in oceans:
        s.append(slot('minecraft:' + deep, T=t, C=DEEP_OCEAN))
        s.append(slot('minecraft:' + shallow, T=t, C=OCEAN))
    # coasts
    s.append(slot('minecraft:snowy_beach', T=T_POLAR, C=COAST, E=(-0.375, 1.0)))
    s.append(slot('minecraft:beach', T=(-0.45, 0.55), C=COAST, E=(-0.375, 1.0)))
    s.append(slot('minecraft:desert', T=T_TROPICAL, H=(-1.0, 0.1), C=COAST, E=(-0.375, 1.0)))
    s.append(slot('minecraft:beach', T=T_TROPICAL, H=(0.1, 1.0), C=COAST, E=(-0.375, 1.0)))
    s.append(slot('minecraft:stony_shore', C=COAST, E=(-1.0, -0.375)))
    # mountains (low erosion)
    PEAK_E, SLOPE_E = (-1.0, -0.45), (-0.45, -0.15)
    s.append(slot('minecraft:jagged_peaks', T=(-1.0, -0.15), C=INLAND, E=PEAK_E, W=(-1.0, 0.0)))
    s.append(slot('minecraft:frozen_peaks', T=(-1.0, -0.15), C=INLAND, E=PEAK_E, W=(0.0, 1.0)))
    s.append(slot('minecraft:stony_peaks', T=(-0.15, 1.0), C=INLAND, E=PEAK_E))
    s.append(slot('minecraft:grove', T=T_POLAR, C=INLAND, E=SLOPE_E))
    s.append(slot('minecraft:snowy_slopes', T=T_COLD, C=INLAND, E=SLOPE_E))
    s.append(slot('minecraft:meadow', T=T_MILD, C=INLAND, E=SLOPE_E))
    s.append(slot('minecraft:savanna_plateau', T=T_ARID, C=INLAND, E=SLOPE_E))
    s.append(slot('minecraft:badlands', T=T_TROPICAL, H=(-1.0, 0.0), C=INLAND, E=SLOPE_E))
    s.append(slot('minecraft:wooded_badlands', T=T_TROPICAL, H=(0.0, 1.0), C=INLAND, E=SLOPE_E))
    # lowlands: temperature x humidity
    LOW_E = (-0.15, 1.0)
    H1, H2, H3 = (-1.0, -0.2), (-0.2, 0.3), (0.3, 1.0)
    table = {
        T_POLAR: ('snowy_plains', 'snowy_taiga', 'snowy_taiga'),
        T_COLD: ('plains', 'taiga', 'old_growth_spruce_taiga'),
        T_MILD: ('plains', 'forest', 'dark_forest'),
        T_ARID: ('desert', 'savanna', 'sparse_jungle'),
        T_TROPICAL: ('badlands', 'savanna', 'jungle'),
    }
    for t, row in table.items():
        for h, b in zip((H1, H2, H3), row):
            s.append(slot('minecraft:' + b, T=t, H=h, C=INLAND, E=LOW_E))
    # caves
    s.append(slot('minecraft:dripstone_caves', C=(0.8, 1.0), depth=(0.2, 0.9)))
    s.append(slot('minecraft:lush_caves', H=(0.7, 1.0), depth=(0.2, 0.9)))
    s.append(slot('minecraft:deep_dark', E=(-1.0, -0.375), depth=(1.1, 1.1)))
    return s


def layout():
    return placeholder()
