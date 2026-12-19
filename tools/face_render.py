#!/usr/bin/env python3
"""
Side views from a generated world, coloured by block (owner review §0: cross-sections; §5: faces).

  elevation: looking along +x (or +z) from a plane, the first solid block in each (horizontal, y) cell: what a cliff
             or tower face looks like from the side, at 1 pixel per block (scaled up).
  section:   a 1-block slice (x = const or z = const), every block coloured, water and air included.

usage: tools/face_render.py WORLD elevation|section x|z PLANE FROM TO YLO YHI OUT.png [depth=96, negative: look along -axis] [scale=3]
  elevation x 1200 -300 -100 40 260 out.png : look along +x starting at x=1200, over z -300..-100, y 40..260
"""
import sys, os, math, zlib
import numpy as np
from PIL import Image
sys.path.insert(0, os.path.dirname(__file__))
import snap_scan as ss

COL = {
    'air': (0, 0, 0, 0), 'cave_air': (0, 0, 0, 0), 'water': (40, 90, 200), 'ice': (150, 190, 240), 'packed_ice': (130, 170, 230),
    'blue_ice': (100, 150, 230), 'snow_block': (245, 248, 250), 'snow': (245, 248, 250), 'powder_snow': (240, 245, 250),
    'stone': (125, 125, 125), 'andesite': (136, 136, 136), 'diorite': (190, 190, 190), 'granite': (150, 105, 85),
    'calcite': (225, 226, 222), 'tuff': (108, 109, 102), 'deepslate': (80, 80, 82), 'cobblestone': (115, 115, 115),
    'mossy_cobblestone': (100, 120, 90), 'basalt': (75, 75, 80), 'smooth_basalt': (70, 70, 75), 'blackstone': (40, 35, 40),
    'sand': (220, 205, 150), 'black_sand': (45, 45, 50), 'dirt_path': (150, 120, 70), 'spruce_planks': (115, 85, 50), 'red_sand': (190, 105, 45), 'white_sand': (240, 238, 228), 'sandstone': (215, 200, 145),
    'red_sandstone': (180, 100, 40), 'gravel': (135, 125, 120), 'dirt': (130, 95, 65), 'coarse_dirt': (120, 85, 60),
    'grass_block': (95, 160, 60), 'podzol': (100, 70, 40), 'moss_block': (90, 130, 50), 'mud': (60, 55, 55),
    'terracotta': (150, 90, 65), 'white_terracotta': (210, 180, 160), 'orange_terracotta': (160, 85, 35),
    'yellow_terracotta': (185, 130, 35), 'red_terracotta': (140, 60, 45), 'brown_terracotta': (77, 51, 35),
    'light_gray_terracotta': (135, 107, 98), 'black_terracotta': (37, 23, 16), 'white_concrete': (207, 213, 214),
    'dripstone_block': (130, 105, 90), 'clay': (160, 165, 180), 'lava': (230, 90, 20),
}


def colour(name):
    n = name.split(':')[-1]
    if n.endswith('_slab'): n = n[:-5]
    if n in COL: return COL[n]
    if 'leaves' in n: return (50, 110, 40)
    if 'log' in n or 'wood' in n: return (95, 70, 45)
    if 'grass' in n or 'fern' in n or 'flower' in n or n in ('rice_plant', 'seagrass', 'tall_seagrass'): return (0, 0, 0, 0)
    h = zlib.crc32(n.encode())
    return (h & 255, (h >> 8) & 255, (h >> 16) & 255)


def block(world, x, y, z):
    secs = ss.chunk_blocks(world, x >> 4, z >> 4)
    s = secs.get(y >> 4)
    if s is None: return 'air'
    return s[0][s[1][y & 15, z & 15, x & 15]]


def main():
    a = sys.argv[1:]
    world, mode, axis, plane, lo, hi, ylo, yhi, out = a[0], a[1], a[2], int(a[3]), int(a[4]), int(a[5]), int(a[6]), int(a[7]), a[8]
    depth = int(a[9]) if len(a) > 9 else 96
    scale = int(a[10]) if len(a) > 10 else 3
    w = ss.World(world)
    W, H = hi - lo, yhi - ylo
    img = np.zeros((H, W, 3), np.uint8); img[:] = (200, 225, 245)
    for i in range(W):
        u = lo + i
        for j in range(H):
            y = yhi - 1 - j
            if mode == 'section':
                x, z = (plane, u) if axis == 'x' else (u, plane)
                c = colour(block(w, x, y, z))
                if len(c) == 3: img[j, i] = c
            else:
                for d in range(abs(depth)):
                    dd = d if depth > 0 else -d                  # negative depth: look along -x / -z
                    x, z = (plane + dd, u) if axis == 'x' else (u, plane + dd)
                    c = colour(block(w, x, y, z))
                    if len(c) == 3:
                        fade = 1.0 - 0.5 * d / abs(depth)            # nearer faces brighter
                        img[j, i] = [int(v * fade) for v in c]
                        break
    Image.fromarray(img).resize((W * scale, H * scale), Image.NEAREST).save(out)
    print(out)


if __name__ == '__main__':
    main()
