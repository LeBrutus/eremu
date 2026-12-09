"""
Original plant textures (spec section 4), drawn procedurally: no texture is copied from another mod or recoloured from
vanilla art. 16 x 16 RGBA, cross-plane plants, 3 variants each.
- pampas grass: 2 blocks; lower dense green-olive blades, some arching; upper 3-5 white/cream feathery plumes at
  different heights, the tallest reaching the top of the upper block.
- susuki silver grass: about 1.5 blocks; olive blades, golden-tan plumes; the upper texture fills its lower half only.
"""
import math, random
from PIL import Image

W = 16


def _put(img, x, y, c):
    if 0 <= x < W and 0 <= y < 2 * W:
        img.putpixel((x, y), c)


def _blade(img, rng, x0, top, lean, arch, cols):
    """A leaf blade from the bottom (y=2W-1) up to `top` (in a 16 x 32 canvas), bending by lean, tip arching over."""
    h = 2 * W - 1 - top
    for k in range(h + 1):
        t = k / max(1, h)
        x = x0 + lean * t + arch * t * t * t
        y = 2 * W - 1 - k + int(round(arch * 0.6 * t ** 4 * abs(arch)))   # arching tips droop
        c = cols[0] if t < 0.35 else cols[1] if t < 0.75 else cols[2]
        _put(img, int(round(x)), y, c)


def _plume(img, rng, x0, top, length, cols, droop=0.0, fullness=1.6):
    """A feathery plume: a stem with short side barbs, denser and paler at the head; `droop` bends the head over."""
    for k in range(length):
        t = k / max(1, length - 1)
        x = x0 + droop * t * t * 3
        y = top + k
        c = cols[rng.randrange(len(cols))]
        _put(img, int(round(x)), y, c)
        width = fullness * math.sin(math.pi * min(1.0, (1 - t) * 1.15)) + 0.4
        for side in (-1, 1):
            for w in range(1, int(width) + 1):
                if rng.random() < 0.95 - 0.18 * w:
                    _put(img, int(round(x)) + side * w, y + (1 if rng.random() < 0.3 else 0), cols[rng.randrange(len(cols))])
    # stem below the plume
    for y in range(top + length, 2 * W):
        if rng.random() < 0.85:
            _put(img, int(round(x0)), y, (150, 140, 92, 255))


def _split(img):
    return img.crop((0, W, W, 2 * W)), img.crop((0, 0, W, W))   # lower block, upper block


def pampas(variant):
    rng = random.Random(1000 + variant)
    img = Image.new('RGBA', (W, 2 * W), (0, 0, 0, 0))
    greens = [((62, 82, 38, 255), (92, 108, 52, 255), (128, 136, 70, 255)),
              ((70, 90, 42, 255), (104, 116, 58, 255), (146, 150, 84, 255))]
    for _ in range(18):                                         # dense blades in the lower block, some reaching up
        x0 = rng.uniform(1, 14)
        top = rng.randint(W + 1, W + 8) if rng.random() < 0.75 else rng.randint(W - 6, W)
        _blade(img, rng, x0, top, rng.uniform(-3, 3), rng.choice([0, 0, rng.uniform(-3, 3)]), greens[rng.randrange(2)])
    cream = [(244, 238, 222, 255), (232, 224, 200, 255), (250, 248, 238, 255), (218, 206, 178, 255)]
    n = 3 + variant % 3                                         # 3, 4, 5 plumes
    xs = sorted(rng.sample(range(2, 14), n))
    for i, x in enumerate(xs):
        top = 0 if i == n // 2 else rng.randint(1, 6)           # the tallest reaches the top of the upper block
        _plume(img, rng, x, top, rng.randint(9, 12), cream, droop=rng.uniform(-0.6, 0.6), fullness=2.6)
    return _split(img)


def susuki(variant):
    rng = random.Random(2000 + variant)
    img = Image.new('RGBA', (W, 2 * W), (0, 0, 0, 0))
    olive = [((86, 96, 44, 255), (118, 124, 60, 255), (156, 150, 82, 255)),
             ((96, 104, 48, 255), (132, 132, 66, 255), (170, 160, 90, 255))]
    for _ in range(14):
        x0 = rng.uniform(1, 14)
        top = rng.randint(W + 2, W + 9) if rng.random() < 0.8 else rng.randint(W - 3, W)
        _blade(img, rng, x0, top, rng.uniform(-3, 3), rng.choice([0, rng.uniform(-4, 4)]), olive[rng.randrange(2)])
    tan = [(214, 178, 108, 255), (196, 158, 92, 255), (230, 200, 136, 255), (180, 140, 80, 255)]
    n = 3 + variant % 2
    for i in range(n):
        x = rng.uniform(3, 12)
        top = W // 2 + rng.randint(0, 3)                        # about 1.5 blocks: plumes stay in the upper half's lower part
        _plume(img, rng, x, top, rng.randint(5, 7), tan, droop=rng.uniform(0.3, 1.0) * rng.choice([-1, 1]))
    return _split(img)


if __name__ == '__main__':
    import sys
    out = sys.argv[1] if len(sys.argv) > 1 else '.'
    sheet = Image.new('RGBA', (W * 6, W * 2), (120, 170, 220, 255))
    for i, f in enumerate((pampas, susuki)):
        for v in range(3):
            lo, up = f(v)
            sheet.alpha_composite(up, ((i * 3 + v) * W, 0)); sheet.alpha_composite(lo, ((i * 3 + v) * W, W))
    sheet.resize((W * 6 * 8, W * 2 * 8), Image.NEAREST).save(out + '/plants_sheet.png')
