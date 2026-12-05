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
        t = 'realterra:block/' + name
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
    tag('realterra/tags/block/generation_whitelist', blocks.whitelist())
    write(os.path.join(A, 'lang/en_us.json'), dict(sorted(lang.items())))
    write(os.path.join(R, 'realterra_blocks.json'), {
        'sands': [{'id': s, 'dust': d} for s, d, _ in blocks.SANDS],
        'slabs': [{'id': s, 'base': b, 'behaviour': beh} for s, b, beh in blocks.SLABS],
        'slab_map': blocks.slab_map(),
        'snow_slab_bases': blocks.SNOW_SLAB_BASES})
    print('wrote %d files' % n_written)


if __name__ == '__main__':
    main()
