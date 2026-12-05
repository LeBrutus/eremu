"""
Landform archetypes (spec "Terrain shaping" table): which biomes use which archetype, with what parameters.
gen_worldgen.py chains the 2D ones onto the base height and max-combines the 3D pillar fields into the density.
Each instance gets a realterra:climate_mask built from its biomes' climate slots, so it fades out at their edges.
Parameters are documented in worldgen/density/archetype/Shapes.java (lengths in blocks, heights at verticalScale 2.5).
"""
LAND = -0.13

# (kind, biomes, params, mask options)
INSTANCES = [
    # layered plateau and canyon
    ('plateau_canyon', ['colorado_plateau'], {}, {}),
    ('plateau_canyon', ['tuwaiq_escarpment'], {'lift': 160, 'mesa_size': 3200, 'canyon_depth': 60, 'step': 24}, {}),
    ('plateau_canyon', ['hejaz_wadis'], {'lift': 60, 'canyon_depth': 70, 'canyon_width': 0.1, 'step': 10}, {}),
    ('plateau_canyon', ['hamersley_gorges'], {'lift': 50, 'step': 12, 'canyon_depth': 0}, {}),
    ('plateau_canyon', ['exmouth_peninsula'], {'lift': 40, 'step': 10, 'canyon_depth': 50}, {}),
    # dune fields (Maranhao's interdune lagoons are a feature after terrain: realterra:dune_lagoons)
    ('dunes', ['saharan_erg'], {}, {}),
    ('dunes', ['namib_coast'], {'max_height': 50, 'angle': 1.9, 'wavelength': 260}, {}),
    ('dunes', ['maranhao_dunes'], {'min_height': 6, 'max_height': 30, 'wavelength': 150, 'network': 0.8,
                                  'breakup': 0.0, 'flat_floor': 0.3, 'flatten': 0.95}, {}),
    ('dunes', ['socotra_coast'], {'min_height': 5, 'max_height': 25, 'wavelength': 160}, {}),
    # flooded U-valleys; the mask reaches out over the shallow shelf so the troughs open to the sea between skerries
    ('u_valley', ['norwegian_fjords', 'fiordland'], {}, {'c_lo': -0.19}),
    # volcanic cones
    ('cones', ['hokkaido_volcanic_plain'], {}, {}),
    ('cones', ['icelandic_highlands'], {'chance': 0.35, 'height': 450}, {}),
    ('cones', ['southern_alps'], {'chance': 0.25, 'height': 500, 'crater_depth': 25}, {}),
    ('domes', ['bungle_bungle_range'], {}, {}),
    ('towers', ['patagonian_andes'], {}, {}),
    ('contour_terraces', ['northern_thai_rice_terraces'], {'step': 3}, {}),
    ('contour_terraces', ['mu_cang_chai_terraces'], {'step': 4, 'riser': 0.3}, {}),
    # gorges
    ('gorge', ['takachiho_gorge'], {'min_depth': 30, 'max_depth': 80, 'width': 0.016}, {}),
    ('gorge', ['hamersley_gorges'], {'min_depth': 30, 'max_depth': 100}, {}),
    ('gorge', ['icelandic_highlands'], {'min_depth': 40, 'max_depth': 120, 'size': 900}, {}),
    # sea floors (spec "Ocean biomes": floor depth per biome); the atoll rings stand on the Maldives floor
    ('seabed', ['abyssal_plain'], {'floor_lo': -300, 'floor_hi': -255, 'wavelength': 900, 'crags': 14}, {}),
    ('seabed', ['polar_ocean'], {'floor_lo': -150, 'floor_hi': -55, 'wavelength': 700}, {}),
    ('seabed', ['mariana_trench'], {'floor_lo': -330, 'floor_hi': -300, 'wavelength': 400, 'trench': 165, 'trench_step': 20}, {}),
    ('seabed', ['mid_atlantic_ridge'], {'floor_lo': -200, 'floor_hi': -150, 'wavelength': 300, 'rift': 100}, {}),
    ('seabed', ['gulf_of_mexico_brine_pools'], {'floor_lo': -290, 'floor_hi': -210, 'wavelength': 500}, {}),
    ('seabed', ['emperor_seamounts'], {'floor_lo': -262, 'floor_hi': -240, 'wavelength': 600}, {}),
    ('cones', ['emperor_seamounts'], {'cell': 1300, 'radius': 520, 'height': 320, 'crater_depth': 0, 'crater_radius': 60,
                                      'chance': 0.8, 'min_mask': 0.3}, {}),
    ('seabed', ['monterey_kelp_forest'], {'floor_lo': -40, 'floor_hi': 20, 'wavelength': 450}, {}),
    ('seabed', ['sargasso_sea'], {'floor_lo': -120, 'floor_hi': -62, 'wavelength': 700, 'ridges': 22}, {}),
    ('seabed', ['coral_triangle_shallows'], {'floor_lo': 40, 'floor_hi': 55, 'wavelength': 400}, {}),
    ('seabed', ['great_barrier_reef'], {'floor_lo': 22, 'floor_hi': 50, 'wavelength': 500, 'terrace': 7, 'channels': 16}, {}),
    ('seabed', ['great_blue_hole'], {'floor_lo': 44, 'floor_hi': 52, 'wavelength': 300}, {}),
    ('blue_hole', ['great_blue_hole'], {'floor': -300}, {}),
    ('seabed', ['maldivian_atolls'], {'floor_lo': -215, 'floor_hi': -190, 'wavelength': 600}, {}),
    ('atoll', ['maldivian_atolls'], {'deepen': 0}, {}),
    ('ice_shelf', ['antarctic_ice_shelf'], {}, {}),
    # pillar fields (3D)
    ('pillars', ['wulingyuan_pillars'], {'cell': 46, 'min_radius': 6, 'max_radius': 15, 'min_height': 60, 'max_height': 300,
                                         'chance': 0.7, 'round': 0.3}, {}),
    ('pillars', ['ha_long_bay'], {'sea': 1, 'cell': 120, 'min_radius': 20, 'max_radius': 55, 'min_height': 40, 'max_height': 120,
                                  'round': 0.8, 'undercut': 3}, {'c_lo': -0.19}),
    ('pillars', ['phang_nga_bay'], {'sea': 1, 'cell': 140, 'min_radius': 25, 'max_radius': 65, 'min_height': 50, 'max_height': 180,
                                    'round': 0.6, 'undercut': 3}, {'c_lo': -0.19}),
    # karst towers: valley floors squashed flat first, then rounded towers standing apart on them
    ('flatten', ['guilin_karst'], {'floor': 5, 'keep': 0.15}, {}),
    ('pillars', ['guilin_karst'], {'cell': 120, 'min_radius': 16, 'max_radius': 36, 'min_height': 60, 'max_height': 200,
                                   'chance': 0.55, 'round': 1, 'dome': 0.9, 'flare': 0.25}, {}),
    # slickrock plateau with sandstone fins and arches (3D)
    ('plateau_canyon', ['moab_red_rock_country'], {'lift': 50, 'step': 12, 'canyon_depth': 40, 'canyon_width': 0.06}, {}),
    ('fins', ['moab_red_rock_country'], {}, {}),
    ('pillars', ['south_iceland_coast'], {'sea': 1, 'cell': 170, 'min_radius': 6, 'max_radius': 14, 'min_height': 30,
                                          'max_height': 70, 'chance': 0.2, 'undercut': 2, 'round': 0.2}, {}),
]
THREE_D = {'pillars', 'fins'}

