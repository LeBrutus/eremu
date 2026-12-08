package com.realterra.worldgen.biome;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.realterra.worldgen.TerrainConstants;
import com.realterra.worldgen.density.archetype.Cells;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * Cell-based biome placement (test feedback round 1). The world is cut into irregular cells: a jittered grid, read
 * through a domain warp so borders wander. Three grids:
 * <ul>
 * <li>land cells ({@code land_spacing} blocks apart), each one main land biome;</li>
 * <li>ocean cells ({@code ocean_spacing}), each one ocean biome;</li>
 * <li>a fine grid ({@code rare_spacing}): a few of its cells hold a rare showcase biome over land or sea.</li>
 * </ul>
 * Where the base terrain is above sea level the land cell decides, below it the ocean cell. Each cell picks a biome at
 * random by weight, only from the biomes suited to its terrain class (land: coast, lowland, highland; ocean: shelf,
 * deep), sampled from the base terrain around the cell centre. No two touching cells of one grid share a biome: the
 * cells are ranked by a 3x3 colouring of the grid and each one avoids the choices of its lower-ranked neighbours.
 * <p>
 * Pure function of the world seed and the base height; cells are cached, so lookups (and /locate) are cheap. One
 * instance per seed, shared by the biome source, the landform masks and the climate outputs.
 */
public final class CellLayout {

    // ---------------------------------------------------------------- configuration (resource realterra_cells.json)
    public static final int COAST = 1, LOWLAND = 2, HIGHLAND = 4, SHELF = 8, DEEP = 16;

    public static final class Entry {
        public String id;
        public double weight = 1;
        public List<String> classes = List.of();
        public boolean rare, ocean;
        /** Blocks below sea level (of the base height) the biome still claims beside its cells' land (bays, fjords). */
        public double sea_reach;
        /** Climate parameters (-1..1) reported for the biome to the climate sampler (Streams Reflowing reads wetness). */
        public double temperature, humidity;
        transient int mask;
    }

    public static final class Config {
        public double land_spacing = 420, ocean_spacing = 620, rare_spacing = 210;
        public double jitter = 0.8, warp = 0.32;
        public double rare_chance = 0.35, ocean_rare_chance = 0.12;
        /** Mean base height of a land cell's probes above which it is highland. */
        public double highland = 190;
        /** An ocean cell is shelf if any probe's base height is above this. */
        public double shelf = 0;
        public List<Entry> biomes = new ArrayList<>();
    }

    public static final Config CONFIG = load();

