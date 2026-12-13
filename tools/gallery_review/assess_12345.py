#!/usr/bin/env python3
"""My review of the seed 12345 base screenshots against the A7 rows, written to docs/gallery/data/assessment.json.
Codes per A7 clause (split on ',' and ';'): m = matched, p = partial, x = missing. Notes say what the images show."""
import os, sys, re, json
sys.path.insert(0, os.path.join(os.path.dirname(__file__), '..'))
import gallery

R = {
 'abyssal_plain': ('partial', 'mp', {1: 'floor is quiet; rock rafts floated on the water surface (fixed in G2)'}),
 'aeolian_volcanic_islands': ('partial', 'mxpp', {0: 'steep cone, but terraced into 1-block contour steps', 1: 'no lava channels visible', 3: 'vegetation spread over the whole cone'}),
 'alabaster_coast': ('missing', 'xxxp', {0: 'one tall striped stack in the sea; the coast itself is a dry grey plain below sea level (flooded in G2)', 3: 'a stack, no arch'}),
 'antarctic_ice_sheet': ('partial', 'pxxpx', {0: 'domes present but covered in vanilla ice spikes (removed in G2)', 3: 'nunatak is a smooth black cylinder with flat panels', 4: 'ice spikes everywhere'}),
 'antarctic_ice_shelf': ('partial', 'ppx', {0: 'tabular top with contour outlines; front is a wall of vertical brown/grey stripes', 1: 'stripes are vertical, not horizontal beds'}),
 'antarctic_peninsula': ('missing', 'xpxx', {1: 'a smooth dark cliff with square cave holes punched through'}),
 'aso_grasslands': ('partial', 'pmp', {0: 'convex hills, but a dark line at every 1-block contour step'}),
 'azores_volcanic_islands': ('partial', 'pxmp', {0: 'cone with a huge vertical pillar next to it', 2: 'green gullies with waterfalls'}),
 'black_forest': ('partial', 'mpx', {0: 'closed conifer stands with clearings', 1: 'clearings show speckled pink granite and stone, not tors'}),
 'bungle_bungle_range': ('matched', 'mm', {0: 'striped beehive domes with slots'}),
 'chukotka_tundra': ('partial', 'pxxp', {0: 'grey stepped stone mountains dominate; little polygon ground'}),
 'colorado_plateau': ('partial', 'pmpx', {1: 'red/orange layered rim seen in the distance', 3: 'no river visible in the captured spots'}),
 'coral_triangle_shallows': ('partial', 'mpp', {0: 'patch reefs visible from above; Phang Nga towers stand in it'}),
 'emperor_seamounts': ('partial', 'p', {0: 'seen only as dark shapes under 60+ blocks of water'}),
 'exmouth_peninsula': ('partial', 'pm', {0: 'pale sand and red ground, beach to turquoise shelf; contour lines on sand'}),
 'fiordland': ('partial', 'mpp', {0: 'near-vertical dark walls over dark water', 1: 'a few falls', 2: 'forest on the shoulders, snow-dusted'}),
 'great_barrier_reef': ('partial', 'mpm', {0: 'rich reef seen underwater; floating rock rafts on the surface (fixed in G2)'}),
 'great_blue_hole': ('missing', 'xm', {0: 'the shaft is not visible in any shot (camera too far / water too dark)'}),
 'great_rift_valley_savanna': ('partial', 'mpp', {1: 'escarpment present but terraced', 2: 'acacias scattered evenly'}),
 'guilin_karst': ('partial', 'pxxm', {0: 'towers present with autumn forest; tower faces are flat grey panels'}),
 'gulf_of_mexico_brine_pool': ('partial', 'p', {0: 'yellow brine pool and rings on a dark green floor'}),
 'gulf_of_mexico_brine_pools': ('partial', 'pp', {0: 'pools hard to see; a Phang Nga tower and grey floating patches on the surface (rafts, fixed in G2)'}),
 'ha_long_bay': ('partial', 'mmp', {0: 'clustered karst islands with green tops'}),
 'hamersley_gorges': ('missing', 'xp', {0: 'the gorge is buried under flowing water sheets from the waterfall feature (fix in G2b)'}),
 'hejaz_wadis': ('partial', 'pp', {0: 'red rock and sandy floors, but heavily terraced'}),
 'hokkaido_volcanic_plain': ('partial', 'mxm', {0: 'cone with golden grass; some chunks still unrendered in the signature shot'}),
 'icelandic_highlands': ('missing', 'xxp', {0: 'slopes covered in flowing water sheets from the waterfall feature (fix in G2b)'}),
 'japanese_ginkgo_forest': ('partial', 'pmx', {0: 'yellow canopy; a grey stone mountain with water lines on it'}),
 'japanese_lily_fields': ('partial', 'mp', {0: 'red spider lilies on grass', 1: 'contour lines drawn as dark steps'}),
 'karelian_birch_forest': ('matched', 'pmm', {1: 'birch and autumn colour cohorts on an irregular lake shore'}),
 'kimberley_scrubland': ('matched', 'mp', {0: 'red earth, sparse eucalypts and spinifex'}),
 'malagasy_highlands': ('partial', 'pxx', {0: 'red hills, no lavaka gullies seen'}),
 'maldivian_atoll_lagoon': ('partial', 'p', {0: 'turquoise lagoon over sand; straight orange lines of sargassum on the water'}),
 'maldivian_atolls': ('partial', 'ppmp', {0: 'reef visible; straight sargassum lines across the surface'}),
 'maranhao_dunes': ('partial', 'pmx', {2: 'lagoon water shows a grid of seams at different levels'}),
 'mariana_trench': ('missing', 'xxx', {0: 'nothing visible: water too deep for the camera'}),
 'menabe_baobab_plains': ('partial', 'xp', {0: 'the area is mostly shallow water now; a Phang Nga tower in view'}),
 'mid_atlantic_ridge': ('partial', 'pp', {0: 'red-lit vent field underwater; nothing visible from above'}),
 'moab_red_rock_country': ('matched', 'mpp', {0: 'striped fins; dry grey ground below sea level beside the sea (flooded in G2)'}),
 'monterey_kelp_forest': ('partial', 'pm', {1: 'tall glowing kelp stands; floating rafts on the surface (fixed in G2)'}),
 'mu_cang_chai_terraces': ('missing', 'xxp', {0: 'flat sand and grass; terraces only in a small patch'}),
 'najd_rocky_desert': ('partial', 'mpp', {0: 'varied red/grey pediments, mushroom rock; heavy contour stepping'}),
 'namib_coast': ('partial', 'pmp', {0: 'red and pale sand patches, no ridges near the shore'}),
 'northern_california_redwoods': ('partial', 'pmpm', {0: 'grey stone slopes dominate, redwoods sparse'}),
 'northern_thai_rice_terraces': ('missing', 'xm', {0: 'stone mountain with patchy grass; no paddies'}),
 'norwegian_fjords': ('partial', 'pmx', {1: 'deep U-shaped trough with water', 2: 'water sheets standing on the walls (waterfall feature, fix in G2b)'}),
 'patagonian_andes': ('missing', 'pxx', {0: 'horns present but covered in flowing water sheets (fix in G2b)'}),
 'patagonian_forest': ('partial', 'mp', {0: 'beech forest on grey stone slopes'}),
 'patagonian_steppe': ('partial', 'mpm', {0: 'golden steppe; grey dry ground below sea level beside it (flooded in G2)'}),
 'phang_nga_bay': ('partial', 'px', {0: 'towers have flat vertical faces; one is a flat-topped slab ~30x100 blocks'}),
 'polar_ocean': ('matched', 'mm', {1: 'pack ice gradients and icebergs; contour outlines on the ice'}),
 'river_arid': ('matched', '', {}),
 'river_tropical': ('matched', '', {}),
 'rocky_mountain_geyser_basin': ('partial', 'ppp', {0: 'pink/white sinter patches on a stepped mountain; pools small'}),
 'rocky_mountain_lakes': ('matched', 'mmmm', {0: 'lakes among conifers below red-grey walls'}),
 'sagano_bamboo_grove': ('matched', 'mpm', {0: 'dense bamboo canopy'}),
 'saharan_erg': ('partial', 'ppmx', {1: 'dunes present but stepped in 1-block contours; pink speckle on a rock dome'}),
 'sahel_scrub': ('missing', 'xx', {0: 'the captured spot is sea with Phang Nga towers; biome placement suspicious'}),
 'sargasso_sea': ('matched', 'mm', {0: 'mats along drift lines with open gaps'}),
 'scandinavian_taiga': ('partial', 'mpx', {2: 'an ice-shelf wall with vertical stripes stands next to the taiga'}),
 'siberian_tundra': ('partial', 'ppxp', {0: 'snowy plain, staircase contour lines everywhere'}),
 'sichuan_travertine_lakes': ('partial', 'pmp', {1: 'turquoise tier pools on white calcite under autumn trees'}),
 'socotra_coast': ('partial', 'mpm', {0: 'rocky headland and dragon trees; one tall stack'}),
 'socotra_highlands': ('matched', 'mm', {1: 'dragon-tree groves on red benches'}),
 'south_iceland_coast': ('partial', 'pmp', {0: 'black column bundles; one tall flat-faced block'}),
 'southern_alps': ('missing', 'pxx', {0: 'whole mountainsides under flowing water sheets (waterfall feature, fix in G2b)'}),
 'takachiho_gorge': ('partial', 'xxpm', {0: 'only forest visible from the captured spots; the gorge is hidden under trees'}),
 'tuwaiq_escarpment': ('matched', 'mpp', {0: 'long layered escarpment wall'}),
 'wulingyuan_pillars': ('partial', 'mpm', {0: 'tall grouped pillars over forest; water lines down the slopes (waterfall feature)'}),
}

def main():
    a7, a71, partb, cat = gallery.spec_requirements()
    out = {}
    for b, (overall, codes, notes) in R.items():
        text = a7.get(b, {}).get('text', '')
        clauses = [c.strip() for c in re.split(r'[;,]', text) if c.strip()]
        items = []
        for i, c in enumerate(clauses):
            st = {'m': 'matched', 'p': 'partial', 'x': 'missing'}[codes[i]] if i < len(codes) else 'na'
            items.append([c, st, notes.get(i, '')])
        if not clauses and notes: items.append(['(no A7 row)', overall, '; '.join(notes.values())])
        out[b] = {'overall': overall, 'items': items}
    json.dump(out, open(os.path.join(gallery.DATA, 'assessment.json'), 'w'), indent=1)
    print(len(out), 'biomes assessed')

if __name__ == '__main__':
    main()
