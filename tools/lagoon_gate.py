#!/usr/bin/env python3
"""
G4c lagoon and dune gate (owner review §3.6), on a generated world.

For each dune biome area:
  - lagoon water bodies: connected (4-neighbour) water columns whose surface is above sea level, inside the biome.
    Every body must have ONE water level: seams (two touching water columns with different surfaces) must be 0.
  - flowing water: any water block with level != 0 in the biome is a failure (no flowing water anywhere).
  - dune surface: share of open dry ground whose top block is sand / red sand / white sand (or a sand slab), and
    a list of anything else found on dune ground (stone, calcite, concrete fail §3.1).
  - lagoon distance to the sea: the closest lagoon column to an ocean column (sea-level water), in blocks.

usage: tools/lagoon_gate.py WORLD_DIR AREAS.tsv [radius_chunks=12]
exit status 1 on a seam, flowing water, or a non-sand top on more than 2 % of Maranhao's dune ground.
"""
import sys, os, math
from collections import defaultdict, Counter, deque
import numpy as np
sys.path.insert(0, os.path.dirname(__file__))
import snap_scan as ss

SEA = 63
DUNES = ('maranhao_dunes', 'saharan_erg', 'namib_coast')
SAND = ('sand', 'red_sand', 'white_sand', 'sandstone_slab', 'red_sandstone_slab', 'white_sand_slab', 'sand_slab',
        'red_sand_slab', 'smooth_sandstone_slab')


def blocks_with_levels(world, cx, cz):
    """{section_y: (names, ids)} where flowing water is named 'water_flowing'."""
    c = world.chunk(cx, cz); out = {}
    for sec in (c or {}).get('sections', []):
        bs = sec.get('block_states')
        if not bs: continue
        names = []
        for p in bs['palette']:
            n = p['Name'].replace('minecraft:', '').replace('realterra:', '')
            if n == 'water' and str(p.get('Properties', {}).get('level', '0')) != '0': n = 'water_flowing'
            names.append(n)
        if len(names) == 1 or 'data' not in bs:
            ids = np.zeros((16, 16, 16), np.int64)
        else:
            ids = ss.unpack(bs['data'], max(4, math.ceil(math.log2(len(names)))), 4096).reshape(16, 16, 16)
        out[sec['Y']] = (names, ids)
    return out


def scan_area(w, bid, x, z, r):
    surf = {}          # (x, z) -> water surface y, lagoon columns (above sea) in the biome
    ocean = []         # sea-level water columns
    flowing = 0
    tops = Counter()
    cx0, cz0 = (x >> 4) - r, (z >> 4) - r
    for cx in range(cx0, cx0 + 2 * r + 1):
        for cz in range(cz0, cz0 + 2 * r + 1):
            cols = ss.chunk_columns(w.chunk(cx, cz))
            if cols is None: continue
            terrain, depth, biome, mb = cols
            secs = blocks_with_levels(w, cx, cz)

            def name(lx, lz, y):
                s = secs.get(y >> 4)
                if s is None: return 'air'
                return s[0][s[1][y & 15, lz, lx]]
            for lz in range(16):
                for lx in range(16):
                    gx, gz = cx * 16 + lx, cz * 16 + lz
                    t = int(terrain[lz, lx]); d = int(depth[lz, lx])
                    b = biome(lx, lz, t).split(':')[-1]
                    top = t + d
                    if d > 0 and top <= SEA: ocean.append((gx, gz))
                    if b != bid: continue
                    for y in range(t + 1, t + d + 1):
                        if name(lx, lz, y) == 'water_flowing': flowing += 1
                    if d > 0 and top > SEA:
                        surf[(gx, gz)] = top
                    elif d == 0:
                        n = name(lx, lz, t)
                        if 'leaves' in n or n.endswith('_log'): continue
                        tops[n] += 1
    # bodies and seams
    seams = 0
    bodies = []
    seen = set()
    for p in surf:
        for q in ((p[0] + 1, p[1]), (p[0], p[1] + 1)):
            if q in surf and surf[q] != surf[p]: seams += 1
        if p in seen: continue
        dq = deque([p]); seen.add(p); levels = set(); n = 0
        xs, zs = [], []
        while dq:
            a = dq.popleft(); n += 1; levels.add(surf[a]); xs.append(a[0]); zs.append(a[1])
            for q in ((a[0] + 1, a[1]), (a[0] - 1, a[1]), (a[0], a[1] + 1), (a[0], a[1] - 1)):
                if q in surf and q not in seen: seen.add(q); dq.append(q)
        bodies.append((n, len(levels), max(max(xs) - min(xs), max(zs) - min(zs)) + 1))
    sea_gap = None
    if surf and ocean:
        oc = np.array(ocean); best = 1e9
        for p in list(surf)[::7]:
            dd = np.min(np.abs(oc[:, 0] - p[0]) + np.abs(oc[:, 1] - p[1]))
            best = min(best, dd)
        sea_gap = int(best)
    return dict(bodies=bodies, seams=seams, flowing=flowing, tops=tops, sea_gap=sea_gap)


def main():
    world, tsv = sys.argv[1], sys.argv[2]
    r = int(sys.argv[3]) if len(sys.argv) > 3 else 12
    w = ss.World(world)
    ok = True
    for line in open(tsv):
        f = line.split('\t')
        if len(f) < 3 or f[1] == 'NA' or f[0] not in DUNES: continue
        bid, x, z = f[0], int(f[1]), int(f[2])
        res = scan_area(w, bid, x, z, r)
        tot = sum(res['tops'].values()) or 1
        sand = sum(v for k, v in res['tops'].items() if k in SAND)
        multi = sum(1 for b in res['bodies'] if b[1] > 1)
        sizes = sorted(b[2] for b in res['bodies'])
        print(f"{bid}: dry ground {tot} columns, sand top {100 * sand / tot:.1f}%")
        print("  other tops: " + ", ".join(f"{k} {v}" for k, v in res['tops'].most_common() if k not in SAND)[:400])
        print(f"  lagoon bodies {len(res['bodies'])} (multi-level {multi}), level seams {res['seams']}, flowing water blocks {res['flowing']}")
        if sizes:
            print(f"  body sizes (longest side, blocks): min {sizes[0]} median {sizes[len(sizes) // 2]} max {sizes[-1]}; closest to sea {res['sea_gap']} blocks")
        if res['seams'] or res['flowing'] or multi: ok = False
        if bid == 'maranhao_dunes' and sand / tot < 0.98: ok = False
    print('RESULT: ' + ('PASS' if ok else 'FAIL'))
    sys.exit(0 if ok else 1)


if __name__ == '__main__':
    main()