    private static Config load() {
        try (var in = CellLayout.class.getResourceAsStream("/realterra_cells.json")) {
            if (in == null) throw new IllegalStateException("realterra_cells.json missing from the mod jar");
            Config c = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Config.class);
            for (Entry e : c.biomes) {
                int m = 0;
                for (String s : e.classes) m |= switch (s) {
                    case "coast" -> COAST; case "lowland" -> LOWLAND; case "highland" -> HIGHLAND;
                    case "shelf" -> SHELF; case "deep" -> DEEP;
                    default -> throw new IllegalArgumentException("unknown cell class " + s);
                };
                e.mask = m;
            }
            return c;
        } catch (java.io.IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public static int index(String id) {
        for (int i = 0; i < CONFIG.biomes.size(); i++) if (CONFIG.biomes.get(i).id.equals(id)) return i;
        return -1;
    }

    public static Entry entry(int i) { return CONFIG.biomes.get(i); }

    // ---------------------------------------------------------------- instances per seed
    private static final Map<Long, CellLayout> BY_SEED = new ConcurrentHashMap<>();
    private static volatile CellLayout last;

    /** The layout of a world: seed from a world-seeded noise, height = the seed-wired base height. */
    public static CellLayout of(long seed, DensityFunction height) {
        CellLayout l = BY_SEED.get(seed);
        if (l == null) {
            if (BY_SEED.size() > 16) BY_SEED.clear();
            // strip per-chunk caches (NoiseChunk's Cache2D and friends are single-threaded): the layout is shared
            DensityFunction clean = height.mapAll(f -> f);
            l = BY_SEED.computeIfAbsent(seed, s -> new CellLayout(s, clean));
        }
        last = l;
        return l;
    }

    /** The most recently used layout (fallback for callers that cannot reach the noise router). */
    public static CellLayout last() { return last; }

    static final int LAND = 0, OCEAN = 1, FINE = 2;
    private static final int CACHE = 1 << 16;

    public final long seed;
    public final DensityFunction height;
    private final double[] spacing;
    private final AtomicReferenceArray<Cell>[] cells;
    /** Pools of main (non-rare) biome indices per class bit, with cumulative weights. */
    private final int[][] pool = new int[32][];
    private final double[][] poolWeight = new double[32][];
    private final int[][] rarePool = new int[32][];
    private final double[][] rareWeight = new double[32][];
    private final int[] landAll, oceanAll;

    record Cell(long i, long j, double x, double z, int cls, int biome) {}

    @SuppressWarnings("unchecked")
    private CellLayout(long seed, DensityFunction height) {
        this.seed = seed;
        this.height = height;
        Config c = CONFIG;
        spacing = new double[]{c.land_spacing, c.ocean_spacing, c.rare_spacing};
        cells = new AtomicReferenceArray[]{new AtomicReferenceArray<Cell>(CACHE), new AtomicReferenceArray<Cell>(CACHE), new AtomicReferenceArray<Cell>(CACHE)};
        for (int bit : new int[]{COAST, LOWLAND, HIGHLAND, SHELF, DEEP}) {
            buildPool(bit, false);
            buildPool(bit, true);
        }
        List<Integer> la = new ArrayList<>(), oa = new ArrayList<>();
        for (int i = 0; i < c.biomes.size(); i++) {
            Entry e = c.biomes.get(i);
            if (e.rare || e.mask == 0) continue;
            (e.ocean ? oa : la).add(i);
        }
        landAll = la.stream().mapToInt(Integer::intValue).toArray();
        oceanAll = oa.stream().mapToInt(Integer::intValue).toArray();
    }

    private void buildPool(int bit, boolean rare) {
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < CONFIG.biomes.size(); i++) {
            Entry e = CONFIG.biomes.get(i);
            if (e.rare == rare && (e.mask & bit) != 0 && e.weight > 0) ids.add(i);
        }
        int[] a = ids.stream().mapToInt(Integer::intValue).toArray();
        double[] w = new double[a.length];
        double s = 0;
        for (int k = 0; k < a.length; k++) { s += CONFIG.biomes.get(a[k]).weight; w[k] = s; }
        if (rare) { rarePool[bit] = a; rareWeight[bit] = w; } else { pool[bit] = a; poolWeight[bit] = w; }
    }

    // ---------------------------------------------------------------- geometry
    private double rand(long a, long b, int channel) { return Cells.rand(seed, a, b, channel); }

    /** Domain warp, applied once to the query position; all three grids are read in warped space. */
    public double warpX(double x, double z) {
        double s = spacing[LAND];
        return x + CONFIG.warp * s * vnoise(x, z, s * 0.8, 11) + 0.12 * s * vnoise(x, z, s * 0.25, 13);
    }

    public double warpZ(double x, double z) {
        double s = spacing[LAND];
        return z + CONFIG.warp * s * vnoise(x, z, s * 0.8, 12) + 0.12 * s * vnoise(x, z, s * 0.25, 14);
    }

    private double vnoise(double x, double z, double wavelength, int ch) {
        double fx = x / wavelength, fz = z / wavelength;
        long ix = (long) Math.floor(fx), iz = (long) Math.floor(fz);
        double tx = fx - ix, tz = fz - iz;
        tx = tx * tx * (3 - 2 * tx); tz = tz * tz * (3 - 2 * tz);
        double a = rand(ix, iz, ch), b = rand(ix + 1, iz, ch), c = rand(ix, iz + 1, ch), d = rand(ix + 1, iz + 1, ch);
        return 2 * (a + (b - a) * tx + (c - a) * tz + (a - b - c + d) * tx * tz) - 1;
    }

