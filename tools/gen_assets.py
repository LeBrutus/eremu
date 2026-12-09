#!/usr/bin/env python3
"""Generates blockstates, models, textures, loot tables, tags, lang and realterra_blocks.json from tools/blocks.py."""
import io, json, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import vanilla, blocks
from PIL import Image

R = os.path.join(vanilla.ROOT, 'src/main/resources')
A = os.path.join(R, 'assets/realterra')
D = os.path.join(R, 'data')
n_written = 0


def write(path, obj):
    global n_written
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')
    n_written += 1


def title(s):
    return ' '.join(w.capitalize() for w in s.split('_'))


def vanilla_textures(base):
    """(top, side, bottom) texture ids of a vanilla or realterra full block."""
    ns, name = base.split(':')
    if ns == 'realterra':
        t = 'realterra:block/' + (name[:-5] + '_log' if name.endswith('_wood') else name)
        return t, t, t
    bs = vanilla.data_asset('blockstates/%s.json' % name)
    v = list(bs['variants'].values())[0]
    v = v[0] if isinstance(v, list) else v
    model = json.loads(vanilla.asset_bytes('models/%s.json' % v['model'].split(':')[1]))
    t = {k: (x if ':' in x else 'minecraft:' + x) for k, x in model['textures'].items()}
    if 'all' in t: return t['all'], t['all'], t['all']
    if 'end' in t: return t['end'], t['side'], t['end']
    return t['top'], t['side'], t['bottom']


def base_model(base):
    ns, name = base.split(':')
    if ns == 'realterra': return 'realterra:block/' + name
    bs = vanilla.data_asset('blockstates/%s.json' % name)
    v = list(bs['variants'].values())[0]
    v = v[0] if isinstance(v, list) else v
    return v['model'] if ':' in v['model'] else 'minecraft:' + v['model']


def grass_slab_model(top_half, snowy):
    y0, y1 = (8, 16) if top_half else (0, 8)
    side = 'minecraft:block/grass_block_snow' if snowy else 'minecraft:block/grass_block_side'
    faces = {'down': {'uv': [0, 0, 16, 16], 'texture': '#bottom', **({} if top_half else {'cullface': 'down'})},
             'up': {'uv': [0, 0, 16, 16], 'texture': '#top', **({} if snowy else {'tintindex': 0}), **({'cullface': 'up'} if top_half else {})}}
    for d in ('north', 'south', 'east', 'west'):
        faces[d] = {'uv': [0, 0, 16, 8], 'texture': '#side', 'cullface': d}
    elements = [{'from': [0, y0, 0], 'to': [16, y1, 16], 'faces': faces}]
    if not snowy:
        elements.append({'from': [0, y0, 0], 'to': [16, y1, 16], 'faces': {
            d: {'uv': [0, 0, 16, 8], 'texture': '#overlay', 'tintindex': 0, 'cullface': d} for d in ('north', 'south', 'east', 'west')}})
    return {'parent': 'minecraft:block/block', 'textures': {
        'particle': 'minecraft:block/dirt', 'bottom': 'minecraft:block/dirt',
        'top': 'minecraft:block/snow' if snowy else 'minecraft:block/grass_block_top', 'side': side,
        'overlay': 'minecraft:block/grass_block_side_overlay'}, 'elements': elements}


