#!/usr/bin/env python3
"""
G4 §1 relief gate: local relief and slope histograms per biome from a WorldMaps raw dump
(noise_<size>_height.f32 / _biome.u16 / _biome_ids.txt, written by the self test's noise maps).

Local relief at a pixel = max - min of the heights of the same biome within a 500 x 500 block window around it.
A flat or rolling biome fails if more than 5 % of its area exceeds its envelope (tools/biome_cells.py RELIEF).
Pixels closer than 250 blocks to the map edge are skipped. Also reports land share and slope shares.

usage: tools/relief_gate.py DUMP_PREFIX [DUMP_PREFIX...]   e.g. run/selftest/world/realterra-selftest/noise_10240
exit status 1 if any flat or rolling biome fails.
"""
import sys, os
import numpy as np
sys.path.insert(0, os.path.dirname(__file__))
import biome_cells as bc

SEA = 63
WINDOW = 500
TOL = 0.05
# biomes whose planned landforms add relief on top of a flat base (the base envelope still applies): gate limit
GATE_LIMIT = {
    'exmouth_peninsula': 150,   # flat limestone tops, cut by planned gorges (Part B): gated as dissected
    'maranhao_dunes': 45,       # flat base + dune crests 8-30 above the interdune floor (G4 §3)
}


def window_minmax(h, mask, r):
    """Max and min of h over (2r+1)^2 windows, only where mask; separable running max/min via strided shifts."""
    big = 1e9
    hi = np.where(mask, h, -big)
    lo = np.where(mask, h, big)
    for axis in (0, 1):
        hi2, lo2 = hi.copy(), lo.copy()
        for d in range(1, r + 1):
            hi2 = np.maximum(hi2, np.roll(hi, d, axis)); hi2 = np.maximum(hi2, np.roll(hi, -d, axis))
            lo2 = np.minimum(lo2, np.roll(lo, d, axis)); lo2 = np.minimum(lo2, np.roll(lo, -d, axis))
        hi, lo = hi2, lo2
    return hi, lo


def run(prefix):
    lines = open(prefix + '_biome_ids.txt').read().split('\n')
    cx, cz, size, step = map(int, lines[0].split())
    names = [l for l in lines[1:] if l]
    n = size // step
    h = np.fromfile(prefix + '_height.f32', dtype='<f4').reshape(n, n)
    b = np.fromfile(prefix + '_biome.u16', dtype='<u2').reshape(n, n)
    land = h >= SEA
    print('%s: %d x %d blocks, step %d; land %.1f %%' % (os.path.basename(prefix), size, size, step, 100 * land.mean()))
    c = n // 2
    print('  origin height %.0f (%s); land within 1,000 blocks of 0,0: %.0f %%' % (h[c, c], 'land' if h[c, c] >= SEA else 'SEA',
          100 * land[c - 1000 // step:c + 1000 // step, c - 1000 // step:c + 1000 // step].mean()))
    if size > 20000:
        return []   # the 60k map only reports land share (too coarse for relief)
    r = max(1, WINDOW // (2 * step))
    m = r  # skip the edge band
    gy, gx = np.gradient(h, step)
    slope = np.degrees(np.arctan(np.hypot(gx, gy)))
    fails = []
    sea = ~land
    if sea.sum() > 1000:
        print('  sea floor: share steeper than 20 deg %.2f %%, than 35 deg %.2f %%' % (100 * (slope[sea] > 20).mean(), 100 * (slope[sea] > 35).mean()))
    print('  %-34s %-8s %7s %8s %8s %8s %8s %8s' % ('biome', 'family', 'area%', 'relief50', 'relief95', 'over%', 'slope>10', 'slope>30'))
    for k, name in enumerate(names):
        bid = name.split(':')[-1]
        fam = bc.relief_family(bid)
        sel = (b == k) & land
        if sel.sum() < 200:
            continue
        hi, lo = window_minmax(h, sel, r)
        rel = (hi - lo)[m:-m, m:-m][sel[m:-m, m:-m]]
        if rel.size < 100:
            continue
        sl = slope[sel]
        env = GATE_LIMIT.get(bid, bc.RELIEF_FAMILIES[fam]['max_relief'] if fam else None)
        over = float((rel > env).mean()) if env else float('nan')
        bad = fam in ('flat', 'rolling') and over > TOL
        if bad:
            fails.append(bid)
        print('  %-34s %-8s %7.2f %8.0f %8.0f %8s %8.1f %8.1f %s' % (bid, fam or '-', 100 * sel.mean(), np.percentile(rel, 50),
              np.percentile(rel, 95), '-' if env is None else '%.1f' % (100 * over), 100 * (sl > 10).mean(), 100 * (sl > 30).mean(),
              'FAIL' if bad else ''))
    return fails


if __name__ == '__main__':
    allf = []
    for p in sys.argv[1:]:
        allf += run(p)
    print('RESULT:', 'PASS' if not allf else 'FAIL ' + ' '.join(sorted(set(allf))))
    sys.exit(1 if allf else 0)
