#!/usr/bin/env python3
"""Read a pregenerated 1.21.1 world (Anvil region files) and sample terrain for the gallery.

Grid of samples every STEP blocks over a square: terrain height (ground under trees and water), water depth and the
surface biome. Used by tools/snap_plan.py to pick gallery viewpoints and by the height-shaded / biome maps.
No dependencies beyond numpy (own minimal NBT reader).
"""
import os, struct, zlib, math
import numpy as np

MIN_Y = -512


# ---------------------------------------------------------------- minimal NBT reader (only what chunks need)
def _nbt(buf, pos, tag):
    if tag == 1: return struct.unpack_from('>b', buf, pos)[0], pos + 1
    if tag == 2: return struct.unpack_from('>h', buf, pos)[0], pos + 2
    if tag == 3: return struct.unpack_from('>i', buf, pos)[0], pos + 4
    if tag == 4: return struct.unpack_from('>q', buf, pos)[0], pos + 8
    if tag == 5: return struct.unpack_from('>f', buf, pos)[0], pos + 4
    if tag == 6: return struct.unpack_from('>d', buf, pos)[0], pos + 8
    if tag == 7:
        n = struct.unpack_from('>i', buf, pos)[0]; pos += 4
        return buf[pos:pos + n], pos + n
    if tag == 8:
        n = struct.unpack_from('>H', buf, pos)[0]; pos += 2
        return buf[pos:pos + n].decode('utf-8', 'replace'), pos + n
    if tag == 9:
        t, n = struct.unpack_from('>bi', buf, pos); pos += 5
        out = []
        for _ in range(n):
            v, pos = _nbt(buf, pos, t); out.append(v)
        return out, pos
    if tag == 10:
        d = {}
        while True:
            t = buf[pos]; pos += 1
            if t == 0: return d, pos
            n = struct.unpack_from('>H', buf, pos)[0]; pos += 2
            name = buf[pos:pos + n].decode('utf-8', 'replace'); pos += n
            d[name], pos = _nbt(buf, pos, t)
    if tag == 11:
        n = struct.unpack_from('>i', buf, pos)[0]; pos += 4
        return np.frombuffer(buf, '>i4', n, pos), pos + 4 * n
    if tag == 12:
        n = struct.unpack_from('>i', buf, pos)[0]; pos += 4
        return np.frombuffer(buf, '>u8', n, pos), pos + 8 * n
    raise ValueError(f'bad tag {tag}')


def read_nbt(data):
    t = data[0]; n = struct.unpack_from('>H', data, 1)[0]
    v, _ = _nbt(data, 3 + n, t)
    return v