    double siteX(int g, long i, long j) { return (i + 0.5 + (rand(i, j, 20 + g * 2) - 0.5) * CONFIG.jitter) * spacing[g]; }
    double siteZ(int g, long i, long j) { return (j + 0.5 + (rand(i, j, 21 + g * 2) - 0.5) * CONFIG.jitter) * spacing[g]; }

    private double baseHeight(double x, double z) {
        return height.compute(new DensityFunction.SinglePointContext((int) Math.floor(x), 0, (int) Math.floor(z)));
    }

    // ---------------------------------------------------------------- cells
    Cell cell(int g, long i, long j) {
        long key = i * 0x9E3779B1L + j;
        int idx = (int) ((key * 0x9E3779B97F4A7C15L) >>> 48);
        Cell c = cells[g].get(idx);
        if (c != null && c.i == i && c.j == j) return c;
        c = build(g, i, j);
        cells[g].set(idx, c);
        return c;
    }

    /** Terrain class of a cell from its centre and six probes around it (the site is in warped space: unwarp once). */
    private int classify(int g, double wx, double wz) {
        double x = wx - (warpX(wx, wz) - wx), z = wz - (warpZ(wx, wz) - wz);
        double r = 0.4 * spacing[g];
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE, sum = 0;
        double sea = TerrainConstants.SEA_LEVEL;
        for (int k = 0; k < 7; k++) {
            double a = k * Math.PI / 3;
            double h = k == 6 ? baseHeight(x, z) : baseHeight(x + r * Math.cos(a), z + r * Math.sin(a));
            min = Math.min(min, h); max = Math.max(max, h); sum += h;
        }
        if (g == OCEAN) return max > CONFIG.shelf ? SHELF : DEEP;
        if (min < sea) return COAST;
        return sum / 7 > CONFIG.highland ? HIGHLAND : LOWLAND;
    }

    private Cell build(int g, long i, long j) {
        double x = siteX(g, i, j), z = siteZ(g, i, j);
        if (g == FINE) {
            // rare cells only on an even sub-grid: two rare cells never touch
            if (Math.floorMod(i, 2) != 0 || Math.floorMod(j, 2) != 0) return new Cell(i, j, x, z, 0, -1);
            double ux = x - (warpX(x, z) - x), uz = z - (warpZ(x, z) - z);
            boolean land = baseHeight(ux, uz) >= TerrainConstants.SEA_LEVEL + 2;
            double roll = rand(i, j, 40);
            if (roll >= (land ? CONFIG.rare_chance : CONFIG.ocean_rare_chance)) return new Cell(i, j, x, z, 0, -1);
            int cls = land ? classify(LAND, x, z) : classify(OCEAN, x, z);
            int[] p = rarePool[cls];
            if (p == null || p.length == 0) return new Cell(i, j, x, z, cls, -1);
            return new Cell(i, j, x, z, cls, pick(p, rareWeight[cls], rand(i, j, 41)));
        }
        int cls = classify(g, x, z);
        // Cells ranked below this one (5x5 colouring of the grid) have chosen first. Avoid the biomes of those that
        // share a border with it (exact Voronoi test), and where possible those of the others nearby too, so a
        // biome seldom repeats one cell apart.
        int rank = rank(i, j);
        int[] taken = new int[24], near = new int[24];
        int n = 0, m = 0;
        for (long a = i - 2; a <= i + 2; a++) for (long b = j - 2; b <= j + 2; b++) {
            if (a == i && b == j || rank(a, b) > rank) continue;
            int ob = cell(g, a, b).biome;
            if (adjacent(g, i, j, a, b)) taken[n++] = ob; else near[m++] = ob;
        }
        int[] p = pool[cls];
        double[] w = poolWeight[cls];
        for (int roll = 0; roll < 32 && p.length > 0; roll++) {
            int b = pick(p, w, rand(i, j, 50 + roll));
            if (!contains(taken, n, b) && (roll >= 16 || !contains(near, m, b))) return new Cell(i, j, x, z, cls, b);
        }
        for (int b : p) if (!contains(taken, n, b)) return new Cell(i, j, x, z, cls, b);
        int[] all = g == OCEAN ? oceanAll : landAll;
        int start = (int) (rand(i, j, 49) * all.length);
        for (int k = 0; k < all.length; k++) {
            int b = all[(start + k) % all.length];
            if (!contains(taken, n, b)) return new Cell(i, j, x, z, cls, b);
        }
        return new Cell(i, j, x, z, cls, all[start]);
    }

