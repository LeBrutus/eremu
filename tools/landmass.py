#!/usr/bin/env python3
"""
G4 §2 continent gate: land masses on a WorldMaps height dump (noise_<size>_height.f32, as for relief_gate.py).

A land mass is a 4-connected set of land pixels (height >= sea level). For every mass above MIN_KM2 it prints the
area, the equal-area width (square root of the area) and the extent (the longer side of its bounding box), and
whether it touches the map edge (its true size is then unknown). The owner asks for continents 10-25k across (spec
§1.1). "Across" is read as the equal-area width, since real continents are elongated: the gate fails when a mass is
wider than 25k, or longer than 1.5 x 25k (a mass touching the edge is measured inside the map only).

usage: tools/landmass.py DUMP_PREFIX   e.g. run/selftest/world/realterra-selftest/noise_60000
"""
import sys
from collections import deque
import numpy as np

SEA = 63
MIN_KM2 = 25
MAX_WIDTH = 25000
MAX_EXTENT = 1.5 * MAX_WIDTH


def load(prefix):
    raw = np.fromfile(prefix + '_height.f32', dtype='<f4')
    n = int(round(len(raw) ** 0.5))
    size = int(prefix.rsplit('_', 1)[1])
    return raw.reshape(n, n), size / n


def label(land):
    n, m = land.shape
    lab = np.zeros(land.shape, dtype=np.int32)
    k = 0
    for i0, j0 in zip(*np.nonzero(land)):
        if lab[i0, j0]:
            continue
        k += 1
        lab[i0, j0] = k
        q = deque([(i0, j0)])
        while q:
            i, j = q.popleft()
            for a, b in ((i + 1, j), (i - 1, j), (i, j + 1), (i, j - 1)):
                if 0 <= a < n and 0 <= b < m and land[a, b] and not lab[a, b]:
                    lab[a, b] = k
                    q.append((a, b))
    return lab, k


def main(prefix):
    h, step = load(prefix)
    land = h >= SEA
    lab, k = label(land)
    print('%s: step %.0f blocks, land %.1f %%, %d masses' % (prefix, step, 100 * land.mean(), k))
    rows = []
    for c in range(1, k + 1):
        ii, jj = np.nonzero(lab == c)
        km2 = len(ii) * step * step / 1e6
        if km2 < MIN_KM2:
            continue
        ext = (max(ii.max() - ii.min(), jj.max() - jj.min()) + 1) * step
        edge = ii.min() == 0 or jj.min() == 0 or ii.max() == lab.shape[0] - 1 or jj.max() == lab.shape[1] - 1
        rows.append((km2, (km2 ** 0.5) * 1000, ext, edge))
    rows.sort(reverse=True)
    fails = 0
    print('  %10s %12s %10s  %s' % ('km2', 'width', 'extent', 'edge'))
    for km2, w, ext, edge in rows:
        bad = w > MAX_WIDTH or ext > MAX_EXTENT
        fails += bad
        print('  %10.0f %12.0f %10.0f  %s%s' % (km2, w, ext, 'edge' if edge else '', '  OVER' if bad else ''))
    print('PASS' if not fails else 'FAIL: %d masses wider than %d or longer than %d blocks' % (fails, MAX_WIDTH, MAX_EXTENT))
    return 1 if fails else 0


if __name__ == '__main__':
    sys.exit(max(main(p) for p in sys.argv[1:]))