def unpack(longs, bits, count):
    """Values packed without spanning longs (1.16+ format)."""
    per = 64 // bits
    a = np.asarray(longs, dtype=np.uint64)
    idx = np.arange(count)
    w = a[idx // per]
    return ((w >> ((idx % per) * bits).astype(np.uint64)) & np.uint64((1 << bits) - 1)).astype(np.int64)


class Region:
    def __init__(self, path):
        self.f = open(path, 'rb') if os.path.exists(path) else None
        self.hdr = self.f.read(4096) if self.f else None

    def chunk(self, lx, lz):
        if not self.f: return None
        off = struct.unpack_from('>I', self.hdr, 4 * (lx + 32 * lz))[0]
        if off == 0: return None
        self.f.seek((off >> 8) * 4096)
        n, comp = struct.unpack('>IB', self.f.read(5))
        raw = self.f.read(n - 1)
        data = zlib.decompress(raw) if comp == 2 else raw
        return read_nbt(data)


class World:
    def __init__(self, world_dir):
        self.dir = os.path.join(world_dir, 'region')
        self.regions = {}

    def chunk(self, cx, cz):
        rk = (cx >> 5, cz >> 5)
        if rk not in self.regions:
            self.regions[rk] = Region(os.path.join(self.dir, f'r.{rk[0]}.{rk[1]}.mca'))
        try:
            return self.regions[rk].chunk(cx & 31, cz & 31)
        except Exception:
            return None


def chunk_columns(c):
    """-> (terrain[16,16], water_depth[16,16], biome_name_fn(x,z)) for a full chunk, or None."""
    if c is None or not str(c.get('Status', '')).endswith('full'): return None
    hm = c.get('Heightmaps', {})
    if 'OCEAN_FLOOR' not in hm or 'MOTION_BLOCKING_NO_LEAVES' not in hm: return None
    bits = max(1, math.ceil(math.log2(1536 + 1)))
    of = unpack(hm['OCEAN_FLOOR'], bits, 256).reshape(16, 16) + MIN_Y          # [z][x], first free y above solid/leaves
    mb = unpack(hm['MOTION_BLOCKING_NO_LEAVES'], bits, 256).reshape(16, 16) + MIN_Y  # first free y above solid/fluid, leaves ignored
    terrain = np.where(mb > of, of, mb) - 1     # top ground block (under water: the bed; under trees: the ground)
    depth = np.maximum(0, mb - of)
    secs = {s['Y']: s for s in c.get('sections', []) if 'biomes' in s}

    def biome(x, z, y):
        s = secs.get(y >> 4)
        if s is None: return '?'
        pal = s['biomes']['palette']
        if len(pal) == 1 or 'data' not in s['biomes']: return pal[0]
        b = max(1, math.ceil(math.log2(len(pal))))
        i = ((y & 15) >> 2) * 16 + ((z & 15) >> 2) * 4 + ((x & 15) >> 2)
        return pal[int(unpack(s['biomes']['data'], b, 64)[i])]
    return terrain, depth, biome, mb


def chunk_blocks(world, cx, cz):
    """Decoded block states of a chunk: {section_y: (names, ids[16 y][16 z][16 x])}, cached on the World."""
    cache = world.__dict__.setdefault('_blocks', {})
    key = (cx, cz)
    if key in cache: return cache[key]
    if len(cache) > 512: cache.clear()
    c = world.chunk(cx, cz); out = {}
    for sec in (c or {}).get('sections', []):
        bs = sec.get('block_states')
        if not bs: continue
        names = [p['Name'].replace('minecraft:', '') for p in bs['palette']]
        if len(names) == 1 or 'data' not in bs:
            ids = np.zeros((16, 16, 16), np.int64)
        else:
            ids = unpack(bs['data'], max(4, math.ceil(math.log2(len(names)))), 4096).reshape(16, 16, 16)
        out[sec['Y']] = (names, ids)
    cache[key] = out
    return out


def column_blocks(world, x, z, y0=None, y1=None):
    """Block names of one column, bottom to top, as [(y_from, y_to, name)] (world: a World); runs merged."""
    secs = chunk_blocks(world, x >> 4, z >> 4)
    out = []
    for sy in sorted(secs):
        names, ids = secs[sy]
        col = ids[:, z & 15, x & 15]
        for yy in range(16):
            y = sy * 16 + yy
            if (y0 is not None and y < y0) or (y1 is not None and y > y1): continue
            n = names[col[yy]]
            if out and out[-1][2] == n: out[-1][1] = y
            else: out.append([y, y, n])
    return [(a, b, n) for a, b, n in out]

def sample(world_dir, x0, z0, x1, z1, step=4):
    """Samples over [x0,x1) x [z0,z1). Returns dict of numpy arrays (rows = z) and the biome name list."""
    w = World(world_dir)
    nx, nz = (x1 - x0) // step, (z1 - z0) // step
    H = np.full((nz, nx), np.nan); D = np.zeros((nz, nx)); B = np.full((nz, nx), -1, np.int32)
    names = {}
    cache = {}
    for iz in range(nz):
        z = z0 + iz * step
        for ix in range(nx):
            x = x0 + ix * step
            ck = (x >> 4, z >> 4)
            if ck not in cache:
                cache[ck] = chunk_columns(w.chunk(*ck))
            cc = cache[ck]
            if cc is None: continue
            t, d, bf, mb = cc
            lx, lz = x & 15, z & 15
            H[iz, ix] = t[lz, lx]; D[iz, ix] = d[lz, lx]
            nm = bf(x, z, int(mb[lz, lx]) - 1)
            B[iz, ix] = names.setdefault(nm, len(names))
    inv = [None] * len(names)
    for k, v in names.items(): inv[v] = k
    return {'x0': x0, 'z0': z0, 'step': step, 'h': H, 'depth': D, 'biome': B, 'names': inv}
