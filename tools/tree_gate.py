#!/usr/bin/env python3
"""
G4 §9 tree gate: every tree a biome places must be a species of the owner's realterra_tree_species.json that lists
that biome. Reads the final biome definitions (tools/biome_defs.py, after every override) and the tree aliases
(tools/trees.py), so it checks exactly what gen_worldgen.py writes.

usage: tools/tree_gate.py        exit status 1 on any species placed outside its listed biomes, or not in the file
"""
import json, os, sys
sys.path.insert(0, os.path.dirname(__file__))
import biome_defs as bd
import trees

HERE = os.path.dirname(os.path.abspath(__file__))
SPECIES = os.path.join(HERE, '..', 'src/main/resources/data/realterra/config/realterra_tree_species.json')
VARIANTS = os.path.join(HERE, '..', 'src/main/resources/data/realterra/config/tree_variants.json')


def species_of(variant, ids, variants):
    """The owner's species a placed variant belongs to: itself if it is one, else the species named like its template
    folder (spruce_tall -> spruce, broadleaf_forest -> broadleaf, tropical_jungle_small -> tropical_jungle)."""
    if variant in ids:
        return variant
    folder = variants.get(variant, {}).get('folder')
    return folder if folder in ids else None


# sub-biomes that take their parent's tree list entry (the owner's file names the parent)
PARENT = {'maldivian_atoll_lagoon': 'maldivian_atolls'}


def main():
    sp = json.load(open(SPECIES))['species']
    # a biome entry may carry a note: "saharan_erg (oases)"
    allowed = {s['id']: {b.split(' (')[0].strip() for b in s.get('biomes', [])} for s in sp}
    variants = json.load(open(VARIANTS))['variants']
    bad, n = [], 0
    for bid, b in sorted(bd.BIOMES.items()):
        names = [t[0] for t in (b.get('trees') or [])]
        if bid in trees.LANDMARKS:
            names.append(trees.LANDMARKS[bid])
        for raw in names:
            v = species_of(trees.variant(raw), allowed, variants)
            n += 1
            if v is None:
                bad.append('%s: %s (%s) is not a species of realterra_tree_species.json' % (bid, raw, v))
            elif bid not in allowed[v] and PARENT.get(bid) not in allowed[v]:
                bad.append('%s: %s is not listed for this biome (listed: %s)' % (bid, v, ', '.join(sorted(allowed[v]))))
    print('tree gate: %d biome-tree placements checked, %d outside their species lists' % (n, len(bad)))
    for line in bad:
        print('  ' + line)
    print('PASS' if not bad else 'FAIL')
    return 1 if bad else 0


if __name__ == '__main__':
    sys.exit(main())