    private static int rank(long i, long j) { return (int) (Math.floorMod(i, 5) * 5 + Math.floorMod(j, 5)); }

    /**
     * Whether the cells of sites (i, j) and (a, b) of grid g share a border: some point of their bisector is no
     * closer to any other site. Each other site cuts the bisector line to a half-line; the cells touch if the cuts
     * leave an interval (or nearly do: corners count).
     */
    public boolean adjacent(int g, long i, long j, long a, long b) {
        double ax = siteX(g, i, j), az = siteZ(g, i, j), bx = siteX(g, a, b), bz = siteZ(g, a, b);
        double mx = (ax + bx) / 2, mz = (az + bz) / 2, ux = -(bz - az), uz = bx - ax;
        double lo = Double.NEGATIVE_INFINITY, hi = Double.POSITIVE_INFINITY;
        // cells that nearly meet at a corner (within 32 blocks along the bisector) count as touching
        double slack = 32 / Math.sqrt(ux * ux + uz * uz);
        long i0 = Math.min(i, a) - 2, i1 = Math.max(i, a) + 2, j0 = Math.min(j, b) - 2, j1 = Math.max(j, b) + 2;
        for (long c = i0; c <= i1; c++) for (long d = j0; d <= j1; d++) {
            if (c == i && d == j || c == a && d == b) continue;
            double cx = siteX(g, c, d), cz = siteZ(g, c, d);
            // |P - A|^2 <= |P - C|^2  <=>  2 P.(C - A) <= |C|^2 - |A|^2, with P = M + t u
            double kx = cx - ax, kz = cz - az;
            double coef = 2 * (kx * ux + kz * uz);
            double rhs = (cx * cx + cz * cz) - (ax * ax + az * az) - 2 * (mx * kx + mz * kz);
            if (Math.abs(coef) < 1e-12) { if (rhs < 0) return false; continue; }
            double t = rhs / coef;
            if (coef > 0) hi = Math.min(hi, t); else lo = Math.max(lo, t);
            if (lo >= hi + slack) return false;
        }
        return true;
    }

    private static boolean contains(int[] a, int n, int v) {
        for (int k = 0; k < n; k++) if (a[k] == v) return true;
        return false;
    }

    private static int pick(int[] ids, double[] cum, double r) {
        double t = r * cum[cum.length - 1];
        for (int k = 0; k < ids.length; k++) if (t < cum[k]) return ids[k];
        return ids[ids.length - 1];
    }

    /** For checks: {i, j, biome} of the cell of grid g (0 land, 1 ocean, 2 fine) at block (x, z). */
    public long[] cellAt(int g, double x, double z) {
        Cell c = nearest(g, warpX(x, z), warpZ(x, z));
        return new long[]{c.i, c.j, c.biome};
    }

    // ---------------------------------------------------------------- queries
    /** Result of a lookup. edge = distance (warped blocks) to the nearest border with another biome; other = that biome. */
    public static final class Hit {
        public int biome = -1, other = -1;
        public double edge = Double.MAX_VALUE;
        public boolean rare;
    }

    /** Nearest site of grid g to warped point (wx, wz). */
    private Cell nearest(int g, double wx, double wz) {
        double s = spacing[g];
        long gi = (long) Math.floor(wx / s), gj = (long) Math.floor(wz / s);
        double best = Double.MAX_VALUE;
        long bi = 0, bj = 0;
        // sites jitter by up to 0.4 of the spacing: the nearest can be two grid steps away
        for (long a = gi - 2; a <= gi + 2; a++) for (long b = gj - 2; b <= gj + 2; b++) {
            double dx = siteX(g, a, b) - wx, dz = siteZ(g, a, b) - wz, d = dx * dx + dz * dz;
            if (d < best) { best = d; bi = a; bj = b; }
        }
        return cell(g, bi, bj);
    }

