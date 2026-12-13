#!/usr/bin/env python3
"""Plan gallery viewpoints for every biome of one pregenerated world.

usage: snap_plan.py <world-dir> <biomes.tsv> <seed> <out-views.tsv> <out-plan.json> [area-radius=500]

For each biome (row of biomes.tsv: id, x, z, distance from tools/snapshot_world.sh) the 1,000 x 1,000 area around
the located point is sampled (tools/snap_scan.py) and three views are planned:
  overview   oblique bird's-eye view of the biome interior (the point farthest from the biome edge)
  ground     eye level (1.7 blocks) near the signature feature, looking at it
  signature  oblique close-up of the signature feature, picked by the biome's signature kind:
             relief (cliffs, towers, peaks), canyon (water at the bottom of a deep incision), coast (land meeting the
             sea, cliffs preferred), lake (inland water), seabed (ocean floor relief) or interior (flat biomes).
"""
import sys, json, math
import numpy as np
sys.path.insert(0, __import__('os').path.dirname(__file__))
from snap_scan import sample

SEA = 63
WATER_TOP = SEA - 1   # top water block at sea level
KIND = {
    # relief: cliffs, towers, escarpments, peaks
    'relief': ['antarctic_peninsula', 'patagonian_andes', 'southern_alps', 'fiordland', 'wulingyuan_pillars',
               'guilin_karst', 'tuwaiq_escarpment', 'moab_red_rock_country', 'bungle_bungle_range',
               'icelandic_highlands', 'hokkaido_volcanic_plain', 'socotra_highlands', 'malagasy_highlands',
               'aeolian_volcanic_islands', 'azores_volcanic_islands', 'black_forest', 'great_rift_valley_savanna',
               'northern_thai_rice_terraces', 'mu_cang_chai_terraces', 'aso_grasslands', 'japanese_lily_fields',
               'kimberley_scrubland', 'najd_rocky_desert', 'saharan_erg', 'maranhao_dunes', 'patagonian_forest',
               'northern_california_redwoods', 'japanese_ginkgo_forest', 'sagano_bamboo_grove', 'scandinavian_taiga',
               'antarctic_ice_sheet', 'sahel_scrub', 'menabe_baobab_plains', 'patagonian_steppe'],
    'canyon': ['colorado_plateau', 'takachiho_gorge', 'hamersley_gorges', 'hejaz_wadis', 'norwegian_fjords'],
    'coast': ['alabaster_coast', 'south_iceland_coast', 'namib_coast', 'socotra_coast', 'exmouth_peninsula',
              'antarctic_ice_shelf', 'ha_long_bay', 'phang_nga_bay'],
    'lake': ['rocky_mountain_lakes', 'sichuan_travertine_lakes', 'rocky_mountain_geyser_basin',
             'rocky_mountain_hot_spring', 'karelian_birch_forest', 'chukotka_tundra', 'siberian_tundra',
             'river_arid', 'river_cold', 'river_temperate', 'river_tropical'],
}


def kind_of(b, is_ocean):
    for k, lst in KIND.items():
        if b in lst: return k
    return 'seabed' if is_ocean else 'relief'


def shift_stack(a, r, fn, fill):
    """Separable max/min filter over a (2r+1)^2 window."""
    out = a.copy()
    for axis in (0, 1):
        acc = out.copy()
        for d in range(1, r + 1):
            for s in (d, -d):
                sh = np.roll(out, s, axis=axis)
                if axis == 0:
                    if s > 0: sh[:s, :] = fill
                    else: sh[s:, :] = fill
                else:
                    if s > 0: sh[:, :s] = fill
                    else: sh[:, s:] = fill
                acc = fn(acc, sh)
        out = acc
    return out


def edge_distance(mask, cap=80):
    d = np.zeros(mask.shape, int); cur = mask.copy()
    for i in range(cap):
        if not cur.any(): break
        d[cur] += 1
        cur = cur & np.roll(cur, 1, 0) & np.roll(cur, -1, 0) & np.roll(cur, 1, 1) & np.roll(cur, -1, 1)
        cur[0, :] = cur[-1, :] = cur[:, 0] = cur[:, -1] = False
    return d


