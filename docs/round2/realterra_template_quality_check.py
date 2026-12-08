"""RealTerra template quality check.
Usage: python realterra_template_quality_check.py <extracted_zip_root>
Reads every .nbt under data/realterra/structure and prints PASS/FAIL per folder
against the measurable targets from the template spec feedback."""
import gzip, struct, os, sys, json, itertools, collections

def _rd(b, i, t):
    if t == 1: return struct.unpack('>b', b[i:i+1])[0], i+1
    if t == 2: return struct.unpack('>h', b[i:i+2])[0], i+2
    if t == 3: return struct.unpack('>i', b[i:i+4])[0], i+4
    if t == 4: return struct.unpack('>q', b[i:i+8])[0], i+8
    if t == 5: return struct.unpack('>f', b[i:i+4])[0], i+4
    if t == 6: return struct.unpack('>d', b[i:i+8])[0], i+8
    if t == 7:
        n, i = _rd(b, i, 3); return b[i:i+n], i+n
    if t == 8:
        n = struct.unpack('>H', b[i:i+2])[0]; i += 2; return b[i:i+n].decode('utf8'), i+n
    if t == 9:
        et = b[i]; i += 1; n, i = _rd(b, i, 3); out = []
        for _ in range(n):
            v, i = _rd(b, i, et); out.append(v)
        return out, i
    if t == 10:
        d = {}
        while True:
            tt = b[i]; i += 1
            if tt == 0: return d, i
            k, i = _rd(b, i, 8); v, i = _rd(b, i, tt); d[k] = v
    if t == 11:
        n, i = _rd(b, i, 3); return list(struct.unpack('>%di' % n, b[i:i+4*n])), i+4*n
    if t == 12:
        n, i = _rd(b, i, 3); return list(struct.unpack('>%dq' % n, b[i:i+8*n])), i+8*n
    raise ValueError(t)

def load(p):
    b = gzip.open(p).read(); i = 1; _, i = _rd(b, i, 8); d, _ = _rd(b, i, 10); return d

# Targets: (metric, min, max). Metrics are averages per folder unless noted.
TREE_TARGETS = {
    'broadleaf': {'crown%': (55, 75)},
    'spruce':    {'bare%': (25, 35)},
    'coast_redwood': {'base/mid': (1.5, 2.5)},
}
ACCENT_SPECIES = {'japanese_cedar', 'birch', 'broadleaf', 'japanese_maple', 'southern_beech', 'fan_palm',
                  'coast_redwood', 'baobab', 'eucalyptus_white', 'tropical_jungle', 'pinyon', 'frankincense'}
ACCENT_RANGE = (15, 25)  # only for species that have an accent leaf in realterra_tree_species.json
ROCK_HW = {'boulder_small': (0.6, 1.0), 'boulder_medium': (0.6, 0.9), 'boulder_large': (0.6, 0.9), 'erratic': (0.5, 0.9)}
MAX_SIM = 0.60

root = sys.argv[1]
sdir = os.path.join(root, 'data/realterra/structure')
man = {t['path']: t for t in json.load(open(os.path.join(root, 'manifest.json')))['templates']}
folders = collections.defaultdict(list)
for dp, _, fs in os.walk(sdir):
    for f in fs:
        if f.endswith('.nbt'): folders[os.path.relpath(dp, sdir)].append(os.path.join(dp, f))

fails = 0
for fo, fl in sorted(folders.items()):
    sets = []; m = collections.defaultdict(list)
    for p in sorted(fl):
        rel = os.path.relpath(p, sdir)[:-4]; go = man[rel].get('ground_offset', 0)
        d = load(p); names = [e['Name'] for e in d['palette']]
        grid = {tuple(b['pos']): names[b['state']] for b in d['blocks']}
        sets.append((os.path.basename(p), set(grid)))
        if fo.startswith('rocks'):
            above = [k for k in grid if k[1] >= go]
            h = max(k[1] for k in above) - go + 1
            w = max(max(k[0] for k in above) - min(k[0] for k in above), max(k[2] for k in above) - min(k[2] for k in above)) + 1
            m['h/w'].append(h / w)
            tops = {}
            for (x, y, z), n in grid.items():
                if (x, z) not in tops or y > tops[(x, z)][0]: tops[(x, z)] = (y, n)
            m['moss_top%'].append(100 * sum(v[1] == 'minecraft:green_wool' for v in tops.values()) / len(tops))
        if fo.startswith('trees'):
            leaves = [k for k, n in grid.items() if 'leaves' in n]
            wood = [k for k, n in grid.items() if n.endswith('_wood')]
            top = max(k[1] for k in grid); cb = min(k[1] for k in leaves); ht = top - go + 1
            lt = collections.Counter(grid[k] for k in leaves)
            m['crown%'].append(100 * (top - cb + 1) / ht)
            m['bare%'].append(100 * (cb - go) / ht)
            m['accent%'].append(100 * (1 - max(lt.values()) / len(leaves)))
            m['slabs'].append(sum('slab' in n for n in grid.values()))
            lw = lambda y: sum(1 for k in wood if k[1] == y)
            m['base/mid'].append(lw(go) / max(1, lw(go + ht // 3)))
    sim = max([len(a & b) / len(a | b) for (_, a), (_, b) in itertools.combinations(sets, 2)] or [0])
    problems = []
    if sim > MAX_SIM: problems.append(f'similarity {sim:.2f} > {MAX_SIM}')
    avg = {k: sum(v) / len(v) for k, v in m.items()}
    if fo.startswith('rocks'):
        t = fo.split('/')[1]
        if t in ROCK_HW:
            lo, hi = ROCK_HW[t]
            if not lo <= avg['h/w'] <= hi: problems.append(f"h/w {avg['h/w']:.2f} not in {lo}-{hi}")
        if avg['moss_top%'] < 5: problems.append(f"moss top {avg['moss_top%']:.0f}% < 5%")
    if fo.startswith('trees'):
        sp = fo.split('/')[1]
        for k, (lo, hi) in TREE_TARGETS.get(sp, {}).items():
            if not (lo <= avg[k] <= hi): problems.append(f'{k} {avg[k]:.1f} not in {lo}-{hi}')
        if sp in ACCENT_SPECIES and sp != 'frankincense':
            lo, hi = ACCENT_RANGE
            if not lo <= avg['accent%'] <= hi: problems.append(f"accent {avg['accent%']:.0f}% not in {lo}-{hi}")
        if fo.split('/')[-1] in ('medium', 'big', 'landmark') and min(m['slabs']) < 1:
            problems.append('some medium/big trees use no bark slabs')
    status = 'PASS' if not problems else 'FAIL'
    fails += bool(problems)
    print(f'{status} {fo:45s} ' + ('; '.join(problems)))
print(f'\n{fails} folder(s) failing')