    /**
     * Distance from (wx, wz), inside cell c, to the nearest border of c with a site whose biome fails `same`
     * (Voronoi bisector distance), and that site's biome. Stops looking beyond `limit`.
     */
    private void edge(int g, Cell c, double wx, double wz, java.util.function.IntPredicate same, double limit, Hit out) {
        double s = spacing[g];
        double dc = (c.x - wx) * (c.x - wx) + (c.z - wz) * (c.z - wz);
        for (long a = c.i - 2; a <= c.i + 2; a++) for (long b = c.j - 2; b <= c.j + 2; b++) {
            if (a == c.i && b == c.j) continue;
            double sx = siteX(g, a, b), sz = siteZ(g, a, b);
            double ds = (sx - wx) * (sx - wx) + (sz - wz) * (sz - wz);
            double sep = Math.sqrt((sx - c.x) * (sx - c.x) + (sz - c.z) * (sz - c.z));
            double d = (ds - dc) / (2 * sep);
            if (d >= out.edge || d >= limit) continue;
            int ob = cell(g, a, b).biome;
            if (same.test(ob)) continue;
            out.edge = Math.max(0, d);
            out.other = ob;
        }
    }

    /**
     * Biome at a block. land: whether the base terrain is land here (the caller usually has the height already).
     * Fills edge/other only when limit > 0.
     */
    public Hit biome(double x, double z, double h, double limit, Hit out) {
        out.biome = -1; out.other = -1; out.edge = Double.MAX_VALUE; out.rare = false;
        double wx = warpX(x, z), wz = warpZ(x, z);
        double sea = TerrainConstants.SEA_LEVEL;
        boolean land = h >= sea;
        Cell f = nearest(FINE, wx, wz);
        if (f.biome >= 0) {
            Entry e = entry(f.biome);
            if (e.ocean ? !land : (land || h >= sea - e.sea_reach)) {
                out.biome = f.biome; out.rare = true;
                if (limit > 0) {
                    int me = f.biome;
                    edge(FINE, f, wx, wz, b -> b == me, limit, out);
                    if (out.other < 0) out.other = landOrOcean(land, h, wx, wz);
                }
                return out;
            }
        }
        if (!land) {
            // bays and fjords: a land cell's biome reaches over shallow water beside it; every land biome keeps the
            // first 4 blocks of water depth, so its beach (black sand by South Iceland...) runs on under the water
            Cell l = nearest(LAND, wx, wz);
            Entry le = l.biome >= 0 ? entry(l.biome) : null;
            int g = le != null && h >= sea - Math.max(4, le.sea_reach) ? LAND : OCEAN;
            Cell c = g == LAND ? l : nearest(OCEAN, wx, wz);
            out.biome = c.biome;
            if (limit > 0) { int me = c.biome; edge(g, c, wx, wz, b -> b == me, limit, out); }
        } else {
            Cell c = nearest(LAND, wx, wz);
            out.biome = c.biome;
            if (limit > 0) { int me = c.biome; edge(LAND, c, wx, wz, b -> b == me, limit, out); }
        }
        if (limit > 0) rareEdge(wx, wz, out.biome, limit, out);
        return out;
    }

    private int landOrOcean(boolean land, double h, double wx, double wz) {
        return nearest(land ? LAND : OCEAN, wx, wz).biome;
    }

    /** Distance to the nearest rare cell (other than one of `me`) that cuts into the current cell. */
    private void rareEdge(double wx, double wz, int me, double limit, Hit out) {
        double s = spacing[FINE];
        Cell f = nearest(FINE, wx, wz);
        double df = (f.x - wx) * (f.x - wx) + (f.z - wz) * (f.z - wz);
        for (long a = f.i - 2; a <= f.i + 2; a++) for (long b = f.j - 2; b <= f.j + 2; b++) {
            if (Math.floorMod(a, 2) != 0 || Math.floorMod(b, 2) != 0 || (a == f.i && b == f.j)) continue;
            double sx = siteX(FINE, a, b), sz = siteZ(FINE, a, b);
            double ds = (sx - wx) * (sx - wx) + (sz - wz) * (sz - wz);
            double sep = Math.sqrt((sx - f.x) * (sx - f.x) + (sz - f.z) * (sz - f.z));
            double d = (ds - df) / (2 * sep);
            if (d >= out.edge || d >= limit) continue;
            int rb = cell(FINE, a, b).biome;
            if (rb < 0 || rb == me) continue;
            out.edge = Math.max(0, d);
            out.other = rb;
        }
    }