def slab_assets(sid, base, behaviour):
    top, side, bottom = vanilla_textures(base)
    mdir = os.path.join(A, 'models/block')
    if behaviour == 'grass':
        for snowy in (False, True):
            sfx = '_snowy' if snowy else ''
            write(os.path.join(mdir, sid + sfx + '.json'), grass_slab_model(False, snowy))
            write(os.path.join(mdir, sid + '_top' + sfx + '.json'), grass_slab_model(True, snowy))
        variants = {}
        for snowy in ('false', 'true'):
            sfx = '_snowy' if snowy == 'true' else ''
            variants['snowy=%s,type=bottom' % snowy] = {'model': 'realterra:block/%s%s' % (sid, sfx)}
            variants['snowy=%s,type=top' % snowy] = {'model': 'realterra:block/%s_top%s' % (sid, sfx)}
            variants['snowy=%s,type=double' % snowy] = {'model': 'minecraft:block/grass_block' + ('_snow' if sfx else '')}
        write(os.path.join(A, 'blockstates', sid + '.json'), {'variants': variants})
    else:
        tex = {'bottom': bottom, 'top': top, 'side': side}
        write(os.path.join(mdir, sid + '.json'), {'parent': 'minecraft:block/slab', 'textures': tex})
        write(os.path.join(mdir, sid + '_top.json'), {'parent': 'minecraft:block/slab_top', 'textures': tex})
        write(os.path.join(A, 'blockstates', sid + '.json'), {'variants': {
            'type=bottom': {'model': 'realterra:block/' + sid}, 'type=top': {'model': 'realterra:block/%s_top' % sid},
            'type=double': {'model': base_model(base)}}})
    write(os.path.join(A, 'models/item', sid + '.json'), {'parent': 'realterra:block/' + sid})


SILK = {'condition': 'minecraft:match_tool', 'predicate': {'predicates': {'minecraft:enchantments': [
    {'enchantments': 'minecraft:silk_touch', 'levels': {'min': 1}}]}}}


def slab_entry(item, sid):
    return {'type': 'minecraft:item', 'name': item, 'functions': [
        {'function': 'minecraft:set_count', 'add': False, 'count': 2, 'conditions': [
            {'condition': 'minecraft:block_state_property', 'block': 'realterra:' + sid, 'properties': {'type': 'double'}}]},
        {'function': 'minecraft:explosion_decay'}]}


def slab_loot(sid, behaviour):
    me = 'realterra:' + sid
    if behaviour == 'grass':
        entry = {'type': 'minecraft:alternatives', 'children': [dict(slab_entry(me, sid), conditions=[SILK]), slab_entry('realterra:dirt_slab', sid)]}
    elif behaviour == 'silk_only':
        entry = dict(slab_entry(me, sid), conditions=[SILK])
    else:
        entry = slab_entry(me, sid)
    write(os.path.join(D, 'realterra/loot_table/blocks', sid + '.json'), {
        'type': 'minecraft:block', 'random_sequence': 'realterra:blocks/' + sid,
        'pools': [{'rolls': 1, 'bonus_rolls': 0, 'entries': [entry]}]})


def recolour(src_png, lo, hi):
    im = Image.open(io.BytesIO(vanilla.asset_bytes('textures/block/' + src_png))).convert('RGBA')
    px = im.load()
    lums = [0.299 * px[x, y][0] + 0.587 * px[x, y][1] + 0.114 * px[x, y][2] for x in range(im.width) for y in range(im.height)]
    l0, l1 = min(lums), max(lums)
    for x in range(im.width):
        for y in range(im.height):
            r, g, b, a = px[x, y]
            t = ((0.299 * r + 0.587 * g + 0.114 * b) - l0) / max(1, l1 - l0)
            px[x, y] = tuple(round(lo[i] + (hi[i] - lo[i]) * t) for i in range(3)) + (a,)
    return im


