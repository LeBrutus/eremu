"""Spec A4.8 block gradients: every cliff palette becomes an ordered list, lightest first, and the surface picks an index
into it from a smooth field (realterra:gradient). Shades are the mean luminance of each block's vanilla texture
(tools/block_shades.py reads them from the Minecraft client jar). Only whitelisted natural blocks are used."""

# mean texture luminance 0..1 (Rec. 709) of the 1.21.1 textures; side texture for pillars (basalt)
SHADE = {
    'calcite': 0.878, 'white_concrete': 0.831, 'sandstone': 0.795, 'diorite': 0.739, 'white_terracotta': 0.720,
    'packed_ice': 0.694, 'blue_ice': 0.639, 'light_gray_terracotta': 0.540, 'andesite': 0.534, 'gravel': 0.503,
    'yellow_terracotta': 0.496, 'cobblestone': 0.500, 'stone': 0.492, 'mossy_cobblestone': 0.451, 'red_sandstone': 0.443,
    'dripstone_block': 0.440, 'granite': 0.438, 'tuff': 0.425, 'terracotta': 0.410, 'orange_terracotta': 0.381,
    'deepslate': 0.315, 'red_terracotta': 0.304, 'basalt': 0.287, 'smooth_basalt': 0.285, 'brown_terracotta': 0.218,
    'blackstone': 0.146, 'black_terracotta': 0.130, 'snow_block': 0.950,
}

# lithology chains (spec A4.8 examples, restricted to the natural block whitelist)
CHAINS = [
    ('granite_alpine', ['calcite', 'diorite', 'andesite', 'cobblestone', 'stone', 'tuff', 'deepslate']),
    ('limestone_karst', ['calcite', 'diorite', 'andesite', 'stone', 'tuff']),
    ('red_sandstone', ['red_sandstone', 'terracotta', 'orange_terracotta', 'red_terracotta', 'brown_terracotta']),
    ('pale_sandstone', ['sandstone', 'white_terracotta', 'light_gray_terracotta', 'yellow_terracotta', 'terracotta']),
    ('basalt_coast', ['tuff', 'deepslate', 'basalt', 'smooth_basalt', 'blackstone']),
    ('chalk', ['white_concrete', 'calcite', 'white_terracotta', 'diorite']),
    ('ice', ['snow_block', 'packed_ice', 'blue_ice']),
    ('granite_warm', ['diorite', 'granite', 'dripstone_block', 'tuff', 'deepslate']),
]

# weathering accents handled by their own rules (moss in wet creases and north faces, scree), not as gradient steps
EXCLUDE = {'mossy_cobblestone'}


def _name(b): return b.split(':', 1)[1]


def gradient(palette):
    """palette: [(block, weight, ...)] -> (steps light-first, base index, spread, chain name)."""
    pal = [(_name(e[0]), e[1]) for e in palette if _name(e[0]) not in EXCLUDE and _name(e[0]) in SHADE]
    if not pal: pal = [('stone', 1)]
    dom = max(pal, key=lambda e: e[1])[0]
    names = {b for b, _ in pal}
    chain_name, chain = next(((n, c) for n, c in CHAINS if dom in c), ('granite_alpine', CHAINS[0][1]))
    lo, hi = min(SHADE[b] for b in names) - 0.1, max(SHADE[b] for b in names) + 0.1
    steps = set(names) | {b for b in chain if lo <= SHADE[b] <= hi}
    # pad toward 4 steps (no smallpox on large faces) only with shades close to the palette's own: a one-rock biome
    # (Saharan sandstone) stays calm rather than gaining foreign blocks
    near = lambda b: min(abs(SHADE[b] - lo), abs(SHADE[b] - hi))
    rest = sorted((b for b in chain if b not in steps and near(b) <= 0.08), key=near)
    while len(steps) < 4 and rest: steps.add(rest.pop(0))
    # shade first; blocks within 0.03 of each other keep the chain's order (its colour undertone sequence)
    steps = sorted(steps, key=lambda b: (-round(SHADE[b] / 0.03), chain.index(b) if b in chain else 99))[:8]
    pos = {b: i for i, b in enumerate(steps)}
    tw = sum(w for b, w in pal if b in pos)
    base = sum(pos[b] * w for b, w in pal if b in pos) / tw
    used = [pos[b] for b, _ in pal if b in pos]
    spread = max(0.9, (max(used) - min(used)) / 2 + 0.4)
    return ['minecraft:' + b for b in steps], round(base, 2), round(spread, 2), chain_name


def rule(palette, ridge=0.6, face=1.0):
    steps, base, spread, _ = gradient(palette)
    return {'type': 'realterra:gradient', 'steps': [{'Name': b} for b in steps], 'base': base, 'spread': spread,
            'noise': 'realterra:rock_patches', 'xz_scale': 0.7, 'y_scale': 1.2, 'ridge': ridge, 'face': face, 'dither': 0.06}
