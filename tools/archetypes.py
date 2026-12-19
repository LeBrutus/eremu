"""
Landform archetypes (spec "Terrain shaping" table): which biomes use which archetype, with what parameters.
gen_worldgen.py chains the 2D ones onto the base height and max-combines the 3D pillar fields into the density.
Each instance gets a realterra:cell_mask of its biomes' cells, so it fades out towards their cell edges.
Parameters are documented in worldgen/density/archetype/Shapes.java (lengths in blocks, heights at verticalScale 2.5).
"""
LAND = -0.13

# (kind, biomes, params, mask options)
INSTANCES = [
    # layered plateau and canyon
    # Colorado: deep stepped canyons with a river held at one level on their floor (realterra:canyon_river)
    ('plateau_canyon', ['colorado_plateau'], {'lift': 150, 'step': 14, 'canyon_depth': 0, 'scarp': 1}, {'fade': 700}),   # round 2: canyons cut by the river network (realterra_rivers.json)
    ('plateau_canyon', ['tuwaiq_escarpment'], {'lift': 160, 'mesa_size': 3200, 'canyon_depth': 60, 'step': 24, 'scarp': 1}, {'fade': 700}),
    ('plateau_canyon', ['hejaz_wadis'], {'lift': 60, 'canyon_depth': 70, 'canyon_width': 0.1, 'step': 10, 'scarp': 1}, {'fade': 700}),
    ('plateau_canyon', ['hamersley_gorges'], {'lift': 50, 'step': 12, 'canyon_depth': 0, 'scarp': 1}, {'fade': 700}),
    ('plateau_canyon', ['exmouth_peninsula'], {'lift': 40, 'step': 10, 'canyon_depth': 0, 'scarp': 1}, {'fade': 700}),   # round 2: gorges from the river network
    # dune fields (Maranhao's interdune lagoons are a feature after terrain: realterra:dune_lagoons)
    # G4c dune model (owner review §3): curved, broken transverse and barchanoid crests from one regional wind,
    # windward 5-12 degrees, slip face ~33 degrees, crests 8-30 blocks, spacing 60-200
    # Saharan Erg: crescent dunes, star dunes and broad flat pans
    ('dunes', ['saharan_erg'], {'min_height': 8, 'max_height': 26, 'wavelength': 170, 'breakup': 0.75, 'pans': 0.7, 'star': 40,
                                'star_radius': 280, 'star_cell': 620}, {}),
    # Namib: orange sand, taller crests that taper out before the shore
    ('dunes', ['namib_coast'], {'min_height': 14, 'max_height': 40, 'angle': 1.9, 'wavelength': 260, 'breakup': 0.6,
                                'shore_taper': 18}, {}),
    # Maranhao: white dunes right behind the beach on a plain 6 blocks above the sea (the mask is full from the coast,
    # not 8 blocks above sea level as for other land); a gently hollowed interdune floor where the water table
    # rises into lagoons (realterra:dune_lagoons)
    ('dunes', ['maranhao_dunes'], {'min_height': 10, 'max_height': 26, 'wavelength': 200, 'corridor': 0.32, 'breakup': 0.85,
                                  'floor_relief': 7, 'flatten': 0.95, 'level': 6}, {'land_lo': 62, 'land_hi': 65, 'fade': 40}),
    # flooded U-valleys; the mask reaches out over the shallow sea (sea_reach) so the troughs open to it between skerries
    ('u_valley', ['norwegian_fjords', 'fiordland'], {}, {'fade': 500}),   # G4e: the 300-block trough shallows over 500 blocks (it ended in a sheer underwater wall at the cell edge)
    # volcanic cones
    ('cones', ['hokkaido_volcanic_plain'], {'cell': 3400, 'chance': 0.9, 'height': 480, 'radius': 900, 'taper': 0.45}, {'fade': 1200}),   # G4: one dominant volcano per plain, its flanks inside the plain
    ('cones', ['icelandic_highlands'], {'chance': 0.35, 'height': 450}, {}),
    ('domes', ['bungle_bungle_range'], {}, {}),
    ('towers', ['patagonian_andes'], {}, {}),
    ('contour_terraces', ['northern_thai_rice_terraces'], {'step': 3, 'reshape': 0.65, 'hill_base': 10, 'hill_height': 100}, {}),
    ('contour_terraces', ['mu_cang_chai_terraces'], {'step': 3, 'riser': 0.3, 'reshape': 0.85, 'hill_base': 8, 'hill_height': 110, 'hill_size': 380}, {}),
    # gorges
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
                                  'round': 0.8, 'undercut': 3}, {}),
    ('pillars', ['phang_nga_bay'], {'sea': 1, 'cell': 140, 'min_radius': 25, 'max_radius': 65, 'min_height': 50, 'max_height': 180,
                                    'round': 0.6, 'undercut': 3}, {}),
    # karst towers: valley floors squashed flat first, then rounded towers standing apart on them
    ('flatten', ['guilin_karst'], {'floor': 5, 'keep': 0.15}, {}),
    # (G4: the Malagasy flatten is gone: the rolling relief envelope makes its smooth hills; the flatten pulled them
    # into a flat plateau with stepped lobes)
    ('pillars', ['guilin_karst'], {'cell': 120, 'min_radius': 16, 'max_radius': 36, 'min_height': 60, 'max_height': 200,
                                   'chance': 0.55, 'round': 1, 'dome': 0.9, 'flare': 0.25}, {}),
    # slickrock plateau with sandstone fins and arches (3D)
    ('plateau_canyon', ['moab_red_rock_country'], {'lift': 50, 'step': 12, 'canyon_depth': 0, 'scarp': 1}, {'fade': 700}),   # round 2: slot canyons from the river network
    ('fins', ['moab_red_rock_country'], {}, {}),
    # Alabaster Coast (B7): the plateau stands 30-80 blocks above the sea right from the shoreline (hard land mask: the
    # lift switches on between base heights 63 and 64.5), so the coast is a sheer chalk wall
    # G4e (owner §7): one grassy chalk plateau 55 blocks over the sea, its cliff where the base crosses the coastline (the
    # 60-block terrace step rounded the coastal land down under the sea: the "flooding"; mesa tiers left gaps unlifted)
    ('plateau_canyon', ['alabaster_coast'], {'lift': 55, 'tiers': 0, 'step': 5, 'riser': 0.6, 'canyon_depth': 0}, {'land_lo': 61.5, 'land_hi': 63.0, 'fade': 40}),
    # Socotra coast: low stepped limestone benches with rounded calcite and diorite outcrops
    ('plateau_canyon', ['socotra_coast'], {'lift': 24, 'mesa_size': 500, 'step': 7, 'riser': 0.4, 'canyon_depth': 0}, {}),
    # (G4d, owner §8: the Socotra coast's small pillars are gone: towers only in Wulingyuan, Guilin, Ha Long, Phang Nga
    # and the South Iceland stacks)
    ('pillars', ['south_iceland_coast'], {'sea': 1, 'cell': 170, 'min_radius': 6, 'max_radius': 14, 'min_height': 30,
                                          'max_height': 70, 'chance': 0.2, 'undercut': 2, 'round': 0.2}, {}),
]
# lone rock hills: the owner's terrain-level rock types (realterra_rock_types.json `dome`, `inselberg`; spec 6.4), one
# instance per biome that lists them, chance per cell from the biome's relative density, size from the type
def _rock_hills():
    import json, os
    import vanilla, biome_defs
    d = json.load(open(os.path.join(vanilla.ROOT, 'src/main/resources/data/realterra/config/realterra_rock_types.json')))
    out = []
    # Colorado's inselbergs are the buttes left standing inside its river-cut canyon: the canyon is carved after the
    # landforms, so a hill added here would stand on the rim instead; skipped (see PROGRESS B7)
    skip = {'colorado_plateau'}
    for bid, e in sorted(d['biomes'].items()):
        for kind in ('inselberg', 'dome'):
            dens = e.get('types', {}).get(kind)
            if not dens or bid in skip or bid not in biome_defs.BIOMES:   # planned biomes get theirs when built
                continue
            t = d['types'][kind]
            lo, hi = t['size']
            out.append(('rock_hills', [bid], {'min_height': lo, 'max_height': hi, 'sink': t.get('sink', 0.1),
                                             'dome': 1 if kind == 'dome' else 0, 'cell': 360 if kind == 'inselberg' else 220,
                                             'aspect_lo': 0.9 if kind == 'inselberg' else 1.4, 'aspect_hi': 1.4 if kind == 'inselberg' else 2.0,
                                             'chance': round(min(0.6, 0.05 + 0.5 * dens), 2)}, {}))   # G4 §1: fewer lone bumps
    return out


