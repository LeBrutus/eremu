#!/usr/bin/env python3
"""Count floating solids in a pregenerated world: columns where solid rock sits on top of water or air that itself
lies above the ground (a block island over open water or a hole). Samples every STEP blocks in each biome area.
usage: snap_float.py <world> <biomes.tsv> [R=500] [STEP=4]   -> per biome: columns checked, floating columns, examples
"""
import sys, os
sys.path.insert(0, os.path.dirname(__file__))
import snap_scan as s

SOLID_SKIP = {'air', 'cave_air', 'water', 'lava', 'kelp', 'kelp_plant', 'seagrass', 'tall_seagrass', 'bubble_column'}


def floating(col):
    """col: [(y0, y1, name)] bottom->top. Return (y_bottom_of_float, gap) if the top solid run sits on >= 3 blocks of
    water/air with more solid below (not leaves, not plants)."""
    runs = [(a, b, n) for a, b, n in col]
    # top-most solid (not air/water/plants/leaves)
    def solid(n): return n not in SOLID_SKIP and 'leaves' not in n and 'log' not in n and not n.endswith(('grass', 'fern', 'flower'))
    i = len(runs) - 1
    while i >= 0 and not solid(runs[i][2]): i -= 1
    if i < 0: return None
    j = i
    while j >= 0 and solid(runs[j][2]): j -= 1
    if j < 0: return None
    k = j
    while k >= 0 and not solid(runs[k][2]): k -= 1
    if k < 0: return None
    gap = runs[j][1] - runs[k + 1][0] + 1 if k + 1 <= j else 0
    fluid = {runs[m][2] for m in range(k + 1, j + 1)}
    if gap >= 3 and fluid & {'water'} and not fluid & {'cave_air'} and runs[i][1] - runs[j + 1][0] < 40:
        return runs[j + 1][0], gap, runs[i][1]
    return None


def main():
    world, tsv = sys.argv[1], sys.argv[2]
    R = int(sys.argv[3]) if len(sys.argv) > 3 else 500
    STEP = int(sys.argv[4]) if len(sys.argv) > 4 else 4
    w = s.World(world)
    for line in open(tsv):
        b, x, z, d = line.split('\t')
        if x == 'NA': continue
        x, z = int(x), int(z); n = f = 0; ex = []
        for zz in range(z - R, z + R, STEP):
            for xx in range(x - R, x + R, STEP):
                col = s.column_blocks(w, xx, zz, -200, 400)
                if not col: continue
                n += 1
                r = floating(col)
                if r:
                    f += 1
                    if len(ex) < 3: ex.append((xx, zz) + r)
        print(f'{b}\t{n}\t{f}\t{ex}', flush=True)


if __name__ == '__main__':
    main()
