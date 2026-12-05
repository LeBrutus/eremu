"""
Streams Reflowing bank styles that use blocks outside the spec's natural-block whitelist, overridden with natural
equivalents (packed mud -> coarse dirt, smooth sandstone -> sandstone). Run with the Streams Reflowing jar as argument;
writes the overrides into this mod's data, which loads over Streams Reflowing's own files.
"""
import json, sys, zipfile, os

SWAP = {'minecraft:packed_mud': 'minecraft:coarse_dirt', 'minecraft:smooth_sandstone': 'minecraft:sandstone'}
OUT = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/resourcepacks/sr_banks/data/streamsreflowing/streamsreflowing/bank_style')


def swap(v):
    if isinstance(v, dict):
        return {k: swap(x) for k, x in v.items()}
    if isinstance(v, list):
        return [swap(x) for x in v]
    return SWAP.get(v, v)


def main(jar):
    os.makedirs(OUT, exist_ok=True)
    with zipfile.ZipFile(jar) as z:
        for n in z.namelist():
            if '/bank_style/' in n and n.endswith('.json'):
                raw = z.read(n).decode()
                if any(k in raw for k in SWAP):
                    with open(os.path.join(OUT, os.path.basename(n)), 'w') as f:
                        json.dump(swap(json.loads(raw)), f, indent=2)
                    print('override', os.path.basename(n))


if __name__ == '__main__':
    main(sys.argv[1])