INSTANCES += _rock_hills()
# Saharan Erg landmark: oases (a settled basin and pool >= 32 blocks from the ocean; the mask_out twin feeds the pool
# feature and the palms). After the rock hills, so no hill stands in a pool.
INSTANCES.append(('oasis', ['saharan_erg'], {'cell': 1500, 'chance': 0.6, 'radius': 48, 'depth': 4, 'coast': 40}, {}))
# G3: Malagasy lavaka gullies (spec biome detail: red terracotta erosion gullies cut into hillsides)
INSTANCES.append(('lavaka', ['malagasy_highlands'], {'cell': 120, 'chance': 0.5, 'length': 34, 'depth': 9, 'min_slope': 0.12}, {}))
# G4e: Takachiho's gorge cuts a raised pyroclastic plateau (on low ground the 50-block incision was capped near the sea
# and the gorge was only ~20 deep). Appended last so the other instances keep their file numbers.
INSTANCES.append(('plateau_canyon', ['takachiho_gorge'], {'lift': 60, 'tiers': 0, 'step': 4, 'riser': 0.6, 'canyon_depth': 0}, {'fade': 600}))
THREE_D = {'pillars', 'fins'}

SEA = 63


def _floor(biome):
    """Mid floor depth of an ocean biome's seabed instance."""
    for k, bs, params, opts in INSTANCES:
        if k == 'seabed' and biome in bs:
            return (params.get('floor_lo', -100) + params.get('floor_hi', -60)) / 2
    return 0


