#!/usr/bin/env python3
"""Height-shaded map of a pregenerated area (gallery maps and checks).
usage: snap_hmap.py <world> <cx> <cz> <radius> <out.png> [step=4] [--biomes]
Water: blue by depth. Land: hypsometric tint with hillshade. Dry ground below sea level (63): red. --biomes draws the
biome borders in black.
"""
import sys, os
import numpy as np
from PIL import Image
sys.path.insert(0, os.path.dirname(__file__))
import snap_scan as s


def render(world, cx, cz, R, step=4, borders=False):
    r = s.sample(world, cx - R, cz - R, cx + R, cz + R, step=step)
    h = np.array(r['h'], float); d = np.array(r['depth'], float); b = np.array(r['biome'])
    missing = np.isnan(h) if h.dtype.kind == 'f' else np.zeros_like(h, bool)
    h = np.nan_to_num(h, nan=63)
    gy, gx = np.gradient(h, step)
    shade = np.clip(0.75 + (-gx - gy) * 0.35, 0.35, 1.25)
    t = np.clip((h - 63) / 450.0, 0, 1)
    stops = np.array([[0, 70, 140, 60], [0.12, 150, 170, 80], [0.3, 170, 140, 90], [0.6, 140, 120, 110], [1, 250, 250, 250]], float)
    rgb = np.stack([np.interp(t, stops[:, 0], stops[:, k]) for k in (1, 2, 3)], -1) * shade[..., None]
    water = d > 0
    deep = np.clip(d / 80.0, 0, 1)[..., None]
    rgb[water] = (np.array([90, 160, 220]) * (1 - deep) + np.array([10, 30, 90]) * deep)[water]
    rgb[(~water) & (h < 62.5)] = [230, 30, 30]
    rgb[missing] = [0, 0, 0]
    if borders:
        e = np.zeros_like(water)
        e[1:, :] |= b[1:, :] != b[:-1, :]; e[:, 1:] |= b[:, 1:] != b[:, :-1]
        rgb[e] = [0, 0, 0]
    return Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8)), r


if __name__ == '__main__':
    a = [x for x in sys.argv[1:] if not x.startswith('--')]
    im, _ = render(a[0], int(a[1]), int(a[2]), int(a[3]), int(a[5]) if len(a) > 5 else 4, '--biomes' in sys.argv)
    im.save(a[4])
