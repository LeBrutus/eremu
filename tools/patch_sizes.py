"""Biome patch sizes from a self-test biome map: for each biome, the area-weighted mean equivalent diameter of its
connected patches (spec acceptance: main biomes 2,000-5,000 blocks across).
usage: python3 tools/patch_sizes.py <noise_N_biome.png> <legend.txt>"""
import re, sys, math, collections
from PIL import Image

img, legend = sys.argv[1], sys.argv[2]
lines = open(legend).read().splitlines()
step = int(re.search(r'step (\d+)', lines[0]).group(1))
names = {}
for l in lines[1:]:
    m = re.match(r'#([0-9A-Fa-f]{6})\s+([\d.]+)%\s+(\S+)', l)
    if m: names[tuple(int(m.group(1)[i:i + 2], 16) for i in (0, 2, 4))] = m.group(3)
im = Image.open(img).convert('RGB'); W, H = im.size; px = im.load()
seen = [[False] * W for _ in range(H)]
patches = collections.defaultdict(list)
for y in range(H):
    for x in range(W):
        if seen[y][x]: continue
        c = px[x, y]; seen[y][x] = True; stack = [(x, y)]; n = 0; edge = False
        while stack:
            a, b = stack.pop(); n += 1
            if a in (0, W - 1) or b in (0, H - 1): edge = True
            for da, db in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                u, v = a + da, b + db
                if 0 <= u < W and 0 <= v < H and not seen[v][u] and px[u, v] == c:
                    seen[v][u] = True; stack.append((u, v))
        patches[names.get(c, '#%02X%02X%02X' % c)].append((n, edge))
print('%-42s %8s %8s %s' % ('biome', 'diam', 'largest', 'patches'))
rows = []
for name, ps in patches.items():
    if name.startswith('#'): continue  # not in the legend (river and lake overlay colours)
    tot = sum(n for n, _ in ps)
    d = sum(n * 2 * math.sqrt(n / math.pi) for n, _ in ps) / tot * step
    big = max(n for n, _ in ps); rows.append((d, name, 2 * math.sqrt(big / math.pi) * step, len(ps)))
for d, name, big, k in sorted(rows, reverse=True):
    print('%-42s %8.0f %8.0f %d' % (name, d, big, k))
ds = sorted(d for d, *_ in rows)
print('median area-weighted diameter: %.0f blocks' % ds[len(ds) // 2])