def sand_assets(sid, lo, hi):
    tdir = os.path.join(A, 'textures/block')
    os.makedirs(tdir, exist_ok=True)
    recolour('sand.png', lo, hi).save(os.path.join(tdir, sid + '.png'))
    write(os.path.join(A, 'models/block', sid + '.json'), {'parent': 'minecraft:block/cube_all', 'textures': {'all': 'realterra:block/' + sid}})
    write(os.path.join(A, 'blockstates', sid + '.json'), {'variants': {'': [{'model': 'realterra:block/' + sid, 'y': r} for r in (0, 90, 180, 270)]}})
    write(os.path.join(A, 'models/item', sid + '.json'), {'parent': 'realterra:block/' + sid})
    write(os.path.join(D, 'realterra/loot_table/blocks', sid + '.json'), {
        'type': 'minecraft:block', 'random_sequence': 'realterra:blocks/' + sid, 'pools': [{'rolls': 1, 'bonus_rolls': 0,
        'entries': [{'type': 'minecraft:item', 'name': 'realterra:' + sid}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})


def snow_slab_assets():
    sid = 'snow_slab'
    write(os.path.join(A, 'models/block', sid + '.json'), {'parent': 'minecraft:block/slab', 'textures': {
        'bottom': 'minecraft:block/snow', 'top': 'minecraft:block/snow', 'side': 'minecraft:block/snow'}})
    write(os.path.join(A, 'blockstates', sid + '.json'), {'multipart': [{'apply': {'model': 'realterra:block/' + sid}}]})
    write(os.path.join(A, 'models/item', sid + '.json'), {'parent': 'realterra:block/' + sid})
    # breaking it gives back the slab underneath (the snow itself drops snowballs only with a shovel, like snow layers)
    entries = [{'type': 'minecraft:item', 'name': b, 'conditions': [
        {'condition': 'minecraft:block_state_property', 'block': 'realterra:' + sid, 'properties': {'base': str(i)}}]}
        for i, b in enumerate(blocks.SNOW_SLAB_BASES)]
    write(os.path.join(D, 'realterra/loot_table/blocks', sid + '.json'), {
        'type': 'minecraft:block', 'random_sequence': 'realterra:blocks/' + sid, 'pools': [
            {'rolls': 1, 'bonus_rolls': 0, 'entries': [{'type': 'minecraft:alternatives', 'children': entries}],
             'conditions': [{'condition': 'minecraft:survives_explosion'}]},
            {'rolls': 1, 'bonus_rolls': 0, 'entries': [{'type': 'minecraft:item', 'name': 'minecraft:snowball', 'functions': [
                {'function': 'minecraft:set_count', 'count': 2, 'add': False}]}],
             'conditions': [{'condition': 'minecraft:match_tool', 'predicate': {'items': '#minecraft:shovels'}}]}]})


def tex_dir():
    d = os.path.join(A, 'textures/block')
    os.makedirs(d, exist_ok=True)
    return d


def hue_to_red(src_png):
    """Flower art: purple/pink petals become spider-lily red, the green stem stays."""
    import colorsys
    im = Image.open(io.BytesIO(vanilla.asset_bytes('textures/block/' + src_png))).convert('RGBA')
    px = im.load()
    for x in range(im.width):
        for y in range(im.height):
            r, g, b, a = px[x, y]
            if a == 0: continue
            h, l, sat = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
            if 0.6 < h < 0.98 and sat > 0.15:
                nr, ng, nb = colorsys.hls_to_rgb(0.995, min(0.62, l * 1.05), min(1.0, sat * 1.3 + 0.2))
                px[x, y] = (round(nr * 255), round(ng * 255), round(nb * 255), a)
    return im


def block_model(name, parent, textures):
    write(os.path.join(A, 'models/block', name + '.json'), {'parent': parent, 'textures': textures})


def simple_loot(bid, item=None, shears=False):
    item = item or 'realterra:' + bid
    entry = {'type': 'minecraft:item', 'name': item}
    pool = {'rolls': 1, 'bonus_rolls': 0, 'entries': [entry]}
    if shears:
        pool['conditions'] = [{'condition': 'minecraft:any_of', 'terms': [
            {'condition': 'minecraft:match_tool', 'predicate': {'items': 'minecraft:shears'}}, SILK]}]
    else:
        pool['conditions'] = [{'condition': 'minecraft:survives_explosion'}]
    write(os.path.join(D, 'realterra/loot_table/blocks', bid + '.json'), {
        'type': 'minecraft:block', 'random_sequence': 'realterra:blocks/' + bid, 'pools': [pool]})


def wood_assets(w, src, lohi, planks, ringed, lang):
    side = recolour(src + '.png', *lohi)
    if ringed:   # palm: dark horizontal rings every 4 pixels
        px = side.load()
        for x in range(side.width):
            for y in range(0, side.height, 4):
                r, g, b, a = px[x, y]
                px[x, y] = (r * 3 // 5, g * 3 // 5, b * 3 // 5, a)
    side.save(os.path.join(tex_dir(), w + '_log.png'))
    recolour(src + '_top.png', *lohi).save(os.path.join(tex_dir(), w + '_log_top.png'))
    log, wood = w + '_log', w + '_wood'
    block_model(log, 'minecraft:block/cube_column', {'end': 'realterra:block/%s_top' % log, 'side': 'realterra:block/' + log})
    block_model(log + '_horizontal', 'minecraft:block/cube_column_horizontal', {'end': 'realterra:block/%s_top' % log, 'side': 'realterra:block/' + log})
    block_model(wood, 'minecraft:block/cube_column', {'end': 'realterra:block/' + log, 'side': 'realterra:block/' + log})
    for b, h in ((log, log + '_horizontal'), (wood, wood)):
        write(os.path.join(A, 'blockstates', b + '.json'), {'variants': {
            'axis=y': {'model': 'realterra:block/' + b},
            'axis=z': {'model': 'realterra:block/' + h, 'x': 90},
            'axis=x': {'model': 'realterra:block/' + h, 'x': 90, 'y': 90}}})
        write(os.path.join(A, 'models/item', b + '.json'), {'parent': 'realterra:block/' + b})
        simple_loot(b)
        lang['block.realterra.' + b] = title(b).replace('Dragons Blood', "Dragon's Blood")
        # logs and wood craft into vanilla planks of the nearest colour
        write(os.path.join(D, 'realterra/recipe', b + '_to_planks.json'), {
            'type': 'minecraft:crafting_shapeless', 'category': 'building', 'group': 'planks',
            'ingredients': [{'item': 'realterra:' + b}], 'result': {'id': 'minecraft:' + planks, 'count': 4}})


def leaves_assets(lid, src, lohi, lang):
    recolour(src + '.png', *lohi).save(os.path.join(tex_dir(), lid + '.png'))
    block_model(lid, 'minecraft:block/leaves', {'all': 'realterra:block/' + lid})
    write(os.path.join(A, 'blockstates', lid + '.json'), {'variants': {'': {'model': 'realterra:block/' + lid}}})
    write(os.path.join(A, 'models/item', lid + '.json'), {'parent': 'realterra:block/' + lid})
    simple_loot(lid, shears=True)
    lang['block.realterra.' + lid] = title(lid).replace('Dragons Blood', "Dragon's Blood")


def petal_particles():
    """White blossom petals: the cherry petal particle sprites, recoloured white."""
    d = os.path.join(A, 'textures/particle')
    os.makedirs(d, exist_ok=True)
    names = []
    for i in range(12):
        im = Image.open(io.BytesIO(vanilla.asset_bytes('textures/particle/cherry_%d.png' % i))).convert('RGBA')
        px = im.load()
        for x in range(im.width):
            for y in range(im.height):
                r, g, b, a = px[x, y]
                l = (0.299 * r + 0.587 * g + 0.114 * b) / 255
                v = round(215 + 40 * l)
                px[x, y] = (v, v, max(0, v - 6), a)
        im.save(os.path.join(d, 'white_blossom_%d.png' % i))
        names.append('realterra:white_blossom_%d' % i)
    write(os.path.join(A, 'particles/white_blossom_petals.json'), {'textures': names})


def plant_assets(pid, kind, texs, lang):
    t = tex_dir()
    lang['block.realterra.' + pid] = title(pid)
    if kind == 'tall' and 'drawn' in texs:
        import draw_plants
        draw = getattr(draw_plants, texs['drawn'])
        models = {'bottom': [], 'top': []}
        for v in range(3):
            lower, upper = draw(v)
            for half, im in (('bottom', lower), ('top', upper)):
                name = '%s_%s_%d' % (pid, half, v)
                im.save(os.path.join(t, name + '.png'))
                block_model(name, 'minecraft:block/cross', {'cross': 'realterra:block/' + name})
                models[half].append({'model': 'realterra:block/' + name})
        write(os.path.join(A, 'blockstates', pid + '.json'), {'variants': {'half=lower': models['bottom'], 'half=upper': models['top']}})
        write(os.path.join(A, 'models/item', pid + '.json'), {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'realterra:block/%s_top_0' % pid}})
        simple_loot(pid, shears=True)
    elif kind == 'tall':
        for half in ('bottom', 'top'):
            src, lohi = texs[half]
            recolour(src + '.png', *lohi).save(os.path.join(t, '%s_%s.png' % (pid, half)))
            block_model('%s_%s' % (pid, half), 'minecraft:block/cross', {'cross': 'realterra:block/%s_%s' % (pid, half)})
        write(os.path.join(A, 'blockstates', pid + '.json'), {'variants': {
            'half=lower': {'model': 'realterra:block/%s_bottom' % pid}, 'half=upper': {'model': 'realterra:block/%s_top' % pid}}})
        write(os.path.join(A, 'models/item', pid + '.json'), {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'realterra:block/%s_top' % pid}})
        simple_loot(pid, shears=True)
    elif kind in ('flower', 'shrub'):
        key = 'flower' if kind == 'flower' else 'cross'
        src, how = texs[key]
        (hue_to_red(src + '.png') if how == 'red' else recolour(src + '.png', *how)).save(os.path.join(t, pid + '.png'))
        block_model(pid, 'minecraft:block/cross', {'cross': 'realterra:block/' + pid})
        write(os.path.join(A, 'blockstates', pid + '.json'), {'variants': {'': {'model': 'realterra:block/' + pid}}})
        write(os.path.join(A, 'models/item', pid + '.json'), {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'realterra:block/' + pid}})
        simple_loot(pid, shears=(kind == 'shrub'))
    elif kind == 'rice':
        stages = [(1, ((60, 120, 40), (130, 200, 80))), (3, ((60, 124, 36), (140, 206, 84))),
                  (5, ((96, 128, 36), (184, 206, 92))), (7, ((150, 128, 36), (232, 206, 98)))]
        variants = {}
        for age, (stage, lohi) in enumerate(stages):
            recolour('wheat_stage%d.png' % stage, *lohi).save(os.path.join(t, '%s_stage%d.png' % (pid, age)))
            recolour('wheat_stage1.png', (44, 100, 34), (110, 176, 70)).save(os.path.join(t, '%s_lower.png' % pid))
            block_model('%s_stage%d' % (pid, age), 'minecraft:block/crop', {'crop': 'realterra:block/%s_stage%d' % (pid, age)})
            for wl in ('false', 'true'):
                variants['age=%d,half=upper,waterlogged=%s' % (age, wl)] = {'model': 'realterra:block/%s_stage%d' % (pid, age)}
                variants['age=%d,half=lower,waterlogged=%s' % (age, wl)] = {'model': 'realterra:block/%s_lower' % pid}
        block_model(pid + '_lower', 'minecraft:block/crop', {'crop': 'realterra:block/%s_lower' % pid})
        write(os.path.join(A, 'blockstates', pid + '.json'), {'variants': variants})
        write(os.path.join(A, 'models/item', pid + '.json'), {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'realterra:block/%s_stage3' % pid}})
        simple_loot(pid)