FADE = {'T': 0.04, 'H': 0.04, 'C': 0.03, 'E': 0.05, 'W': 0.04}


def _inside(p, s):
    return all(s[k][0] < p[k] < s[k][1] for k in 'THCEW')


def mask_slots(slots, biomes, opts):
    """Slots of the given biomes, with each face that another slot of the set continues across opened up to
    that slot's far bound (otherwise the mask would dip to 0 along internal seams)."""
    mine = [dict(s) for s in slots if s['biome'] in biomes and s['depth'] is None]
    out = []
    for s in mine:
        r = {k: list(s[k]) for k in 'THCEW'}
        for k in 'THCEW':
            mid = {q: (s[q][0] + s[q][1]) / 2 for q in 'THCEW'}
            for side, sgn in ((0, -1), (1, 1)):
                p = dict(mid); p[k] = s[k][side] + sgn * 1e-4
                for o in mine:
                    if o is not s and _inside(p, o):
                        r[k][side] = o[k][side] if sgn > 0 and o[k][1] > r[k][1] or sgn < 0 and o[k][0] < r[k][0] else r[k][side]
        if 'c_lo' in opts and abs(s['C'][0] - LAND) < 1e-6:
            r['C'][0] = opts['c_lo']
        out.append(r)
    return out


def fades(ms):
    f = []
    for k in 'THCEW':
        w = min((s[k][1] - s[k][0]) for s in ms) if ms else 1.0
        f.append(round(max(0.01, min(FADE[k], w / 3)), 4))
    return f


def mask_json(slots, biomes, opts, RT):
    ms = mask_slots(slots, biomes, opts)
    return {'type': 'realterra:climate_mask', 'temperature': RT + 'temperature', 'humidity': RT + 'humidity',
            'continents': RT + 'continents', 'erosion': RT + 'erosion', 'weirdness': RT + 'ridges',
            'slots': [{'t': s['T'], 'h': s['H'], 'c': s['C'], 'e': s['E'], 'w': s['W']} for s in ms],
            'fade': fades(ms)}


# Archetype features: placed in every Overworld biome (RealTerraFeatures) and gated by the archetype masks.
FEATURES = {
    'gorge_water': (['takachiho_gorge', 'hamersley_gorges', 'icelandic_highlands'], 'gorge'),
    'terrace_paddies': (['northern_thai_rice_terraces', 'mu_cang_chai_terraces'], 'contour_terraces'),
    'basalt_columns': (['south_iceland_coast', 'takachiho_gorge'], None),
    'dune_lagoons': (['maranhao_dunes'], 'dunes'),
}


def mask_ids(biome_list, kind=None):
    """Density function ids of the masks of the instances using these biomes (of the given kind, if any)."""
    out = []
    for i, (k, bs, params, opts) in enumerate(INSTANCES):
        if (kind is None or k == kind) and any(b in bs for b in biome_list):
            out.append('realterra:overworld/landform/%02d_%s_%s_mask' % (i, k, bs[0]))
    return out