def plan_biome(world, b, cx, cz, R, step=4):
    s = sample(world, cx - R, cz - R, cx + R, cz + R, step)
    h, dep, B, names = s['h'], s['depth'], s['biome'], s['names']
    tid = names.index('realterra:' + b) if ('realterra:' + b) in names else -1
    mask = (B == tid) & ~np.isnan(h)
    n = int(mask.sum())
    if n < 20:
        return None, {'biome': b, 'error': f'only {n} samples of the biome in the area'}
    hh = np.nan_to_num(h, nan=float(np.nanmin(h)) if np.isfinite(np.nanmin(h)) else 0.0)
    surface = hh + dep                                # water surface (or ground)
    ocean = (dep > 0) & (np.abs(surface - WATER_TOP) < 0.6)
    is_ocean = ocean[mask].mean() > 0.6
    xs = cx - R + np.arange(h.shape[1]) * step
    zs = cz - R + np.arange(h.shape[0]) * step
    ed = edge_distance(mask)
    # interior point: far from the edge, ties -> nearest to the biome centroid
    iz, ix = np.nonzero(mask)
    mz, mx = iz.mean(), ix.mean()
    score = ed * 1000.0 - np.hypot(np.arange(h.shape[0])[:, None] - mz, np.arange(h.shape[1])[None, :] - mx)
    score[~mask] = -1e18
    pz, px = np.unravel_index(np.argmax(score), score.shape)
    inner = (int(xs[px]), int(zs[pz]))
    kind = kind_of(b, is_ocean)
    rng = shift_stack(hh, 6, np.maximum, -1e9) - shift_stack(hh, 6, np.minimum, 1e9)   # relief in ~50 blocks
    deep_ok = mask & (ed >= 3)
    sig = None; facing = None; why = ''
    if kind == 'canyon':
        rim = shift_stack(hh, 12, np.maximum, -1e9)
        incision = rim - hh
        sc = np.where(deep_ok & (dep > 0) & ~ocean, incision, -1)
        if sc.max() > 8: why = f'water {sc.max():.0f} blocks below the rim'
        else:
            sc = np.where(deep_ok, incision, -1); why = f'deepest incision {sc.max():.0f} blocks (no water found)'
    elif kind == 'coast':
        sea_near = shift_stack(ocean.astype(float), 6, np.maximum, 0) > 0
        land = (dep == 0) & (hh >= SEA - 1)
        sc = np.where(mask & land & sea_near, rng + (hh - SEA), -1)
        why = 'land next to the sea, highest relief' if sc.max() > 0 else ''
        if sc.max() <= 0: sc = np.where(deep_ok, rng, -1); why = 'no coast found: highest relief'
    elif kind == 'lake':
        inland = (dep > 0) & ~ocean
        cnt = shift_stack(inland.astype(float), 4, np.maximum, 0)
        sc = np.where(mask & inland, rng + 5 * cnt, -1)
        why = 'inland water'
        if sc.max() <= 0: sc = np.where(deep_ok, rng, -1); why = 'no inland water found: highest relief'
    elif kind == 'seabed':
        sc = np.where(deep_ok, rng, -1); why = 'seabed relief'
    else:
        sc = np.where(deep_ok, rng, -1); why = f'highest relief ({rng[deep_ok].max() if deep_ok.any() else 0:.0f} blocks in 50)'
        if sc.max() < 0: sc = np.where(mask, rng, -1)
    qz, qx = np.unravel_index(np.argmax(sc), sc.shape)
    sig = (int(xs[qx]), int(zs[qz]))
    # look uphill at the signature (camera on the low side); coasts: look from the sea
    gz, gx = np.gradient(shift_stack(hh, 2, np.maximum, -1e9))
    w = slice(max(0, qz - 4), qz + 5), slice(max(0, qx - 4), qx + 5)
    vx, vz = float(gx[w].mean()), float(gz[w].mean())
    if kind == 'coast':
        oz, ox = np.nonzero(ocean[w])
        if len(oz): vx, vz = float(4 - ox.mean()), float(4 - oz.mean())   # from the sea towards the land
    facing = (math.degrees(math.atan2(vx, -vz)) + 360) % 360 if abs(vx) + abs(vz) > 1e-6 else 0.0
    # ground camera: a dry low point 40-90 blocks in front of the signature (on the camera side), looking at it
    fx, fz = math.sin(math.radians(facing)), -math.cos(math.radians(facing))
    best = None
    for dist in (60, 45, 80, 30, 100):
        gxp, gzp = sig[0] - fx * dist, sig[1] - fz * dist
        jx, jz = int(round((gxp - xs[0]) / step)), int(round((gzp - zs[0]) / step))
        if 0 <= jx < h.shape[1] and 0 <= jz < h.shape[0]:
            best = (int(gxp), int(gzp), float(hh[jz, jx]), float(dep[jz, jx])); break
    if best is None: best = (inner[0], inner[1], float(hh[pz, px]), float(dep[pz, px]))
    hsig = float(hh[qz, qx])
    dground = math.hypot(sig[0] - best[0], sig[1] - best[1]) or 1
    gy = best[2] + best[3]
    pitch_g = -math.degrees(math.atan2(hsig + 6 - (gy + 1.7), dground)) * 0.8
    pitch_g = max(-35, min(25, pitch_g))
    gface = (math.degrees(math.atan2(sig[0] - best[0], -(sig[1] - best[1]))) + 360) % 360
    ov_face = (math.degrees(math.atan2(sig[0] - inner[0], -(sig[1] - inner[1]))) + 360) % 360 \
        if math.hypot(sig[0] - inner[0], sig[1] - inner[1]) > 40 else facing
    views = [
        ('overview', 'orbit', inner[0], inner[1], 170, 35, ov_face),
        # the camera's ground is the top of water or land (MOTION_BLOCKING_NO_LEAVES): oceans get an underwater view
        # 8 blocks above the seabed, everything else stands at eye height on the ground or water surface
        ('ground', 'eye', best[0], best[1], (8 - best[3]) if kind == 'seabed' else 1.7,
         12 if kind == 'seabed' else pitch_g, gface),
        ('signature', 'orbit', sig[0], sig[1], 95, 26, facing),
    ]
    info = {'biome': b, 'kind': kind, 'why': why, 'samples': n, 'area_fraction': round(n / mask.size, 3),
            'ocean_fraction': round(float(ocean[mask].mean()), 2), 'interior': inner, 'interior_edge_dist': int(ed[pz, px]) * step,
            'signature': sig, 'signature_height': hsig, 'relief50_max': float(rng[mask].max()),
            'height_range': [float(hh[mask].min()), float(hh[mask].max())], 'facing': round(facing),
            'located': [cx, cz]}
    return views, info


def main():
    world, btsv, seed, out_views, out_plan = sys.argv[1:6]
    R = int(sys.argv[6]) if len(sys.argv) > 6 else 500
    rows = [l.rstrip('\n').split('\t') for l in open(btsv) if l.strip()]
    plan = []; lines = []
    for b, x, z, d in rows:
        if x == 'NA':
            plan.append({'biome': b, 'error': 'not found by /locate'}); continue
        try:
            views, info = plan_biome(world, b, int(x), int(z), R)
        except Exception as e:
            views, info = None, {'biome': b, 'error': repr(e)}
        info['seed'] = seed
        plan.append(info)
        if views:
            for name, mode, tx, tz, a, bb, f in views:
                lines.append(f'{seed}_{b}_{name}\t{mode}\t{tx}\t{tz}\t{a:.1f}\t{bb:.1f}\t{f:.0f}')
        print(b, info.get('kind'), info.get('why') or info.get('error'), flush=True)
    open(out_views, 'w').write('\n'.join(lines) + '\n')
    json.dump(plan, open(out_plan, 'w'), indent=1)


if __name__ == '__main__':
    main()
