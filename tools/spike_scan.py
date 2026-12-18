#!/usr/bin/env python3
"""
G4d §8 foreign-object scan: finds towers, pillars, spires and slabs (narrow ground that stands far above its
surroundings) in a generated world, and reports the biome each one stands in.

A sample (every STEP blocks) is a spike top when its ground stands SPIKE blocks above the 20th percentile of a
WIN-block window around it and more than NARROW blocks above the highest ground on a ring RING blocks away
in at least 5 of 8 directions (so ridges and plateaus do not count). Spike samples are grouped (8-neighbour) into objects.

usage: tools/spike_scan.py WORLD AREAS.tsv [radius_blocks=300] [--allowed b1,b2,...]
Prints every object with its biome; exit 1 if any object stands in a biome outside the allowed list
(default: the tower biomes of the review §8 and the landmark biomes).
"""
import sys, os
import numpy as np
from collections import Counter, defaultdict
sys.path.insert(0, os.path.dirname(__file__))
import snap_scan as ss

STEP, WIN, SPIKE, RING, NARROW, MIN_AREA = 4, 128, 30, 28, 18, 64
ALLOWED = {'wulingyuan_pillars', 'guilin_karst', 'ha_long_bay', 'phang_nga_bay', 'south_iceland_coast',
           # landmarks (Part B §3) and other relief that is narrow by design
           'patagonian_andes', 'antarctic_ice_sheet', 'antarctic_peninsula', 'fiordland', 'malagasy_highlands',
           'patagonian_steppe', 'moab_red_rock_country', 'alabaster_coast', 'hejaz_wadis', 'black_forest',
           'great_rift_valley_savanna', 'chukotka_tundra', 'socotra_coast', 'colorado_plateau', 'tuwaiq_escarpment'}


_W = {}


def top_block(world, x, z, y):
    w = _W.setdefault(world, ss.World(world))
    secs = ss.chunk_blocks(w, x >> 4, z >> 4)
    sec = secs.get(y >> 4)
    if sec is None: return '?'
    return sec[0][sec[1][y & 15, z & 15, x & 15]]


def objects(world, x, z, r):
    s = ss.sample(world, x - r, z - r, x + r, z + r, step=STEP)
    h = s['h']; b = s['biome']; names = s['names']
    if np.all(np.isnan(h)): return []
    hf = np.where(np.isnan(h), np.nanmedian(h), h)
    nz, nx = hf.shape
    k = WIN // STEP // 2; rr = RING // STEP
    spike = np.zeros_like(hf, bool)
    dirs = [(rr, 0), (-rr, 0), (0, rr), (0, -rr), (rr, rr), (-rr, rr), (rr, -rr), (-rr, -rr)]
    P = max(k, rr)
    pad = np.pad(hf, P, mode='edge')
    lower = np.zeros_like(hf, int)
    for di, dj in dirs:
        lower += (hf - pad[P + di:P + di + nz, P + dj:P + dj + nx]) > NARROW
    cand = (lower >= 5) & ~np.isnan(h)
    for i, j in zip(*np.nonzero(cand)):
        win = pad[i + P - k:i + P + k + 1:2, j + P - k:j + P + k + 1:2]
        if hf[i, j] - np.percentile(win, 20) >= SPIKE: spike[i, j] = True
    out = []
    seen = np.zeros_like(spike)
    for i, j in zip(*np.nonzero(spike)):
        if seen[i, j]: continue
        st = [(i, j)]; seen[i, j] = True; cells = []
        while st:
            a, c = st.pop(); cells.append((a, c))
            for da in (-1, 0, 1):
                for dc in (-1, 0, 1):
                    p, q = a + da, c + dc
                    if 0 <= p < nz and 0 <= q < nx and spike[p, q] and not seen[p, q]:
                        seen[p, q] = True; st.append((p, q))
        top = max(cells, key=lambda t: hf[t])
        bio = Counter(names[b[t]].split(':')[-1] for t in cells if b[t] >= 0).most_common(1)
        bx, bz = s['x0'] + top[1] * STEP, s['z0'] + top[0] * STEP
        if len(cells) * STEP * STEP < MIN_AREA: continue   # tree trunks (giant redwoods, bamboo) are one sample
        tb = top_block(world, s['x0'] + top[1] * STEP, s['z0'] + top[0] * STEP, int(hf[top]))
        if any(t in tb for t in ('log', 'wood', 'leaves', 'bamboo', 'mushroom', 'stem', 'planks', 'hay')): continue
        out.append((bio[0][0] if bio else '?', bx, bz, int(hf[top]), len(cells) * STEP * STEP, tb))
    return out


def main():
    a = [x for x in sys.argv[1:] if not x.startswith('--')]
    world, tsv = a[0], a[1]
    r = int(a[2]) if len(a) > 2 else 300
    allowed = set(ALLOWED)
    for x in sys.argv:
        if x.startswith('--allowed='): allowed = set(x.split('=', 1)[1].split(','))
    bad = defaultdict(list); total = 0
    done = set()
    for line in open(tsv):
        f = line.rstrip('\n').split('\t')
        if len(f) < 3 or f[1] == 'NA': continue
        for o in objects(world, int(f[1]), int(f[2]), r):
            key = (o[1] // 32, o[2] // 32)
            if key in done: continue
            done.add(key); total += 1
            if o[0] not in allowed: bad[o[0]].append(o)
    print(f'objects found: {total}; outside their biomes: {sum(len(v) for v in bad.values())}')
    for bid, objs in sorted(bad.items(), key=lambda t: -len(t[1])):
        print(f'  {bid}: {len(objs)}  e.g. ' + '; '.join(f'({o[1]},{o[2]}) y {o[3]} area {o[4]} {o[5]}' for o in objs[:4]))
    print('RESULT: ' + ('PASS' if not bad else 'FAIL'))
    sys.exit(0 if not bad else 1)


if __name__ == '__main__':
    main()