def fallen_leaves_assets(fid, src, lohi, lang):
    recolour(src + '.png', *lohi).save(os.path.join(tex_dir(), fid + '.png'))
    block_model(fid, 'minecraft:block/carpet', {'wool': 'realterra:block/' + fid})
    write(os.path.join(A, 'blockstates', fid + '.json'), {'variants': {'': [{'model': 'realterra:block/' + fid, 'y': r} for r in (0, 90, 180, 270)]}})
    write(os.path.join(A, 'models/item', fid + '.json'), {'parent': 'realterra:block/' + fid})
    simple_loot(fid)
    lang['block.realterra.' + fid] = title(fid)


def ocean_assets(oid, kind, src, lohi, lang):
    t = tex_dir()
    lang['block.realterra.' + oid] = title(oid)
    me = 'realterra:block/' + oid
    item_flat = lambda tex: write(os.path.join(A, 'models/item', oid + '.json'), {'parent': 'minecraft:item/generated', 'textures': {'layer0': tex}})
    if kind == 'kelp':
        for name, vsrc in ((oid, 'kelp'), (oid + '_plant', 'kelp_plant')):
            recolour(vsrc + '.png', *lohi).save(os.path.join(t, name + '.png'))
            meta = 'textures/block/%s.png.mcmeta' % vsrc
            try:
                open(os.path.join(t, name + '.png.mcmeta'), 'wb').write(vanilla.asset_bytes(meta))
            except KeyError:
                pass
            block_model(name, 'minecraft:block/cross', {'cross': 'realterra:block/' + name})
            write(os.path.join(A, 'blockstates', name + '.json'), {'variants': {'': {'model': 'realterra:block/' + name}}})
            simple_loot(name, item='realterra:' + oid)
        item_flat(me)
        lang['block.realterra.%s_plant' % oid] = title(oid + '_plant')
        return
    recolour(src + '.png', *lohi).save(os.path.join(t, oid + '.png'))
    if kind in ('coral_block', 'rock'):
        block_model(oid, 'minecraft:block/cube_all', {'all': me})
        write(os.path.join(A, 'models/item', oid + '.json'), {'parent': me})
        simple_loot(oid)
    elif kind == 'coral_fan':
        block_model(oid, 'minecraft:block/coral_fan', {'fan': me})
        item_flat(me)
        simple_loot(oid, shears=True)
    elif kind == 'tube':
        block_model(oid, 'minecraft:block/cross', {'cross': me})
        item_flat(me)
        simple_loot(oid, shears=True)
    elif kind == 'mat':
        block_model(oid, 'minecraft:block/lily_pad', {'texture': me, 'particle': me})
        write(os.path.join(A, 'blockstates', oid + '.json'), {'variants': {'': [{'model': me, 'y': r} for r in (0, 90, 180, 270)]}})
        item_flat(me)
        simple_loot(oid)
        return
        item_flat(me)
        simple_loot(oid)
    write(os.path.join(A, 'blockstates', oid + '.json'), {'variants': {'': {'model': me}}})


