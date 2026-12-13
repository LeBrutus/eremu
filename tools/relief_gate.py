#!/usr/bin/env python3
"""
G4 §1 relief gate: local relief and slope histograms per biome from a WorldMaps raw dump
(noise_<size>_height.f32 / _biome.u16 / _biome_ids.txt, written by the self test's noise maps).

Local relief at a pixel = max - min of the heights of the same biome within a 500 x 500 block window around it,
measured on the landscape after a grey opening and closing of 48 blocks: features narrower than about 100 blocks
(a kopje or inselberg landmark, a river channel) are planned details, not the landscape's relief, and one of them
would otherwise mark a whole 500-block square as over the envelope.
A flat or rolling biome fails if more than 5 % of its area exceeds its envelope (tools/biome_cells.py RELIEF).
Planned single features (EXEMPT: the Hokkaido volcano, Part B landmarks) are left out as discs around their summits.
Pixels closer than 250 blocks to the map edge are skipped. Also reports land share and slope shares.

usage: tools/relief_gate.py DUMP_PREFIX [DUMP_PREFIX...]   e.g. run/selftest/world/realterra-selftest/noise_10240
exit status 1 if any flat or rolling biome fails.
"""
import sys, os
import numpy as np
sys.path.insert(0, os.path.dirname(__file__))
import biome_cells as bc
import landmarks

SEA = 63
WINDOW = 500
TOL = 0.05
# biomes whose planned landforms add relief on top of a flat base (the base envelope still applies): gate limit
GATE_LIMIT = {
    'exmouth_peninsula': 150,   # flat limestone tops, cut by planned gorges (Part B): gated as dissected
    'maranhao_dunes': 45,       # flat base + dune crests 8-30 above the interdune floor (G4 §3)
    'saharan_erg': 60,          # rolling: dune relief only (owner's list), on a flat base
    'namib_coast': 60,
}
# planned single features that the spec asks for on top of a flat or rolling biome are taken out of the gate: the
# volcano of each Hokkaido plain (spec §1: "Hokkaido Plain (except the single volcano)") and the Part B §3 landmarks
# (tools/landmarks.py: Malagasy granite dome, Patagonian mesa...). For each, a disc of `radius` blocks around every
# summit standing more than `rise` blocks above the biome's median height is left out.
EXEMPT = {'hokkaido_volcanic_plain': (1000, 80)}
for _b, _shape, _p in landmarks.LANDMARKS:
    if _shape in ('dome', 'mesa', 'pingo', 'kopje', 'tor', 'spire', 'twin', 'towers3') and not _p.get('sea'):
        EXEMPT.setdefault(_b, (1.6 * _p['radius'] + 40, 0.6 * _p['height']))


def cut_features(h, sel, step, radius, rise):
    """sel without a disc of `radius` blocks around each summit of h (within sel) above the median + rise."""
    sel = sel.copy()
    med = np.median(h[sel])
    n = h.shape[0]
    yy, xx = np.ogrid[:n, :n]
    rr = (radius / step) ** 2
    for _ in range(64):
        hv = np.where(sel, h, -1e9)
        k = int(np.argmax(hv))
        y, x = divmod(k, n)
        if hv[y, x] < med + rise:
            break
        sel &= (yy - y) ** 2 + (xx - x) ** 2 > rr
    return sel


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


def open_close(h, mask, r):
    """Grey opening (min then max) and closing (max then min) over (2r+1)^2 windows, within mask."""
    def mm(a, fn, fill):
        out = np.where(mask, a, fill)
        for axis in (0, 1):
            acc = out.copy()
            for d in range(1, r + 1):
                acc = fn(acc, np.roll(out, d, axis)); acc = fn(acc, np.roll(out, -d, axis))
            out = acc
        return np.where(mask, out, a)
    o = mm(mm(h, np.minimum, 1e9), np.maximum, -1e9)
    return mm(mm(o, np.maximum, -1e9), np.minimum, 1e9)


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
    fails0 = [] if h[c, c] >= SEA else ['spawn-at-sea']
    if size > 20000:
        # the 60k map reports the land share (owner: 40-55 % of a 60k map); too coarse for relief
        return fails0 + ([] if 0.40 <= land.mean() <= 0.55 else ['land-share-%.1f' % (100 * land.mean())])
    r = max(1, WINDOW // (2 * step))
    m = r  # skip the edge band
    gy, gx = np.gradient(h, step)
    slope = np.degrees(np.arctan(np.hypot(gx, gy)))
    fails = fails0
    sea = ~land
    if sea.sum() > 1000:
        print('  sea floor: share steeper than 20 deg %.2f %%, than 35 deg %.2f %%' % (100 * (slope[sea] > 20).mean(), 100 * (slope[sea] > 35).mean()))
    print('  %-34s %-8s %7s %8s %8s %8s %8s %8s' % ('biome', 'family', 'area%', 'relief50', 'relief95', 'over%', 'slope>10', 'slope>30'))
    for k, name in enumerate(names):
        bid = name.split(':')[-1]
        fam = bc.relief_family(bid)
        sel = (b == k) & land
        if bid in EXEMPT and sel.sum() >= 200:
            sel = cut_features(h, sel, step, *EXEMPT[bid])
        if sel.sum() < 200:
            continue
        hs = open_close(h, sel, max(1, 48 // step))
        hi, lo = window_minmax(hs, sel, r)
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