    /**
     * 0..1 membership of a biome set for landform masks: 1 inside the cells of those biomes, falling to 0 at the
     * cell border over `fade` blocks. Rare cells and other cells cut the area; land/sea is handled by the caller.
     */
    public double membership(double x, double z, double h, java.util.BitSet set, double fade) {
        Probe p = probe(x, z);
        boolean fineIn = p.fine.biome >= 0 && set.get(p.fine.biome);
        if (!fineIn && !set.get(p.land.biome) && !set.get(p.ocean.biome)) return 0;   // the usual case: not here
        double wx = p.wx, wz = p.wz;
        Hit out = new Hit();
        double sea = TerrainConstants.SEA_LEVEL;
        if (fineIn) {
            edge(FINE, p.fine, wx, wz, b -> b >= 0 && set.get(b), fade, out);
            return smooth(out.edge / fade);
        }
        // both grids: a land biome's landform may reach over the sea (fjords, bays), an ocean's under the shore
        double best = 0;
        for (int g = LAND; g <= OCEAN; g++) {
            Cell c = g == LAND ? p.land : p.ocean;
            if (!set.get(c.biome)) continue;
            out.edge = Double.MAX_VALUE;
            edge(g, c, wx, wz, b -> set.get(b), fade, out);
            // rare cells of other biomes cut in (only where they would show: over land for land rares)
            double e = out.edge;
            Hit r = new Hit();
            r.edge = e;
            rareEdgeSet(wx, wz, set, fade, r, g == LAND ? h >= sea : h < sea);
            best = Math.max(best, smooth(Math.min(e, r.edge) / fade));
        }
        return best;
    }

    /** The warped position and nearest cells of one column, kept per thread: the masks of a column share them. */
    static final class Probe {
        int x = Integer.MIN_VALUE, z;
        double wx, wz;
        Cell fine, land, ocean;
        CellLayout owner;
    }

    private static final ThreadLocal<Probe> PROBE = ThreadLocal.withInitial(Probe::new);

    Probe probe(double x, double z) {
        Probe p = PROBE.get();
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        if (p.x == ix && p.z == iz && p.owner == this) return p;
        p.x = ix; p.z = iz; p.owner = this;
        p.wx = warpX(ix, iz); p.wz = warpZ(ix, iz);
        p.fine = nearest(FINE, p.wx, p.wz);
        p.land = nearest(LAND, p.wx, p.wz);
        p.ocean = nearest(OCEAN, p.wx, p.wz);
        return p;
    }

    private void rareEdgeSet(double wx, double wz, java.util.BitSet set, double limit, Hit out, boolean shows) {
        if (!shows) return;
        Cell f = nearest(FINE, wx, wz);
        double df = (f.x - wx) * (f.x - wx) + (f.z - wz) * (f.z - wz);
        for (long a = f.i - 2; a <= f.i + 2; a++) for (long b = f.j - 2; b <= f.j + 2; b++) {
            if (Math.floorMod(a, 2) != 0 || Math.floorMod(b, 2) != 0) continue;
            double d;
            if (a == f.i && b == f.j) d = 0;
            else {
                double sx = siteX(FINE, a, b), sz = siteZ(FINE, a, b);
                double ds = (sx - wx) * (sx - wx) + (sz - wz) * (sz - wz);
                double sep = Math.sqrt((sx - f.x) * (sx - f.x) + (sz - f.z) * (sz - f.z));
                d = (ds - df) / (2 * sep);
            }
            if (d >= out.edge || d >= limit) continue;
            int rb = cell(FINE, a, b).biome;
            if (rb < 0 || set.get(rb)) continue;
            out.edge = Math.max(0, d);
        }
    }

    static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }
}