def tag(path, values):
    write(os.path.join(D, path + '.json'), {'replace': False, 'values': sorted(set(values))})


def main():
    lang = {'itemGroup.realterra': 'RealTerra'}
    mine = {'pickaxe': [], 'shovel': [], 'axe': [], 'hoe': []}
    for sid, dust, (lo, hi) in blocks.SANDS:
        sand_assets(sid, lo, hi)
        lang['block.realterra.' + sid] = title(sid)
        mine['shovel'].append('realterra:' + sid)
    for sid, base, beh in blocks.SLABS:
        slab_assets(sid, base, beh)
        slab_loot(sid, beh)
        lang['block.realterra.' + sid] = title(sid)
        mine[blocks.tool_for(base)].append('realterra:' + sid)
    for w, src, lohi, planks, ringed in blocks.NEW_WOODS:
        wood_assets(w, src, lohi, planks, ringed, lang)
    for lid, src, lohi, _ in blocks.LEAVES:
        leaves_assets(lid, src, lohi, lang)
    petal_particles()
    for pid, kind, texs in blocks.PLANTS:
        plant_assets(pid, kind, texs, lang)
    for fid, src, lohi in blocks.FALLEN_LEAVES:
        fallen_leaves_assets(fid, src, lohi, lang)
    for oid, kind, src, lohi, _ in blocks.OCEAN:
        ocean_assets(oid, kind, src, lohi, lang)
        if kind in ('coral_block', 'rock'):
            mine['pickaxe'].append('realterra:' + oid)
    logs = ['realterra:%s_%s' % (w[0], k) for w in blocks.NEW_WOODS for k in ('log', 'wood')]
    leaves = ['realterra:' + l[0] for l in blocks.LEAVES]
    tag('minecraft/tags/block/logs', logs); tag('minecraft/tags/item/logs', logs)
    tag('minecraft/tags/block/logs_that_burn', logs); tag('minecraft/tags/item/logs_that_burn', logs)
    tag('minecraft/tags/block/overworld_natural_logs', ['realterra:%s_log' % w[0] for w in blocks.NEW_WOODS])
    tag('minecraft/tags/block/leaves', leaves); tag('minecraft/tags/item/leaves', leaves)
    mine['axe'] += logs
    mine['hoe'] += leaves
    plants = [p for p in blocks.PLANTS]
    tag('minecraft/tags/block/flowers', ['realterra:red_spider_lily'])
    tag('minecraft/tags/block/small_flowers', ['realterra:red_spider_lily'])
    tag('minecraft/tags/item/small_flowers', ['realterra:red_spider_lily'])
    tag('minecraft/tags/block/replaceable_by_trees', ['realterra:' + p[0] for p in plants if p[1] in ('tall', 'shrub', 'flower')]
        + ['realterra:' + f[0] for f in blocks.FALLEN_LEAVES])
    tag('minecraft/tags/block/replaceable', ['realterra:' + p[0] for p in plants if p[1] in ('tall', 'shrub')]
        + ['realterra:' + f[0] for f in blocks.FALLEN_LEAVES])
    tag('minecraft/tags/block/sword_efficient', ['realterra:' + p[0] for p in plants] + leaves)
    snow_slab_assets()
    lang['block.realterra.snow_slab'] = 'Snow Slab'
    mine['shovel'].append('realterra:snow_slab')
    for tool, ids in mine.items():
        tag('minecraft/tags/block/mineable/' + tool, ids)
    slabs = ['realterra:' + s for s, _, _ in blocks.SLABS]
    tag('minecraft/tags/block/slabs', slabs)
    tag('minecraft/tags/item/slabs', slabs)
    sands = ['realterra:' + s[0] for s in blocks.SANDS]
    for t in ('minecraft/tags/block/sand', 'minecraft/tags/item/sand', 'minecraft/tags/item/smelts_to_glass', 'c/tags/block/sands', 'c/tags/item/sands'):
        tag(t, sands)
    # spec Part B 1.7: soil and sand slabs count as dirt / sand for what may grow on them (block tags only)
    tag('minecraft/tags/block/sand', sands + ['realterra:%s_slab' % s for s in ('sand', 'red_sand', 'black_sand', 'white_sand')])
    tag('minecraft/tags/block/dirt', ['realterra:%s_slab' % s for s in ('grass', 'dirt', 'coarse_dirt', 'rooted_dirt', 'podzol', 'mud', 'moss')])
    tag('realterra/tags/block/generation_whitelist', blocks.whitelist())
    write(os.path.join(A, 'lang/en_us.json'), dict(sorted(lang.items())))
    write(os.path.join(R, 'realterra_blocks.json'), {
        'sands': [{'id': s, 'dust': d} for s, d, _ in blocks.SANDS],
        'slabs': [{'id': s, 'base': b, 'behaviour': beh} for s, b, beh in blocks.SLABS],
        'slab_map': blocks.slab_map(),
        'snow_slab_bases': blocks.SNOW_SLAB_BASES,
        'woods': [w[0] for w in blocks.NEW_WOODS],
        'leaves': [{'id': l[0], 'kind': l[3]} for l in blocks.LEAVES],
        'plants': [{'id': p[0], 'kind': p[1]} for p in blocks.PLANTS],
        'fallen_leaves': [f[0] for f in blocks.FALLEN_LEAVES],
        'ocean': [{'id': o[0], 'kind': o[1], 'light': o[4]} for o in blocks.OCEAN]})
    print('wrote %d files' % n_written)


if __name__ == '__main__':
    main()