def mask_json(biomes, opts, RT):
    """realterra:cell_mask of the biomes' cells (CellMask.java). Land biomes fade out towards the sea (to their
    sea reach); ocean biomes fade in from the shore over a ramp that grows with their floor depth, so a deep floor
    starts where the base sea floor is already deep instead of as a drop at the beach."""
    import biome_cells
    m = {'type': 'realterra:cell_mask', 'noise': 'realterra:landform_a', 'height': RT + 'base_height',
         'biomes': ['realterra:' + b for b in biomes], 'fade': float(opts.get('fade', 80))}
    if all(biome_cells.is_ocean(b) for b in biomes):
        # G4 §2: ocean landforms fade over 400 blocks into the blended floor (ReliefEnvelope), no walls at cell borders
        m['fade'] = float(opts.get('fade', 400))
        m['ocean_ramp'] = float(round(max(20.0, 0.6 * (SEA - min(_floor(b) for b in biomes))), 1))
    else:
        reach = max(biome_cells.sea_reach(b) for b in biomes)
        m['land_lo'] = float(opts.get('land_lo', SEA - reach))
        m['land_hi'] = float(opts.get('land_hi', SEA - reach + (8 if reach == 0 else 12)))
    return m


# Archetype features: placed in every Overworld biome (RealTerraFeatures) and gated by the archetype masks.
FEATURES = {
    'terrace_paddies': (['northern_thai_rice_terraces', 'mu_cang_chai_terraces'], 'contour_terraces'),
    'basalt_columns': (['south_iceland_coast', 'takachiho_gorge'], None),
    'dune_lagoons': (['maranhao_dunes'], 'dunes'),
    'oasis_pools': (['saharan_erg'], 'oasis'),
}


def mask_ids(biome_list, kind=None):
    """Density function ids of the masks of the instances using these biomes (of the given kind, if any)."""
    out = []
    for i, (k, bs, params, opts) in enumerate(INSTANCES):
        if (kind is None or k == kind) and any(b in bs for b in biome_list):
            out.append('realterra:overworld/landform/%02d_%s_%s_mask' % (i, k, bs[0]))
    return out
