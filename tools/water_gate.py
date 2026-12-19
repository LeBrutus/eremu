#!/usr/bin/env python3
"""
G4 §10 water-face gate: water must not stand as a wall. Counts still water blocks (water source, level 0) at or above
the sea surface (Y 62) that have air beside them (north, south, east or west): an unsupported vertical water face, the
"water wall" of the fjords. Flowing water (level 1-15: falls, rapids) is not counted.

usage: tools/water_gate.py WORLD AREAS.tsv RADIUS [biome ...]
  AREAS.tsv: lines "biome<TAB>x<TAB>z..." (biomes.tsv of tools/snapshot_world.sh); only the listed biomes if given.
exit status 1 if any face is found.
"""
import sys, os
import numpy as np
sys.path.insert(0, os.path.dirname(__file__))
import snap_scan as ss

SURFACE = 62
OTHER, WATER, AIR = 0, 1, 2


class Kinds:
    """Per chunk section: 16x16x16 array of OTHER / WATER (source) / AIR, cached."""
    def __init__(self, world):
        self.w = world; self.cache = {}

    def chunk(self, cx, cz):
        k = (cx, cz)
        if k in self.cache: return self.cache[k]
        if len(self.cache) > 4096: self.cache.clear()
        c = self.w.chunk(cx, cz); out = {}
        if c is not None and str(c.get('Status', '')).endswith('full'):
            for sec in c.get('sections', []):
                if sec['Y'] * 16 + 15 < SURFACE: continue
                bs = sec.get('block_states')
                if not bs: continue
                pal = bs['palette']
                lut = np.zeros(len(pal), np.int8)
                for i, p in enumerate(pal):
                    n = p['Name'].split(':')[-1]
                    if n in ('air', 'cave_air'): lut[i] = AIR
                    elif n == 'water' and p.get('Properties', {}).get('level', '0') == '0': lut[i] = WATER
                if len(pal) == 1 or 'data' not in bs:
                    out[sec['Y']] = np.full((16, 16, 16), lut[0], np.int8)
                else:
                    bits = max(4, int(np.ceil(np.log2(len(pal)))))
                    out[sec['Y']] = lut[ss.unpack(bs['data'], bits, 4096).reshape(16, 16, 16)]
        self.cache[k] = out if out or c is not None else None
        return self.cache[k]


def faces(kinds, cx, cz):
    """[(x, y, z)] of still water at Y >= SURFACE with air beside it, in chunk (cx, cz)."""
    me = kinds.chunk(cx, cz)
    if not me: return []
    nb = {d: kinds.chunk(cx + d[0], cz + d[1]) or {} for d in ((1, 0), (-1, 0), (0, 1), (0, -1))}
    found = []
    for sy, K in me.items():
        if not (K == WATER).any(): continue
        air = K == AIR                                         # [y][z][x]
        side = np.zeros_like(air)
        side[:, :, :-1] |= air[:, :, 1:]; side[:, :, 1:] |= air[:, :, :-1]
        side[:, :-1, :] |= air[:, 1:, :]; side[:, 1:, :] |= air[:, :-1, :]
        e = nb[(1, 0)].get(sy); w_ = nb[(-1, 0)].get(sy); s = nb[(0, 1)].get(sy); n = nb[(0, -1)].get(sy)
        if e is not None: side[:, :, 15] |= e[:, :, 0] == AIR
        if w_ is not None: side[:, :, 0] |= w_[:, :, 15] == AIR
        if s is not None: side[:, 15, :] |= s[:, 0, :] == AIR
        if n is not None: side[:, 0, :] |= n[:, 15, :] == AIR
        hit = (K == WATER) & side
        for y, z, x in zip(*np.nonzero(hit)):
            yy = sy * 16 + y
            if yy >= SURFACE:
                found.append((cx * 16 + x, yy, cz * 16 + z))
    return found


def main():
    a = sys.argv[1:]
    world, areas, R = a[0], a[1], int(a[2])
    only = set(a[3:])
    kinds = Kinds(ss.World(world))
    total, rows = 0, []
    for line in open(areas):
        p = line.rstrip('\n').split('\t')
        if len(p) < 3 or p[1] == 'NA' or (only and p[0] not in only): continue
        b, x, z = p[0], int(p[1]), int(p[2])
        hits = []
        for cx in range((x - R) >> 4, ((x + R) >> 4) + 1):
            for cz in range((z - R) >> 4, ((z + R) >> 4) + 1):
                hits += faces(kinds, cx, cz)
        total += len(hits)
        rows.append((b, x, z, len(hits), hits[:3]))
    for b, x, z, n, ex in sorted(rows, key=lambda r: -r[3]):
        if n: print('  %-34s %7d %7d  %6d faces  e.g. %s' % (b, x, z, n, ' '.join('%d,%d,%d' % h for h in ex)))
    print('water-face gate: %d areas, %d still-water blocks with air beside them at Y >= %d' % (len(rows), total, SURFACE))
    print('PASS' if total == 0 else 'FAIL')
    return 1 if total else 0


if __name__ == '__main__':
    sys.exit(main())
