# Problems found in the real-client images (draft, seed 12345 first)

P? Floating rock rafts on the open sea (abyssal plain): underwater outcrops built on the water surface
   (RockFeature.outcrop/blobs used WORLD_SURFACE_WG). Fixed in G2 (d1c6b47), not yet gated.
P? Dry land below sea level beside the sea: alabaster_coast 85% of its dry ground, menabe 67%, moab 39%,
   patagonian_steppe 22%, mu_cang_chai 14% (seed 12345, step-8 samples of each 1000x1000 area). Flat grey gravel
   flats at y 55-58 where the spec wants a grassy plateau 30-80 above the sea (alabaster). Aquifers only force sea
   water where the preliminary surface + 8 is below sea level.
P? Alabaster plateau not lifted: the plateau_canyon lift (55) does not show; the biome is a low gravel flat.
P? Antarctic ice sheet: hundreds of identical blue-ice spikes ("trees") everywhere; the nunatak is a smooth
   black cylinder (flat vertical panels); white terraced snow with contour outlines.
P? Antarctic ice shelf front: vertical brown/grey stripes in the ice wall.
P? Overview framing: 300 blocks out at render distance 16 put the target at the fog edge (fixed: 170 at 35 deg).
