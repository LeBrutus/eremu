"""Terrain landmarks (Part B section 3, B13). Written to src/main/resources/realterra_landmarks.json by gen_worldgen.

Placement (spec A10): one candidate per GRID x GRID blocks at a jittered point, so about one landmark per million blocks
of eligible biome. A candidate becomes the landmark of the biome at that point when the biome reaches at least
`radius` + MARGIN blocks around it and no river runs within `radius` + 24. A biome with two landmarks gets one or the
other per candidate.

Shapes (height profiles added to the terrain, 2D; `radius` and `height` in blocks, height above the local ground):
  mesa       flat cap, sheer stepped sides (bands of `step`)
  dome       smooth exfoliation dome, steepening towards the foot
  spire      needle with a flared foot
  towers3    three spires on a shared ridge base, in a slightly bent row
  twin       two summits with a saddle between them
  stacks     a group of 3-5 spires (sea stacks; stand out of the water when `sea`)
  pingo      grassy rounded mound with a small collapsed crater on top
  kopje      heap of rounded boulders (bumpy low hill)
  tor        blocky stacked granite outcrop
3D shapes (B16, realterra:landmark_solids; `radius` half the span, `height` the rise, `thick` the band, `width` across):
  arch       free-standing natural arch: a band along a half ellipse with legs down to the ground
  sea_arch   an arch standing in the water with a needle stack beside it
  bridge     a natural bridge high between two pillars (the pillars are 2D, the deck 3D)
`sea`: the landmark stands in water (the ground at its centre at least 4 blocks under the sea level); its base is the sea floor.
`rock`: bare rock where the landmark rises 3+ blocks over the terrain (surface rule realterra:landmark_rock).
"""

GRID = 1000
SOFT = {'pingo', 'mesa'}   # soil on top (a grassy mound; the mesa cap keeps the biome's ground)
MARGIN = 40

# highest visual impact first (tall shapes seen from far away)
LANDMARKS = [
    ('patagonian_andes', 'towers3', dict(radius=70, height=230, ridge=70)),            # three granite towers
    ('antarctic_peninsula', 'twin', dict(radius=90, height=200)),                       # twin rock peaks
    ('antarctic_ice_sheet', 'spire', dict(radius=26, height=170)),                      # tall nunatak spire
    ('phang_nga_bay', 'spire', dict(radius=16, height=110, sea=1)),                     # needle in open water
    ('ha_long_bay', 'twin', dict(radius=34, height=95, sea=1, saddle=0.25)),            # twin-tower island
    ('fiordland', 'dome', dict(radius=150, height=260, sea=1)),                         # dome mountain from the water
    ('malagasy_highlands', 'dome', dict(radius=120, height=150)),                       # large granite dome
    ('patagonian_steppe', 'mesa', dict(radius=110, height=70, step=10)),                # lone flat-topped mesa
    ('south_iceland_coast', 'stacks', dict(radius=60, height=55, sea=1)),               # tall sea-stack group
    ('chukotka_tundra', 'pingo', dict(radius=50, height=24)),                           # ice-cored pingo
    ('great_rift_valley_savanna', 'kopje', dict(radius=40, height=24)),                 # kopje
    ('black_forest', 'tor', dict(radius=18, height=22)),                                # granite tor
    # B16: 3D landmarks
    ('moab_red_rock_country', 'arch', dict(radius=34, height=50, thick=9, width=12)),     # huge arch
    ('wulingyuan_pillars', 'bridge', dict(radius=30, height=150, thick=8, width=14)),     # natural bridge high up
    ('alabaster_coast', 'sea_arch', dict(radius=22, height=40, thick=8, width=10, sea=1)),  # arch and needle (Etretat)
    ('hejaz_wadis', 'arch', dict(radius=20, height=36, thick=7, width=9)),               # rock arch
]


def config():
    return {'grid': GRID, 'margin': MARGIN, 'landmarks': [
        dict({'biome': 'realterra:' + b, 'shape': s, 'sea': 0, 'step': 0, 'ridge': 0, 'saddle': 0.35,
              'rock': 0 if s in SOFT else 1}, **p)
        for b, s, p in LANDMARKS]}


def rock_biomes():
    return {'realterra:' + b for b, s, p in LANDMARKS if s not in SOFT}
