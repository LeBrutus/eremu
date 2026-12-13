#!/usr/bin/env python3
"""
G4 §4 half-step gate: in a generated world, the share of 1-block steps on open ground that carry a half-step
(a slab on the lower column, or a snow layer on it).

A step = two edge-adjacent dry columns whose top full ground blocks differ by exactly one. It counts as smoothed when
the lower column's top is a slab, or a snow layer lies on it. Steps under trees and on water are skipped.
Reported per biome; flat and rolling biomes (tools/biome_cells.py RELIEF) must reach 60 %.

usage: tools/halfstep_gate.py WORLD_DIR AREAS.tsv [radius_chunks]
  AREAS.tsv lines: biome <tab> x <tab> z [...]  (the snapshot planner's biomes.tsv; 'NA' lines skipped)
exit status 1 if a flat or rolling biome with at least 200 steps is below 60 %.
"""
import sys, os
from collections import defaultdict
sys.path.insert(0, os.path.dirname(__file__))
import snap_scan as ss
import biome_cells as bc

NEED = 0.60
SKIP_TOP = ('water', 'kelp', 'seagrass', 'lava')


def column_top(secs, lx, lz, terrain_y):
    """(full ground y, has half-step) of one column, from the decoded sections; None if not open ground."""
    def name(y):
        s = secs.get(y >> 4)
        if s is None: return 'air'
        names, ids = s
        return names[ids[y & 15, lz, lx]]
    y = int(terrain_y)
    n = name(y)
    if any(k in n for k in SKIP_TOP) or 'leaves' in n or n.endswith('_log') or n.endswith('_wood'):
        return None
    if n.endswith('_slab'):
        return y - 1, True
    above = name(y + 1)
    if any(k in above for k in SKIP_TOP):
        return None
    return y, above == 'snow'


def scan(world_dir, areas, r):
    w = ss.World(world_dir)
    stats = defaultdict(lambda: [0, 0])
    for bid, x, z in areas:
        cx0, cz0 = (x >> 4) - r, (z >> 4) - r
        for cx in range(cx0, cx0 + 2 * r + 1):
            for cz in range(cz0, cz0 + 2 * r + 1):
                c = w.chunk(cx, cz)
                cols = ss.chunk_columns(c)
                if cols is None: continue
                terrain, depth, biome, _ = cols
                secs = ss.chunk_blocks(w, cx, cz)
                top = [[None] * 16 for _ in range(16)]
                for lz in range(16):
                    for lx in range(16):
                        if depth[lz, lx] > 0: continue
                        top[lz][lx] = column_top(secs, lx, lz, terrain[lz, lx])
                for lz in range(16):
                    for lx in range(16):
                        a = top[lz][lx]
                        if a is None: continue
                        for dx, dz in ((1, 0), (0, 1)):
                            if lx + dx > 15 or lz + dz > 15: continue
                            b = top[lz + dz][lx + dx]
                            if b is None or abs(a[0] - b[0]) != 1: continue
                            low = a if a[0] < b[0] else b
                            bname = biome(lx, lz, a[0]).split(':')[-1]
                            st = stats[bname]
                            st[0] += 1
                            st[1] += 1 if low[1] else 0
    return stats


def main():
    world, tsv = sys.argv[1], sys.argv[2]
    r = int(sys.argv[3]) if len(sys.argv) > 3 else 3
    areas = []
    for line in open(tsv):
        p = line.strip().split('\t')
        if len(p) < 3 or p[1] == 'NA': continue
        areas.append((p[0], int(float(p[1])), int(float(p[2]))))
    stats = scan(world, areas, r)
    fails = []
    print('%-36s %-8s %8s %8s %7s' % ('biome', 'family', 'steps', 'half', 'share'))
    for b, (n, k) in sorted(stats.items()):
        fam = bc.relief_family(b)
        share = k / n if n else 0
        bad = fam in ('flat', 'rolling') and n >= 200 and share < NEED
        if bad: fails.append(b)
        print('%-36s %-8s %8d %8d %6.1f%% %s' % (b, fam or '-', n, k, 100 * share, 'FAIL' if bad else ''))
    print('RESULT:', 'PASS' if not fails else 'FAIL ' + ' '.join(fails))
    sys.exit(1 if fails else 0)


if __name__ == '__main__':
    main()
