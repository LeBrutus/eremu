package com.realterra.worldgen.water;

import com.google.gson.Gson;
import com.realterra.worldgen.TerrainConstants;
import com.realterra.worldgen.biome.CellLayout;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * RealTerra's own river network (spec A5, Part B 1.4 and 1.5). A deterministic drainage graph on a coarse lattice of
 * jittered nodes ({@link #G} blocks apart):
 * <ol>
 * <li>each node samples the routing height (the landform-shaped terrain, before rivers and beaches) and drains to the
 * lowest of its 8 neighbours if that is lower (steepest descent); a node below sea level is an outlet; a node lower
 * than all its neighbours is a pit, where a lake forms;</li>
 * <li>a node's flow is the rain of the nodes whose downstream path reaches it within {@link #K} steps; edges with flow
 * above the threshold carry a river, 4 blocks wide at the source and up to 36 at large flow;</li>
 * <li>the water level of a node is the lowest "raw level" (routing height minus 1, minus the canyon or gorge incision of
 * its biome) among the nodes that reach it within K steps, so it never rises downstream; edges in between interpolate
 * it, and never upwards;</li>
 * <li>the river path between two nodes is a Hermite curve whose tangents are shared at each node (confluences join
 * pointing downstream), with a meander bend that vanishes at the nodes.</li>
 * </ol>
 * Everything is a pure function of the world seed and position: nodes are computed per tile of 16x16 nodes with a
 * K-node margin, which gives exactly the per-node definitions above wherever the tile boundary falls, so neighbouring
 * chunks agree without any chunk access. Tiles are cached, bounded, per world (no cross-world state).
 */
public final class RiverNetwork {

    public static final int G = 128, TILE = 16, K = 40, W = TILE + 2 * K;

    // ---------------------------------------------------------------- configuration (realterra_rivers.json)
    public static final class Style {
        public double rain = 1, valley_slope = 0.35, incision = 0, width = 1, depth = 1;
        /** valley | canyon | gorge | floodplain | braided */
        public String kind = "valley";
        /** Bank group for the surface: temperate | cold | arid | tropical | none */
        public String banks = "temperate";
        transient int kindId;
    }

    public static final class Config {
        public double threshold = 9, saturation = 260, min_width = 4, max_width = 36, lake_threshold = 9, jitter = 0.35;
        /** Deepest saddle (blocks over the pit) a basin is breached through; deeper basins are closed lakes. */
        public double max_breach = 24;
        /** A breached basin holds a lake if at least this deep. */
        public double min_lake_depth = 6;
        public Style defaults = new Style();
        public Map<String, Style> biomes = new HashMap<>();
    }

    public static final int VALLEY = 0, CANYON = 1, GORGE = 2, FLOODPLAIN = 3, BRAIDED = 4;
    public static final Config CONFIG = load();
    private static final Style[] STYLE_BY_BIOME;

    static {
        STYLE_BY_BIOME = new Style[CellLayout.CONFIG.biomes.size()];
        for (int i = 0; i < STYLE_BY_BIOME.length; i++) {
            Style s = CONFIG.biomes.getOrDefault(CellLayout.entry(i).id, CONFIG.defaults);
            STYLE_BY_BIOME[i] = s;
        }
    }

    private static Config load() {
        try (var in = RiverNetwork.class.getResourceAsStream("/realterra_rivers.json")) {
            Config c = in == null ? new Config() : new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Config.class);
            for (Style s : c.biomes.values()) s.kindId = kindId(s.kind);
            c.defaults.kindId = kindId(c.defaults.kind);
            return c;
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static int kindId(String k) {
        return switch (k) {
            case "canyon" -> CANYON; case "gorge" -> GORGE; case "floodplain" -> FLOODPLAIN; case "braided" -> BRAIDED;
            default -> VALLEY;
        };
    }

    public static Style style(int biome) { return biome < 0 ? CONFIG.defaults : STYLE_BY_BIOME[biome]; }

    // ---------------------------------------------------------------- instances per world
    private static final Map<Long, RiverNetwork> BY_SEED = new ConcurrentHashMap<>();

    /**
     * @param route the routing height: the landform-shaped terrain before rivers and beaches (seed-wired)
     * @param base  the base height the cell layout reads (seed-wired), for the biome of each node
     * @param floor the land before the landforms rose (after the relief envelope; seed-wired), for canyon floors
     */
    public static RiverNetwork of(long seed, DensityFunction route, DensityFunction base, DensityFunction floor, CellLayout layout) {
        RiverNetwork n = BY_SEED.get(seed);
        if (n == null) {
            if (BY_SEED.size() > 8) BY_SEED.clear();
            n = BY_SEED.computeIfAbsent(seed, s -> new RiverNetwork(s, route.mapAll(f -> f), base.mapAll(f -> f), floor.mapAll(f -> f), layout));
        }
        return n;
    }

    /** The network of a world, if one was made for this seed (surface rules and features look it up). */
    public static RiverNetwork forSeed(long seed) { return BY_SEED.get(seed); }

    /** B10: the network when exactly one world seed is loaded (null otherwise). */
    /** B13: the network of a world seed (as RiverCarve keys it), or null if it is not built yet. */
    public static RiverNetwork bySeed(long seed) { return BY_SEED.get(seed); }

    public static RiverNetwork only() {
        if (BY_SEED.size() != 1) return null;
        for (RiverNetwork n : BY_SEED.values()) return n;
        return null;
    }

    public final long seed;
    private final DensityFunction route, base, floor;
    private final CellLayout layout;
    private final Map<Long, Tile> tiles = new ConcurrentHashMap<>();

    private RiverNetwork(long seed, DensityFunction route, DensityFunction base, DensityFunction floor, CellLayout layout) {
        this.seed = seed; this.route = route; this.base = base; this.floor = floor; this.layout = layout;
    }

    // ---------------------------------------------------------------- nodes
    private double rand(long i, long j, int ch) {
        long h = seed * 0x9E3779B97F4A7C15L ^ i * 0xC2B2AE3D27D4EB4FL ^ j * 0x165667B19E3779F9L ^ (long) ch * 0x27D4EB2F165667C5L;
        h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 27; h *= 0x94D049BB133111EBL; h ^= h >>> 31;
        return (h >>> 11) * 0x1.0p-53;
    }

    public double nodeX(long i, long j) { return (i + 0.5 + (rand(i, j, 1) - 0.5) * 2 * CONFIG.jitter) * G; }
    public double nodeZ(long i, long j) { return (j + 0.5 + (rand(i, j, 2) - 0.5) * 2 * CONFIG.jitter) * G; }

    private double sample(DensityFunction f, double x, double z) {
        return f.compute(new DensityFunction.SinglePointContext((int) Math.floor(x), 0, (int) Math.floor(z)));
    }

    /**
     * Node samples shared by all tiles (their windows overlap about 5 times): exact values, so a tile built from the
     * cache is identical to one built from fresh samples. Direct-mapped and lossy (an entry is replaced by any other
     * node hashing to its slot), bounded at {@code 1 << BITS} entries (~4.5 MB); striped locks keep entries whole.
     */
    static final class NodeCache {
        static final int BITS = 18, SIZE = 1 << BITS, STRIPES = 64;
        final long[] keys = new long[SIZE];
        final long[] vals = new long[SIZE];
        final byte[] biomes = new byte[SIZE];
        final Object[] locks = new Object[STRIPES];
        { java.util.Arrays.fill(keys, Long.MIN_VALUE); for (int s = 0; s < STRIPES; s++) locks[s] = new Object(); }
        // a found entry, copied under the lock
        private final ThreadLocal<long[]> found = ThreadLocal.withInitial(() -> new long[2]);

        static long key(long i, long j) { return (i << 32) ^ (j & 0xFFFFFFFFL); }
        static int slot(long key) { long h = key * 0x9E3779B97F4A7C15L; return (int) (h >>> (64 - BITS)); }

        /** Slot index if the node is cached (its values are then readable by h/raw/biome), else -1. */
        long find(long i, long j) {
            long key = key(i, j); int sl = slot(key);
            long[] f = found.get();
            synchronized (locks[sl & (STRIPES - 1)]) {
                if (keys[sl] != key) return -1;
                f[0] = vals[sl]; f[1] = biomes[sl];
            }
            return sl;
        }
        float h(long slot) { return Float.intBitsToFloat((int) (found.get()[0] >>> 32)); }
        float raw(long slot) { return Float.intBitsToFloat((int) found.get()[0]); }
        byte biome(long slot) { return (byte) found.get()[1]; }

        void put(long i, long j, float h, float raw, byte biome) {
            long key = key(i, j); int sl = slot(key);
            synchronized (locks[sl & (STRIPES - 1)]) {
                keys[sl] = key;
                vals[sl] = ((long) Float.floatToRawIntBits(h) << 32) | (Float.floatToRawIntBits(raw) & 0xFFFFFFFFL);
                biomes[sl] = biome;
            }
        }
    }
    private final NodeCache nodes = new NodeCache();

    private static double sq(double v) { return v * v; }

    /** Pit marker in {@link Tile#down}. */
    static final int PIT = -2, OUTLET = -1;
    /** {@link Node#down()} of a node that drains off the lattice (sea or the window edge). */
    public static final int OUTLET_MARK = OUTLET;

    /** Node data of one tile (core TILE x TILE nodes; arrays cover the core plus a K-node margin). */
    final class Tile {
        final long ti, tj;            // tile index
        final long i0, j0;            // first node of the window
        final float[] x, z, h, raw;   // node position, routing height, raw water level
        final int[] down;             // window index of the downstream node, OUTLET or PIT
        final byte[] biome;           // (byte) cell biome index + 1, 0 = none
        final float[] acc, level;     // flow and water level, for the core plus a 2-node rim
        final float[] lake;           // lake level of pit nodes (NaN otherwise), core plus rim

        Tile(long ti, long tj) {
            this.ti = ti; this.tj = tj;
            i0 = ti * TILE - K; j0 = tj * TILE - K;
            int n = W * W;
            x = new float[n]; z = new float[n]; h = new float[n]; raw = new float[n];
            down = new int[n]; biome = new byte[n];
            acc = new float[n]; level = new float[n]; lake = new float[n];
            double sea = TerrainConstants.SEA_LEVEL;
            float[] rain = new float[n];
            for (int a = 0; a < W; a++) for (int b = 0; b < W; b++) {
                int k = a * W + b;
                long i = i0 + a, j = j0 + b;
                double px = nodeX(i, j), pz = nodeZ(i, j);
                x[k] = (float) px; z[k] = (float) pz;
                long slot = nodes.find(i, j);
                if (slot >= 0) {
                    h[k] = nodes.h(slot); raw[k] = nodes.raw(slot); biome[k] = nodes.biome(slot);
                } else {
                    double hr = sample(route, px, pz);
                    h[k] = (float) hr;
                    double bh = hr >= sea ? sample(base, px, pz) : 0;
                    int bi = hr >= sea ? layout.biome(px, pz, bh, 0, new CellLayout.Hit()).biome : -1;
                    biome[k] = (byte) (bi + 1);
                    Style s = style(bi);
                    double inc = 0, fl = bh;
                    if (s.kindId == CANYON && hr >= sea) fl = sample(floor, px, pz);
                    if (s.kindId == CANYON) inc = Math.max(0, hr - fl) + s.incision;
                    else if (s.kindId == GORGE) inc = s.incision;
                    raw[k] = (float) Math.max(sea, hr - 1 - inc);
                    // B12 (spec G10): canyon rivers are antecedent, routed on the land before the plateau rose
                    // (the floor: the land after the relief envelope, before the landforms), so they run straight
                    // through the mesas and cut the canyon down to their level, instead of winding around the plateaus
                    // through the lowlands. G4: the floor was the raw base height, whose valleys the envelope had
                    // filled, so canyon water left Colorado at sea level and cut 45-block trenches through the plains
                    if (s.kindId == CANYON && hr >= sea) h[k] = (float) Math.max(sea, Math.min(hr, fl));
                    nodes.put(i, j, h[k], raw[k], biome[k]);
                }
                rain[k] = (float) (h[k] >= sea ? style((biome[k] & 0xFF) - 1).rain : 0);
            }
            // steepest descent
            for (int a = 0; a < W; a++) for (int b = 0; b < W; b++) {
                int k = a * W + b;
                if (h[k] < sea) { down[k] = OUTLET; continue; }
                int best = PIT;
                double bestSlope = 0;
                for (int da = -1; da <= 1; da++) for (int db = -1; db <= 1; db++) {
                    if (da == 0 && db == 0) continue;
                    int na = a + da, nb = b + db;
                    if (na < 0 || nb < 0 || na >= W || nb >= W) continue;
                    int m = na * W + nb;
                    double dist = Math.sqrt(sq(x[m] - x[k]) + sq(z[m] - z[k]));
                    double s = (h[k] - h[m]) / dist;
                    if (s > bestSlope) { bestSlope = s; best = m; }
                }
                // a window-edge node whose real descent lies outside the window: mark as outlet (it is never in the
                // core rim, which is K nodes inside, so no traced value depends on it beyond K steps)
                if (best == PIT && (a == 0 || b == 0 || a == W - 1 || b == W - 1)) best = OUTLET;
                down[k] = best;
            }
            float[] pitDepth = new float[n];
            breach(pitDepth);
            openGorgeMouths();
            java.util.Arrays.fill(level, Float.NaN);
            java.util.Arrays.fill(lake, Float.NaN);
            // trace every window node downstream for up to K steps: flow and the lowest raw level reaching each node
            for (int k = 0; k < n; k++) {
                if (down[k] == OUTLET && h[k] < sea) continue;
                float r = rain[k], lo = raw[k];
                int cur = k;
                for (int step = 0; step <= K; step++) {
                    lo = Math.min(lo, raw[cur]);
                    // G4 §1: outside canyons and gorges a river runs at most its biome's breach depth below its own
                    // land: a canyon floor's level (Colorado, Y 75) carried on for kilometres through a plain at Y 108
                    // as a 30-block trench; now the plain's river drops into the canyon where they meet
                    if (h[cur] >= sea && !incising(cur)) lo = Math.max(lo, (float) (raw[cur] - maxBreach((biome[cur] & 0xFF) - 1)));
                    int ca = cur / W, cb = cur % W;
                    if (ca >= K - 2 && cb >= K - 2 && ca < K + TILE + 2 && cb < K + TILE + 2) {
                        acc[cur] += r;
                        level[cur] = Float.isNaN(level[cur]) ? lo : Math.min(level[cur], lo);
                    }
                    int d = down[cur];
                    if (d < 0) break;
                    cur = d;
                }
            }
            // pits: a lake at a level between the pit and its lowest neighbour
            for (int a = K - 2; a < K + TILE + 2; a++) for (int b = K - 2; b < K + TILE + 2; b++) {
                int k = a * W + b;
                // a lake where a basin holds water: closed basins (still pits) and breached basins at least
                // min_lake_depth deep
                boolean closed = down[k] == PIT;
                if (!closed && pitDepth[k] < CONFIG.min_lake_depth || acc[k] < CONFIG.lake_threshold) continue;
                double lowest = Double.MAX_VALUE;
                for (int da = -1; da <= 1; da++) for (int db = -1; db <= 1; db++) {
                    if (da == 0 && db == 0) continue;
                    lowest = Math.min(lowest, h[(a + da) * W + b + db]);
                }
                double lv = Math.max(sea + 1, h[k] + 0.55 * (lowest - h[k]) - 1);
                // a breached basin drains through its cut saddle: the lake stands at the level the river leaves at
                if (!closed && !Float.isNaN(level[k])) lv = Math.max(sea + 1, Math.min(lv, level[k]));
                lake[k] = (float) Math.floor(lv);
                level[k] = Math.min(level[k], lake[k]);
            }
        }

        /**
         * Depression breaching (spec A5: basin filling with explicit closed basins). Pits are taken lowest first; each
         * one's basin (every node draining to it) spills at its lowest saddle to a neighbour outside. If the saddle is at
         * most {@code max_breach} blocks over the pit, the flow path from the saddle node down to the pit is reversed, so
         * the basin drains out over the saddle along neighbour links (the river then cuts through the saddle down to the
         * level it reached the pit with). Deeper basins stay closed (endorheic): their rivers end in a lake. A basin is
         * the same whichever tile computes it, unless it reaches the window edge (K nodes, 5 km, from the core).
         */
        private void breach(float[] pitDepth) {
            int n = W * W;
            java.util.List<Integer> pits = new java.util.ArrayList<>();
            for (int k = 0; k < n; k++) if (down[k] == PIT) pits.add(k);
            pits.sort((a, b) -> Float.compare(h[a], h[b]));
            int[] root = new int[n];
            roots(root);
            for (int p : pits) {
                if (down[p] != PIT) continue;
                int bestK = -1, bestM = -1;
                double bestSaddle = Double.MAX_VALUE;
                for (int k = 0; k < n; k++) {
                    if (root[k] != p) continue;
                    int a = k / W, b = k % W;
                    for (int da = -1; da <= 1; da++) for (int db = -1; db <= 1; db++) {
                        int na = a + da, nb = b + db;
                        if ((da == 0 && db == 0) || na < 0 || nb < 0 || na >= W || nb >= W) continue;
                        int m = na * W + nb;
                        if (root[m] == p) continue;
                        double saddle = Math.max(h[k], h[m]);
                        if (saddle < bestSaddle || saddle == bestSaddle && h[m] < h[bestM]) { bestSaddle = saddle; bestK = k; bestM = m; }
                    }
                }
                if (bestK < 0) continue;
                pitDepth[p] = (float) (bestSaddle - h[p]);
                if (bestSaddle - h[p] > maxBreach((biome[bestK] & 0xFF) - 1)) continue;   // closed basin
                // reverse the path bestK -> ... -> p, then send bestK over the saddle
                int prev = bestM, cur = bestK;
                while (true) {
                    int next = down[cur];
                    down[cur] = prev;
                    if (cur == p) break;
                    prev = cur; cur = next;
                }
                // the basin now drains over the saddle: its nodes share the root beyond it
                int r2 = root[bestM];
                for (int k = 0; k < n; k++) if (root[k] == p) root[k] = r2;
            }
        }

        /**
         * Deepest saddle cut a river may make in the biome at the saddle (G4 §1): a few blocks in flat and rolling
         * biomes (whose relief envelope a deep breach cut would break; their deeper basins stay closed lakes),
         * max_breach elsewhere.
         */
        private static double maxBreach(int bi) {
            if (bi < 0) return CONFIG.max_breach;
            double cap = CellLayout.entry(bi).relief_cap;
            if (cap <= 0) return CONFIG.max_breach;
            return Math.min(CONFIG.max_breach, cap < 15 ? 4 : cap < 40 ? 8 : CONFIG.max_breach);
        }

        /** Whether node k lies in a biome whose rivers incise (canyon or gorge). */
        private boolean incising(int k) {
            int kind = style((biome[k] & 0xFF) - 1).kindId;
            return kind == CANYON || kind == GORGE;
        }

        /** Largest cut (blocks) a gorge or canyon may keep per node before its river leaves the incising biome. */
        static final double MOUTH_STEP = 10;
        /** How far downstream (nodes) a gorge or canyon node looks for the land it flows out into. */
        static final int EXIT_REACH = 16;

        /**
         * G4 §1: a gorge or canyon opens out towards its mouth. A node of an incising biome whose downstream path
         * reaches a non-incising biome within j nodes keeps at most (j - 0.5) MOUTH_STEP blocks of cut, and its level
         * stays at most 2 blocks below that land's (EXIT_REACH nodes at most), so the
         * river leaves the gorge near the level of the plain beyond (a 35-block gorge level carried into a plain cut
         * a trench through it: the level never rises downstream).
         */
        private void openGorgeMouths() {
            int n = W * W;
            double sea = TerrainConstants.SEA_LEVEL;
            for (int k = 0; k < n; k++) {
                if (h[k] < sea) continue;
                int kind = style((biome[k] & 0xFF) - 1).kindId;
                if (kind != CANYON && kind != GORGE) continue;
                double cut = h[k] - 1 - raw[k];
                if (cut <= 0) continue;
                int cur = k;
                for (int j = 1; j <= EXIT_REACH; j++) {
                    cur = down[cur];
                    if (cur < 0) break;
                    int kd = style((biome[cur] & 0xFF) - 1).kindId;
                    if (h[cur] < sea || (kd != CANYON && kd != GORGE)) {
                        double cap = (j - 0.5) * MOUTH_STEP;
                        if (cut > cap) raw[k] = (float) Math.max(sea, h[k] - 1 - cap);
                        // and never below the level of the land it flows out into: the level only falls downstream,
                        // so a gorge cut below its exit carried its level on and cut a 40-block trench through the
                        // plain beyond (Kimberley strips below the Hamersley and Bungle Bungle gorges)
                        if (h[cur] >= sea) raw[k] = (float) Math.max(raw[k], Math.min(h[k] - 1, raw[cur] - 2));
                        break;
                    }
                }
            }
        }

        /** Final node of every node's downstream path (itself for pits and outlets). */
        private void roots(int[] root) {
            int n = W * W;
            java.util.Arrays.fill(root, -1);
            int[] stack = new int[n];
            for (int k = 0; k < n; k++) {
                if (root[k] >= 0) continue;
                int sp = 0, cur = k;
                while (root[cur] < 0 && down[cur] >= 0) { stack[sp++] = cur; cur = down[cur]; if (sp >= n) break; }
                int r = root[cur] >= 0 ? root[cur] : cur;
                root[cur] = r;
                while (sp > 0) root[stack[--sp]] = r;
            }
        }

        int index(long i, long j) { return (int) ((i - i0) * W + (j - j0)); }
    }

    private Tile tile(long ti, long tj) {
        long key = com.realterra.worldgen.density.archetype.Cells.mix((ti << 32) ^ (tj & 0xFFFFFFFFL));
        Tile t = tiles.get(key);
        if (t != null && t.ti == ti && t.tj == tj) return t;
        if (tiles.size() > 192) tiles.clear();   // bounded: about 0.3 MB per tile
        Tile nt = new Tile(ti, tj);
        tiles.put(key, nt);
        return nt;
    }

    /** The tile owning node (i, j) as core. */
    private Tile owner(long i, long j) { return tile(Math.floorDiv(i, TILE), Math.floorDiv(j, TILE)); }

    // ---------------------------------------------------------------- per-node values (owner tile, so consistent)
    /** Node record as seen from its owner tile. */
    public record Node(long i, long j, double x, double z, double h, int down, long di, long dj, double acc, double level, double lake, int biome) {}

    /** Per-thread block of 9x9 nodes around the last query's lattice cell: neighbouring columns share it. */
    private static final class Block { RiverNetwork net; long ci = Long.MIN_VALUE, cj; final Node[] n = new Node[81]; }
    private static final ThreadLocal<Block> BLOCK = ThreadLocal.withInitial(Block::new);

    /** Node (i, j), from the thread's block when it covers it. */
    private Node near(long i, long j) {
        Block b = BLOCK.get();
        long a = i - b.ci + 4, c = j - b.cj + 4;
        if (b.net == this && a >= 0 && a < 9 && c >= 0 && c < 9) {
            int k = (int) (a * 9 + c);
            Node n = b.n[k];
            if (n == null) b.n[k] = n = node(i, j);
            return n;
        }
        return node(i, j);
    }

    private void focus(long ci, long cj) {
        Block b = BLOCK.get();
        if (b.net == this && b.ci == ci && b.cj == cj) return;
        b.net = this; b.ci = ci; b.cj = cj;
        java.util.Arrays.fill(b.n, null);
    }

    public Node node(long i, long j) {
        Tile t = owner(i, j);
        int k = t.index(i, j);
        int d = t.down[k];
        long di = 0, dj = 0;
        if (d >= 0) { di = t.i0 + d / W; dj = t.j0 + d % W; }
        return new Node(i, j, t.x[k], t.z[k], t.h[k], d < 0 ? d : 0, di, dj, t.acc[k], t.level[k], t.lake[k], t.biome[k] - 1);
    }

    public static double width(double acc) {
        Config c = CONFIG;
        if (acc < c.threshold) return 0;
        double t = Math.min(1, Math.sqrt((acc - c.threshold) / c.saturation));
        return c.min_width + (c.max_width - c.min_width) * t;
    }

    // ---------------------------------------------------------------- column query
    /** Result of a column query. */
    public static final class Hit {
        /** Distance (blocks) to the nearest river centreline, its half width, water level (float) there. */
        public double dist = Double.MAX_VALUE, half, level = Double.NaN;
        /** Signed side of the curve and curvature sign at the nearest point: inside of a bend where side * bend > 0. */
        public double side, bend;
        /** Lake: distance to the lake centre relative to its radius (< 1 inside), lake level. */
        public double lakeR = Double.MAX_VALUE, lakeLevel = Double.NaN;
        public int biome = -1, kind = VALLEY;
        public double valleySlope = 0.35, flow;
    }

    private static final ThreadLocal<Object[]> LAST = ThreadLocal.withInitial(() -> new Object[]{null, Long.MIN_VALUE, null});

    /** The river and lake nearest to block (x, z) within reach (cached per thread for the last column). */
    public Hit query(int bx, int bz) {
        Object[] last = LAST.get();
        long key = ((long) bx << 32) ^ (bz & 0xFFFFFFFFL);
        if (last[0] == this && (long) last[1] == key) return (Hit) last[2];
        Hit out = new Hit();
        double px = bx + 0.5, pz = bz + 0.5;
        long ci = (long) Math.floor(px / G), cj = (long) Math.floor(pz / G);
        focus(ci, cj);
        for (long i = ci - 2; i <= ci + 2; i++) for (long j = cj - 2; j <= cj + 2; j++) {
            Node n = near(i, j);
            if (!Double.isNaN(n.lake)) lakeHit(n, px, pz, out);
            if (n.down < 0 || n.acc < CONFIG.threshold) continue;
            edgeHit(n, px, pz, out);
        }
        last[0] = this; last[1] = key; last[2] = out;
        return out;
    }

    /**
     * Lake radius at angle a around a pit. G4 §10 (owner: circular lakes): an ellipse of the same area, 1.3-2.2 times
     * longer than wide on a random axis, with six harmonics for bays and points instead of three gentle ones.
     */
    private double lakeRadius(Node n, double a) {
        double base = Math.min(105, 26 + 5.5 * Math.sqrt(n.acc));
        double e = 1.3 + 0.9 * rand(n.i, n.j, 40), ax = rand(n.i, n.j, 41) * Math.PI;
        double c = Math.cos(a - ax), s = Math.sin(a - ax), A = base * Math.sqrt(e), B = base / Math.sqrt(e);
        double ell = A * B / Math.sqrt(sq(B * c) + sq(A * s));
        double w = 0;
        for (int k = 1; k <= 6; k++) w += Math.sin(k * a + rand(n.i, n.j, 30 + k) * 6.283) * (0.2 / Math.pow(k, 0.7));
        return Math.min(190, ell * Math.max(0.45, 1 + w));   // the query reads nodes within 2 cells (~190 blocks)
    }

    private void lakeHit(Node n, double px, double pz, Hit out) {
        double dx = px - n.x, dz = pz - n.z, d = Math.sqrt(sq(dx) + sq(dz));
        if (d > 200) return;
        double r = d / lakeRadius(n, Math.atan2(dz, dx));
        if (r < out.lakeR) { out.lakeR = r; out.lakeLevel = n.lake; }
    }

    /** Unit tangent at node n: the mean of its outgoing and main incoming directions. */
    private double[] tangent(Node n) {
        if (n.down < 0) return null;
        Node d = near(n.di, n.dj);
        double ox = d.x - n.x, oz = d.z - n.z, ol = Math.sqrt(sq(ox) + sq(oz));
        ox /= ol; oz /= ol;
        // main inflow: the upstream neighbour with the most flow
        Node main = null;
        for (long i = n.i - 1; i <= n.i + 1; i++) for (long j = n.j - 1; j <= n.j + 1; j++) {
            if (i == n.i && j == n.j) continue;
            Node m = near(i, j);
            if (m.down >= 0 && m.di == n.i && m.dj == n.j && m.acc >= CONFIG.threshold && (main == null || m.acc > main.acc)) main = m;
        }
        if (main != null) {
            double ix = n.x - main.x, iz = n.z - main.z, il = Math.sqrt(sq(ix) + sq(iz));
            ox += ix / il; oz += iz / il;
            double l = Math.sqrt(sq(ox) + sq(oz));
            if (l > 1e-6) { ox /= l; oz /= l; }
        }
        return new double[]{ox, oz};
    }

    private void edgeHit(Node n, double px, double pz, Hit out) {
        Node d = near(n.di, n.dj);
        double ex = d.x - n.x, ez = d.z - n.z, len = Math.sqrt(sq(ex) + sq(ez));
        // quick reject: farther than the edge length plus the widest valley reach
        double mx = (n.x + d.x) / 2, mz = (n.z + d.z) / 2;
        if (Math.sqrt(sq(px - mx) + sq(pz - mz)) > len / 2 + 0.35 * len + 160) return;
        double[] t0 = tangent(n);
        double[] t1 = d.down >= 0 ? tangent(d) : new double[]{ex / len, ez / len};
        // meander: a lateral bend vanishing at both nodes, size by hash, limited by the edge length
        double nx = -ez / len, nz = ex / len;
        double amp = meander(n, len, t0, t1, nx, nz), amp2 = (rand(n.i, n.j, 8) - 0.5) * 0.14 * len;
        final int S = 12;
        double bestD = Double.MAX_VALUE, bestT = 0, bestSide = 0, bestBend = 0;
        double prevX = n.x, prevZ = n.z;
        for (int s = 1; s <= S; s++) {
            double t = (double) s / S;
            double[] p = curve(n, d, t0, t1, len, amp, amp2, nx, nz, t);
            double t0x = prevX, t0z = prevZ;
            double sx = p[0] - t0x, sz = p[1] - t0z, sl2 = sx * sx + sz * sz;
            double u = sl2 < 1e-9 ? 0 : Math.max(0, Math.min(1, ((px - t0x) * sx + (pz - t0z) * sz) / sl2));
            double qx = t0x + u * sx, qz = t0z + u * sz;
            double dd = Math.sqrt(sq(px - qx) + sq(pz - qz));
            if (dd < bestD) {
                bestD = dd;
                bestT = (s - 1 + u) / S;
                bestSide = Math.signum(sx * (pz - t0z) - sz * (px - t0x));
                bestBend = Math.signum(amp * Math.sin(Math.PI * bestT) + amp2 * Math.sin(2 * Math.PI * bestT)) * -1;
            }
            prevX = p[0]; prevZ = p[1];
        }
        if (bestD >= out.dist) return;
        double w0 = width(n.acc), w1 = d.down == OUTLET && d.h < TerrainConstants.SEA_LEVEL ? w0 * 1.15 : Math.max(w0, width(d.acc));
        double sea = TerrainConstants.SEA_LEVEL;
        double l0 = n.level, l1 = d.h < sea ? sea : Math.min(n.level, Double.isNaN(d.level) ? n.level : d.level);
        Style st = style(n.biome);
        out.dist = bestD;
        out.half = 0.5 * (w0 + (w1 - w0) * bestT) * st.width;
        out.level = l0 + (l1 - l0) * bestT;
        out.side = bestSide;
        out.bend = bestBend;
        out.biome = n.biome;
        out.kind = st.kindId;
        out.valleySlope = st.valley_slope;
        out.flow = n.acc;
    }

    /**
     * Main meander bend of the edge from n, signed, in blocks. G4 §10 (owner: no straight river segments): at least
     * 7% of the edge length to one side, up to 20%, so no edge runs as a straight line between its nodes.
     */
    private double meander(Node n, double len, double[] t0, double[] t1, double nx, double nz) {
        double r = rand(n.i, n.j, 7) - 0.5;
        // the Hermite curve alone bows to the side of (t0 - t1) . normal at mid-edge (0.125 len times that): bend the
        // same way, so the meander adds to the bow instead of cancelling it into a straight run
        double bow = (t0[0] - t1[0]) * nx + (t0[1] - t1[1]) * nz;
        double sign = Math.abs(bow) > 0.05 ? Math.signum(bow) : Math.signum(r == 0 ? 1 : r);
        return sign * (0.07 + 0.26 * Math.abs(r)) * len;
    }

    /**
     * Largest distance of the river edge from node (i, j) to its straight chord, as a share of the chord length;
     * NaN when the node carries no river. Used by the self test's straight-river check.
     */
    public double edgeBend(long i, long j) {
        Node n = node(i, j);
        if (n.down < 0 || n.acc < CONFIG.threshold) return Double.NaN;
        Node d = near(n.di, n.dj);
        double ex = d.x - n.x, ez = d.z - n.z, len = Math.sqrt(sq(ex) + sq(ez));
        double[] t0 = tangent(n);
        double[] t1 = d.down >= 0 ? tangent(d) : new double[]{ex / len, ez / len};
        double nx = -ez / len, nz = ex / len, best = 0;
        double amp = meander(n, len, t0, t1, nx, nz), amp2 = (rand(n.i, n.j, 8) - 0.5) * 0.14 * len;
        for (int s = 1; s < 24; s++) {
            double[] p = curve(n, d, t0, t1, len, amp, amp2, nx, nz, s / 24.0);
            best = Math.max(best, Math.abs((p[0] - n.x) * nx + (p[1] - n.z) * nz));
        }
        return best / len;
    }

    /** Point at t on the edge n -> d: cubic Hermite with the shared node tangents, plus the meander bend. */
    private static double[] curve(Node n, Node d, double[] t0, double[] t1, double len, double amp, double amp2, double nx, double nz, double t) {
        double t2 = t * t, t3 = t2 * t;
        double h00 = 2 * t3 - 3 * t2 + 1, h10 = t3 - 2 * t2 + t, h01 = -2 * t3 + 3 * t2, h11 = t3 - t2;
        double x = h00 * n.x + h10 * t0[0] * len + h01 * d.x + h11 * t1[0] * len;
        double z = h00 * n.z + h10 * t0[1] * len + h01 * d.z + h11 * t1[1] * len;
        double off = amp * Math.sin(Math.PI * t) + amp2 * Math.sin(2 * Math.PI * t);
        return new double[]{x + nx * off, z + nz * off};
    }
}
