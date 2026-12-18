"""Surface-rule building blocks shared by the worldgen generator (vanilla rule helpers + RealTerra conditions)."""


def block(name, props=None):
    st = {'Name': name}
    if props: st['Properties'] = props
    return {'type': 'minecraft:block', 'result_state': st}


def state(name, props=None):
    st = {'Name': name}
    if props: st['Properties'] = props
    return st


def cond(c, then): return {'type': 'minecraft:condition', 'if_true': c, 'then_run': then}
def seq(*rules): return {'type': 'minecraft:sequence', 'sequence': list(rules)}
def NOT(c): return {'type': 'minecraft:not', 'invert': c}
def y_above(y, mult=0, add_sd=False): return {'type': 'minecraft:y_above', 'anchor': {'absolute': y}, 'surface_depth_multiplier': mult, 'add_stone_depth': add_sd}
def water(off=-1, mult=0, add_sd=False): return {'type': 'minecraft:water', 'offset': off, 'surface_depth_multiplier': mult, 'add_stone_depth': add_sd}
def floor(offset=0, add_sd=True, secondary=0): return {'type': 'minecraft:stone_depth', 'offset': offset, 'surface_type': 'floor', 'add_surface_depth': add_sd, 'secondary_depth_range': secondary}
def nthresh(n, lo, hi): return {'type': 'minecraft:noise_threshold', 'noise': n, 'min_threshold': lo, 'max_threshold': hi}
def biome(*ids): return {'type': 'minecraft:biome', 'biome_is': list(ids)}

# RealTerra conditions
def slope(min_deg=0.0, max_deg=90.0): return {'type': 'realterra:slope', 'min': min_deg, 'max': max_deg}
def exposed(depth=0, facing='any'): return {'type': 'realterra:exposed', 'depth': depth, 'facing': facing}
def near_surface(depth): return exposed(depth, 'self')
def soil_depth(lo=0.0, hi=6.0, base=3.0): return {'type': 'realterra:soil_depth', 'min': lo, 'max': hi, 'base': base}
def near_cliff(radius, rise): return {'type': 'realterra:near_cliff', 'radius': radius, 'rise': rise}

CLIFF_SLOPE = 45.0
REPOSE = 33.0   # angle of repose of soil and scree (spec A4.3: 32-36 degrees)
# G4 §6 (owner, A4.7): soil (grass, podzol, dirt) holds on every slope below about 40 degrees; rock shows only on
# steeper faces, ridges and wear zones
SOIL_LIMIT = 40.0


def palette(entries, xz=0.6, vertical_stretch=0.35):   # G4d (owner §5): stretched along the beds, never vertically
    """entries: [(block, weight)] or [(block, weight, props)]"""
    out = []
    for e in entries:
        out.append({'state': state(e[0], e[2] if len(e) > 2 else None), 'weight': e[1]})
    return {'type': 'realterra:palette', 'entries': out, 'noise': 'realterra:cliff_streaks', 'xz_scale': xz, 'y_scale': xz / vertical_stretch}


def strata(bands, amplitude=10.0, xz=1.0, tilt_x=0.02, tilt_z=0.0):
    """bands: [(block, thickness)]"""
    return {'type': 'realterra:strata', 'bands': [{'state': state(b), 'thickness': t} for b, t in bands],
            'noise': 'realterra:strata_offset', 'amplitude': amplitude, 'xz_scale': xz, 'tilt_x': tilt_x, 'tilt_z': tilt_z}


SCREE = palette([('minecraft:gravel', 4), ('minecraft:cobblestone', 2), ('minecraft:andesite', 1)], xz=0.35, vertical_stretch=1.0)


def cliff_rules(rock, wet=False, scree=True, slope_min=CLIFF_SLOPE, face_depth=1, top_depth=6):
    """
    Cliff painting for one biome. `rock` is a palette() or strata() rule.
    - steep columns (>= slope_min): exposed side faces and the top few blocks become rock
    - wet: north faces weather to mossy cobblestone, ledges below cliffs get moss
    - scree: gravel / cobblestone / andesite collect at cliff bases, thinning with distance
    """
    steep = slope(slope_min)
    rules = []
    if wet:
        rules.append(cond(steep, cond(exposed(0, 'north'), cond(nthresh('realterra:cliff_streaks', 0.1, 1e6), block('minecraft:mossy_cobblestone')))))
    rules.append(cond(steep, cond(exposed(face_depth), rock)))
    rules.append(cond(steep, cond(near_surface(top_depth), cond(floor(), rock))))
    # spec A4.7: below the cliff slope, worn and convex ground above the angle of repose loses its soil (soil depth
    # under 1): the rock shows through, so grass does not end in a straight line at the cliff edge
    rules.append(cond(slope(max(REPOSE, SOIL_LIMIT), max(slope_min, SOIL_LIMIT + 1)), cond(soil_depth(0.0, 1.0), cond(near_surface(2), cond(floor(), rock)))))
    if wet or scree:
        # spec A4.3: talus fan at the cliff foot, sorted fine (apex) to coarse (toe), length from the cliff's rise
        rules.append(cond(NOT(steep), cond(near_surface(1), cond(floor(0, False), talus(wet)))))
    return rules


def talus(wet):
    toe = ['minecraft:mossy_cobblestone', 'minecraft:cobblestone'] if wet else ['minecraft:cobblestone', 'minecraft:andesite']
    return {'type': 'realterra:talus', 'apex': [state('minecraft:gravel'), state('minecraft:tuff')],
            'mid': [state('minecraft:cobblestone'), state('minecraft:andesite')], 'toe': [state(b) for b in toe],
            'max_length': 40, 'min_rise': 8, 'noise': 'realterra:rock_patches'}
