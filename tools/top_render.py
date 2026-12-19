#!/usr/bin/env python3
"""
Top-down view of a generated world, coloured by the top block and hill-shaded (owner review §7: biome overviews).

Each pixel is one column (or every STEP-th): the top solid block or leaves (OCEAN_FLOOR heightmap), with water drawn
over it, lighter where shallow. Shading comes from the slope of the top surface.

usage: tools/top_render.py WORLD X Z RADIUS OUT.png [step=2] [scale=1]
"""
import sys, os
import numpy as np
from PIL import Image
sys.path.insert(0, os.path.dirname(__file__))
import snap_scan as ss
from face_render import colour, block


def render(world_dir, cx, cz, R, out, step=2, scale=1):
    w = ss.World(world_dir)
    n = 2 * R // step
    top = np.full((n, n), np.nan); dep = np.zeros((n, n)); rgb = np.zeros((n, n, 3))
    cache = {}
    for iz in range(n):
        z = cz - R + iz * step
        for ix in range(n):
            x = cx - R + ix * step
            ck = (x >> 4, z >> 4)
            if ck not in cache:
                c = w.chunk(*ck)
                cache[ck] = None
                if c is not None and str(c.get('Status', '')).endswith('full'):
                    hm = c['Heightmaps']
                    of = ss.unpack(hm['OCEAN_FLOOR'], 11, 256).reshape(16, 16) + ss.MIN_Y
                    mb = ss.unpack(hm['MOTION_BLOCKING_NO_LEAVES'], 11, 256).reshape(16, 16) + ss.MIN_Y
                    cache[ck] = (of, mb)
            cc = cache[ck]
            if cc is None:
                continue
            of, mb = cc
            y = int(of[z & 15, x & 15]) - 1
            name = block(w, x, y, z)
            col = colour(name)
            while len(col) == 4 and y > ss.MIN_Y:      # plants: the block under them
                y -= 1; col = colour(block(w, x, y, z))
            d = max(0, int(mb[z & 15, x & 15]) - 1 - y)
            if d > 0 and block(w, x, y + 1, z) not in ('water', 'ice', 'packed_ice', 'blue_ice'):
                d = 0
            top[iz, ix] = y; dep[iz, ix] = d; rgb[iz, ix] = col[:3]
    h = np.nan_to_num(top, nan=63)
    gy, gx = np.gradient(h, step)
    shade = np.clip(1.0 + (-gx - gy) * 0.35, 0.45, 1.5)
    img = rgb * shade[..., None]
    wat = dep > 0
    a = np.clip(dep / 12.0, 0.35, 0.9)[..., None]
    img[wat] = (img * (1 - a) + np.array([40, 90, 200]) * a)[wat]
    img[np.isnan(top)] = (0, 0, 0)
    im = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8))
    if scale > 1:
        im = im.resize((n * scale, n * scale), Image.NEAREST)
    im.save(out)
    print(out, 'top y %.0f-%.0f' % (np.nanpercentile(top, 2), np.nanpercentile(top, 98)))


if __name__ == '__main__':
    a = sys.argv[1:]
    render(a[0], int(a[1]), int(a[2]), int(a[3]), a[4], int(a[5]) if len(a) > 5 else 2, int(a[6]) if len(a) > 6 else 1)
