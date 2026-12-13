package com.realterra.worldgen.island;

import com.realterra.worldgen.TerrainConstants;
import com.realterra.worldgen.biome.CellLayout;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Round 2 island system (spec Part B 1.10): islands standing up from the open ocean, each type with its own shape and
 * biome. A pure function of the world seed and the pre-island base height, so every chunk agrees.
 * <ul>
 * <li>{@link #SOCOTRA}: one large island 2-4 km across, a raised limestone plateau with escarpments (Socotra Highlands)
 * ringed by a coastal plain (Socotra Coast); arid oceans, rare; the only place the Socotra biomes generate;</li>
 * <li>{@link #AZORES}: green eroded volcanic islands 0.8-2.5 km across, a broad shield with one or two old cones whose
 * craters hold lakes; temperate oceans;</li>
 * <li>{@link #AEOLIAN}: young steep dark cones 0.3-1.5 km across with a summit crater, some in small groups; arid and
 * tropical oceans;</li>
 * <li>{@link #ISLET}: rocky islets and sea stacks 10-80 blocks across in the shallow water off any coast, polar
 * included; they keep the sea's biome.</li>
 * </ul>
 * Atolls are the {@code maldivian_atolls} ocean cells' atoll landform (ring reefs with motu islets), counted with
 * the islands by the self-test. Every island slopes down into the surrounding sea floor (it is only ever raised
 * over the base height, never cut off), and beaches come from the shore shaping that runs after.
 */
public final class IslandField {
    public static final int SOCOTRA = 0, AZORES = 1, AEOLIAN = 2, ISLET = 3;
    public static final String[] NAMES = {"socotra", "azores", "aeolian", "islet"};

    /** Large-island grid spacing and rocky-islet grid spacing (blocks). */
    static final double BIG = 5000, SMALL = 700;
    /** Chance of a large island per grid cell (before the deep-water test), by climate band (polar..tropical). */
    static final double[] CHANCE = {0, 0, 0.75, 0.8, 0.7};
    /** Of the arid cells, the share that are Socotra (the rest Aeolian). */
    static final double SOCOTRA_SHARE = 0.5;
    /** Chance of a rocky islet per small cell whose site is in shallow water. */
    static final double ISLET_CHANCE = 0.35;

    /** One island: type, centre, radius at sea level, height over sea, crater/cone layout. */
    public record Island(int type, double x, double z, double r, double height, long salt, double[] cones) {}

    private static final Map<Long, IslandField> BY_SEED = new ConcurrentHashMap<>();

    /** The island field of a world, or null if no islands density function has run for that seed yet. */
    public static IslandField get(long seed) { return BY_SEED.get(seed); }

    /** The island field of a world: seed and the base height before islands (any context-free density function). */
    public static IslandField of(long seed, DensityFunction pre) {
        IslandField f = BY_SEED.get(seed);
        if (f != null) return f;
        if (BY_SEED.size() > 16) BY_SEED.clear();
        DensityFunction clean = pre.mapAll(x -> x);
        return BY_SEED.computeIfAbsent(seed, s -> new IslandField(s, clean));
    }

    final long seed;
    final DensityFunction pre;
    final CellLayout climate;
    private final Map<Long, Island[]> big = new ConcurrentHashMap<>(), small = new ConcurrentHashMap<>();
    private static final Island[] NONE = new Island[0];
    private final int socotraHigh, socotraCoast, azores, aeolian;

    private IslandField(long seed, DensityFunction pre) {
        this.seed = seed;
        this.pre = pre;
        this.climate = CellLayout.climateOnly(seed);
        socotraHigh = CellLayout.index("realterra:socotra_highlands");
        socotraCoast = CellLayout.index("realterra:socotra_coast");
        azores = CellLayout.index("realterra:azores_volcanic_islands");
        aeolian = CellLayout.index("realterra:aeolian_volcanic_islands");
    }

    // ---------------------------------------------------------------- placement
    private double preAt(double x, double z) {
        return pre.compute(new DensityFunction.SinglePointContext((int) Math.floor(x), 0, (int) Math.floor(z)));
    }

    static double rand(long seed, long a, long b, int ch) {
        long h = seed ^ a * 0x9E3779B97F4A7C15L ^ b * 0xC2B2AE3D27D4EB4FL ^ (long) ch * 0x165667B19E3779F9L;
        h = (h ^ (h >>> 33)) * 0xFF51AFD7ED558CCDL;
        h = (h ^ (h >>> 33)) * 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    /** Islands whose site is in large-grid cell (a, b) (a main island and its satellites). */
    Island[] bigCell(long a, long b) {
        long key = com.realterra.worldgen.density.archetype.Cells.mix((a << 32) ^ (b & 0xFFFFFFFFL));   // exact, well spread
        Island[] c = big.get(key);
        if (c != null) return c;
        if (big.size() > 8192) big.clear();
        c = makeBig(a, b);
        big.put(key, c);
        return c;
    }

    private Island[] makeBig(long a, long b) {
        double sx = (a + 0.5 + (rand(seed, a, b, 0) - 0.5) * 0.5) * BIG, sz = (b + 0.5 + (rand(seed, a, b, 1) - 0.5) * 0.5) * BIG;
        int band = climate.bandAt(sx, sz);
        if (rand(seed, a, b, 2) > CHANCE[band]) return NONE;
        int type = band == 2 ? AZORES : band == 3 && rand(seed, a, b, 3) < SOCOTRA_SHARE ? SOCOTRA : AEOLIAN;
        double u = rand(seed, a, b, 4);
        double r = switch (type) {
            case SOCOTRA -> 1000 + 1000 * u;
            case AZORES -> 400 + 850 * u;
            default -> 150 + 450 * u;
        };
        double sea = TerrainConstants.SEA_LEVEL;
        // open, deep water only: the site and a ring around the island's underwater foot
        if (preAt(sx, sz) > sea - (type == SOCOTRA ? 20 : 30)) return NONE;
        // a big island may stand on a shelf near other land, a small one needs open water around its whole foot
        double foot = type == SOCOTRA ? r * 1.1 + 100 : r * 1.3 + 250;
        for (int k = 0; k < 12; k++) {
            double ang = k * Math.PI / 6;
            if (preAt(sx + foot * Math.cos(ang), sz + foot * Math.sin(ang)) > sea - (type == SOCOTRA ? 4 : 10)) return NONE;
        }
        long salt = (long) (rand(seed, a, b, 5) * Long.MAX_VALUE);
        List<Island> out = new ArrayList<>();
        switch (type) {
            case SOCOTRA -> out.add(new Island(SOCOTRA, sx, sz, r, 70 + 60 * rand(seed, a, b, 6), salt, new double[0]));
            case AZORES -> {
                // one or two old cones on the shield, each {dx, dz, radius, height, crater radius}
                int n = rand(seed, a, b, 7) < 0.5 ? 1 : 2;
                double[] cones = new double[5 * n];
                for (int k = 0; k < n; k++) {
                    double ang = rand(seed, a, b, 10 + k) * 2 * Math.PI, d = n == 1 ? 0.15 * r : 0.38 * r;
                    double cr = r * (0.38 + 0.12 * rand(seed, a, b, 12 + k));
                    cones[5 * k] = d * Math.cos(ang); cones[5 * k + 1] = d * Math.sin(ang);
                    cones[5 * k + 2] = cr; cones[5 * k + 3] = 90 + 90 * rand(seed, a, b, 14 + k);
                    cones[5 * k + 4] = cr * (0.33 + 0.08 * rand(seed, a, b, 16 + k));
                }
                out.add(new Island(AZORES, sx, sz, r, 45 + 35 * rand(seed, a, b, 6), salt, cones));
            }
            default -> {
                out.add(new Island(AEOLIAN, sx, sz, r, r * (0.45 + 0.2 * rand(seed, a, b, 6)), salt, new double[0]));
                // a small group: up to 3 lesser cones nearby
                int n = (int) (rand(seed, a, b, 7) * 4);
                for (int k = 0; k < n; k++) {
                    double ang = rand(seed, a, b, 20 + k) * 2 * Math.PI, d = r * (1.8 + 1.6 * rand(seed, a, b, 24 + k));
                    double rr = r * (0.3 + 0.35 * rand(seed, a, b, 28 + k));
                    double px = sx + d * Math.cos(ang), pz = sz + d * Math.sin(ang);
                    if (preAt(px, pz) > sea - 20) continue;
                    out.add(new Island(AEOLIAN, px, pz, rr, rr * (0.45 + 0.2 * rand(seed, a, b, 32 + k)), salt + k + 1, new double[0]));
                }
            }
        }
        return out.toArray(NONE);
    }

    /** Rocky islet of small-grid cell (a, b), if any: in shallow water off a coast. */
    Island[] smallCell(long a, long b) {
        long key = com.realterra.worldgen.density.archetype.Cells.mix((a << 32) ^ (b & 0xFFFFFFFFL));   // exact, well spread
        Island[] c = small.get(key);
        if (c != null) return c;
        if (small.size() > 65536) small.clear();
        c = NONE;
        if (rand(seed, a, b, 40) < ISLET_CHANCE) {
            double sx = (a + 0.2 + 0.6 * rand(seed, a, b, 41)) * SMALL, sz = (b + 0.2 + 0.6 * rand(seed, a, b, 42)) * SMALL;
            double h = preAt(sx, sz), sea = TerrainConstants.SEA_LEVEL;
            if (h > sea - 26 && h < sea - 4) {
                double r = 5 + 35 * Math.pow(rand(seed, a, b, 43), 1.5);
                double top = Math.min(32, r * (0.7 + 0.9 * rand(seed, a, b, 44)) + 4);
                c = new Island[]{new Island(ISLET, sx, sz, r, top, (long) (rand(seed, a, b, 45) * Long.MAX_VALUE), new double[0])};
            }
        }
        small.put(key, c);
        return c;
    }

    /** Farthest distance from its site at which island s changes the height or biome (wobble at its largest). */
    static double reach(Island s) {
        return switch (s.type) {
            case AEOLIAN -> (s.r * 1.12 * 2.6 + 60) * 1.45 + 0.25 * s.r;   // G4: stretch (up to sqrt 2) and bays
            case AZORES -> (s.r * 1.18 * 2.2 + 80) * 1.45 + 0.25 * s.r;
            case SOCOTRA -> (s.r * 1.2 * 1.6 + 300) * 1.45 + 0.25 * s.r;
            default -> (s.r * 1.25 + 40) * 1.3 + 0.25 * s.r;
        };
    }

    /** Per-thread neighbourhood cache: the islands of the 3x3 big and small cells around the last queried cells. */
    private static final class Near {
        long a = Long.MIN_VALUE, b, c = Long.MIN_VALUE, d;
        Island[] big = NONE, small = NONE;
    }
    private final ThreadLocal<Near> nearCache = ThreadLocal.withInitial(Near::new);

    /** Every island whose influence may reach (x, z). */
    void near(double x, double z, List<Island> out) {
        Near n = nearCache.get();
        long a = (long) Math.floor(x / BIG), b = (long) Math.floor(z / BIG);
        if (a != n.a || b != n.b) {
            List<Island> t = new ArrayList<>();
            for (long i = a - 1; i <= a + 1; i++) for (long j = b - 1; j <= b + 1; j++) for (Island s : bigCell(i, j)) t.add(s);
            n.big = t.toArray(NONE); n.a = a; n.b = b;
        }
        long c = (long) Math.floor(x / SMALL), d = (long) Math.floor(z / SMALL);
        if (c != n.c || d != n.d) {
            List<Island> t = new ArrayList<>();
            for (long i = c - 1; i <= c + 1; i++) for (long j = d - 1; j <= d + 1; j++) for (Island s : smallCell(i, j)) t.add(s);
            n.small = t.toArray(NONE); n.c = c; n.d = d;
        }
        for (Island s : n.big) if (inReach(s, x, z)) out.add(s);
        for (Island s : n.small) if (inReach(s, x, z)) out.add(s);
    }

    private static boolean inReach(Island s, double x, double z) {
        double dx = x - s.x, dz = z - s.z, r = reach(s);
        return dx * dx + dz * dz <= r * r;
    }

    // ---------------------------------------------------------------- shape
    /** Value noise in -1..1 (smooth, seeded). */
    static double vnoise(long seed, double x, double z) {
        long xi = (long) Math.floor(x), zi = (long) Math.floor(z);
        double fx = x - xi, fz = z - zi;
        fx = fx * fx * (3 - 2 * fx); fz = fz * fz * (3 - 2 * fz);
        double v00 = rand(seed, xi, zi, 90), v10 = rand(seed, xi + 1, zi, 90), v01 = rand(seed, xi, zi + 1, 90), v11 = rand(seed, xi + 1, zi + 1, 90);
        return 2 * ((v00 + (v10 - v00) * fx) * (1 - fz) + (v01 + (v11 - v01) * fx) * fz) - 1;
    }

    /** Coastline radius factor in direction (dx, dz): an irregular, not circular, shore. */
    static double wobble(Island s, double dx, double dz, double amount) {
        double ang = Math.atan2(dz, dx);
        double cx = Math.cos(ang) * 2.2, cz = Math.sin(ang) * 2.2;   // a circle through the noise: seamless
        return 1 + amount * (0.7 * vnoise(s.salt, cx + 5, cz + 5) + 0.3 * vnoise(s.salt + 1, 2.3 * cx + 9, 2.3 * cz + 9));
    }

    static double smooth(double a, double b, double v) {
        double t = Math.max(0, Math.min(1, (v - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    /**
     * G4 §2: no two islands alike. Each island is stretched along its own axis (aspect 1..2) and its distance field
     * is bent by a 2D noise of about a third of its radius, which cuts bays and pushes out headlands; the coastline
     * wobble below then works on that, so shores are irregular at two scales.
     */
    static double[] warp(Island s, double x, double z) {
        double ang = rand(s.salt, 3, 3, 3) * Math.PI;
        double aspect = 1 + (s.type == ISLET ? 0.6 : 1.0) * rand(s.salt, 4, 4, 4);
        double ca = Math.cos(ang), sa = Math.sin(ang);
        double dx = x - s.x, dz = z - s.z;
        double u = (dx * ca + dz * sa) / Math.sqrt(aspect), v = (-dx * sa + dz * ca) * Math.sqrt(aspect);
        double sc = Math.max(40, 0.35 * s.r);
        double bend = 0.22 * s.r * (0.7 * vnoise(s.salt + 11, x / sc, z / sc) + 0.3 * vnoise(s.salt + 12, x / (0.4 * sc), z / (0.4 * sc)));
        double d = Math.sqrt(u * u + v * v);
        double k = d > 1e-6 ? Math.max(0, d + bend) / d : 1;
        return new double[]{u * k, v * k};
    }

    /** Height of island s at (x, z), relative to sea level (negative under water); -inf beyond its reach. */
    /** Socotra's upland field: the plateau stands where q > about 0.5 (escarpment 0.48-0.58); t = d / wobbled r. */
    static double socotraQ(Island s, double x, double z, double t) {
        double lobe = 0.55 * vnoise(s.salt + 3, x / (0.55 * s.r), z / (0.55 * s.r)) + 0.2 * vnoise(s.salt + 8, x / (0.2 * s.r), z / (0.2 * s.r));
        return 1.15 * (1 - t) + lobe;
    }

    static double shape(Island s, double x, double z) {
        double[] w = warp(s, x, z);
        double dx = w[0], dz = w[1], d = Math.sqrt(dx * dx + dz * dz);

        switch (s.type) {
            case AEOLIAN -> {
                double r = s.r * wobble(s, dx, dz, 0.12);
                if (d > r * 2.6 + 60) return Double.NEGATIVE_INFINITY;
                double t = d / r;
                // steep straight-sided cone (concave foot), then a steep rock slope under water. G4: the summit sits off
                // centre (a long gentle flank and a short steep one) and one sector has collapsed into a scarp-walled
                // scar down to the sea (Stromboli's Sciara del Fuoco), so no two cones look alike
                double ex = 0.22 * (rand(s.salt, 5, 5, 5) - 0.5) * 2, ez = 0.22 * (rand(s.salt, 6, 6, 6) - 0.5) * 2;
                double ux = dx / s.r - ex, uz = dz / s.r - ez;
                double tc = Math.min(1, Math.sqrt(ux * ux + uz * uz) / (1 + Math.hypot(ex, ez)));
                double q = Math.max(0, 1 - t);
                double tt = t * (1 - q) + tc * q;
                double v = t < 1 ? s.height * Math.pow(1 - tt, 1.25) : -(d - r) * 0.9;
                double scar = rand(s.salt, 7, 7, 7) * 2 * Math.PI, sw = 0.35 + 0.25 * rand(s.salt, 8, 8, 8);
                double sd = Math.abs(Math.IEEEremainder(Math.atan2(dz, dx) - scar, 2 * Math.PI));
                if (t < 1 && t > 0.2) v -= 0.35 * s.height * (1 - smooth(sw * 0.7, sw, sd)) * smooth(0.2, 0.45, t) * (1 - t * 0.6);
                // lava channel: a shallow trough down one flank
                double ang = Math.atan2(dz, dx), flank = rand(s.salt, 1, 1, 1) * 2 * Math.PI;
                double da = Math.abs(Math.IEEEremainder(ang - flank, 2 * Math.PI));
                if (t < 1 && t > 0.15) v -= 6 * (1 - smooth(0.0, 0.12, da)) * Math.sin(Math.PI * t);
                double cr = 0.14 * s.r;
                if (d < cr) {
                    double rim = s.height * Math.pow(1 - cr / r, 1.25);
                    v = Math.min(v, rim - 0.22 * s.height * (1 - (d / cr) * (d / cr)));
                }
                return v;
            }
            case AZORES -> {
                double r = s.r * wobble(s, dx, dz, 0.18);
                if (d > r * 2.2 + 80) return Double.NEGATIVE_INFINITY;
                double t = d / r;
                // broad shield with steep sea cliffs at its edge, deep valleys cut into it
                double v = t < 1 ? s.height * Math.pow(1 - t * t, 0.6) + 6 : 6 - (d - r) * 0.75;
                for (int k = 0; k + 4 < s.cones.length; k += 5) {
                    double cx = s.x + s.cones[k], cz = s.z + s.cones[k + 1], cr = s.cones[k + 2], ch = s.cones[k + 3], kr = s.cones[k + 4];
                    double e = Math.hypot(x - cx, z - cz);
                    if (e >= cr) continue;
                    double c = ch * Math.pow(1 - e / cr, 1.6);
                    if (e < kr) {
                        // wide crater: a flat floor well above the sea, where the river network finds a closed pit (a
                        // crater lake), steep rim
                        double rim = ch * Math.pow(1 - kr / cr, 1.6);
                        double floor = Math.max(rim - 0.55 * ch, 24);
                        c = Math.min(c, floor + (rim - floor) * smooth(0.65, 1.0, e / kr));
                    }
                    v = Math.max(v, s.height * Math.pow(Math.max(0, 1 - t * t), 0.6) + 6 + c);
                }
                if (t < 0.95) {
                    double val = Math.abs(vnoise(s.salt + 7, x / 90, z / 90));
                    v -= 22 * (1 - smooth(0.0, 0.25, val)) * smooth(0.15, 0.5, t) * (1 - smooth(0.8, 0.95, t));
                }
                return v;
            }
            case SOCOTRA -> {
                double r = s.r * wobble(s, dx, dz, 0.2);
                if (d > r * 1.6 + 300) return Double.NEGATIVE_INFINITY;
                double t = d / r;
                // limestone plateau, an escarpment down to a low coastal plain, then a gently shelving sea floor.
                // G4 §2: the plateau is not a ring concentric with the coast: its edge follows a noise field biased
                // towards the island's centre, so it is a lobed upland off to one side, with spurs and embayments,
                // and on some islands it reaches the sea as a cliff. Lower (rolling envelope, owner's list).
                double q = socotraQ(s, x, z, t);
                double rolling = 8 * vnoise(s.salt + 4, x / 180, z / 180) + 4 * vnoise(s.salt + 5, x / 60, z / 60);
                double plateau = 0.55 * s.height + rolling;
                double plain = 4 + 10 * smooth(0.0, 0.5, 1 - t) + 3 * vnoise(s.salt + 6, x / 70, z / 70);
                double v;
                if (t < 1) v = plain + (plateau - plain) * smooth(0.48, 0.58, q);
                else v = 2 - (d - r) * 0.35;
                return v;
            }
            default -> {
                // rocky islet or sea stack: steep sides, a rough top
                double r = s.r * wobble(s, dx, dz, 0.25);
                if (d > r + 40) return Double.NEGATIVE_INFINITY;
                double t = d / r;
                double v = t < 1 ? s.height * Math.pow(1 - Math.pow(t, 3), 0.5) + 2 * vnoise(s.salt, x / 6, z / 6) : -(d - r) * 1.2;
                return v;
            }
        }
    }

    // ---------------------------------------------------------------- queries
    private final ThreadLocal<List<Island>> scratch = ThreadLocal.withInitial(ArrayList::new);

    /** Base height with the islands: never lower than h. */
    public double height(double x, double z, double h) {
        List<Island> l = scratch.get();
        l.clear();
        near(x, z, l);
        if (l.isEmpty()) return h;
        double sea = TerrainConstants.SEA_LEVEL, out = h;
        for (Island s : l) {
            double v = shape(s, x, z);
            if (v != Double.NEGATIVE_INFINITY) out = Math.max(out, sea + v);
        }
        return out;
    }

    /** Island biome (CellLayout index) at (x, z), or -1: the islands' land and their first blocks of shallow water. */
    public int biome(double x, double z, double h) {
        if (h < TerrainConstants.SEA_LEVEL - 8) return -1;
        List<Island> l = scratch.get();
        l.clear();
        near(x, z, l);
        for (Island s : l) {
            if (s.type == ISLET) continue;
            // the same warped offsets as shape(), so the biomes follow the island's real outline (G4)
            double[] w = warp(s, x, z);
            double dx = w[0], dz = w[1], d = Math.sqrt(dx * dx + dz * dz);
            double reach = s.type == SOCOTRA ? 1.12 : 1.08;
            if (d > s.r * reach * wobble(s, dx, dz, s.type == SOCOTRA ? 0.2 : s.type == AZORES ? 0.18 : 0.12) + 24) continue;
            int b = switch (s.type) {
                // highlands on the plateau and its escarpment (shape(): the plateau's lobed edge), coast below
                case SOCOTRA -> socotraQ(s, x, z, d / (s.r * wobble(s, dx, dz, 0.2))) >= 0.49 ? socotraHigh : socotraCoast;
                case AZORES -> azores;
                default -> aeolian;
            };
            if (b >= 0) return b;
        }
        return -1;
    }

    /** Islands with sites within `radius` of (x, z) (for /locate and the self-test count). */
    public List<Island> within(double x, double z, double radius, boolean islets) {
        List<Island> out = new ArrayList<>();
        long a0 = (long) Math.floor((x - radius) / BIG), a1 = (long) Math.floor((x + radius) / BIG);
        long b0 = (long) Math.floor((z - radius) / BIG), b1 = (long) Math.floor((z + radius) / BIG);
        for (long i = a0; i <= a1; i++) for (long j = b0; j <= b1; j++) for (Island s : bigCell(i, j))
            if (Math.hypot(s.x - x, s.z - z) <= radius) out.add(s);
        if (islets) {
            long c0 = (long) Math.floor((x - radius) / SMALL), c1 = (long) Math.floor((x + radius) / SMALL);
            long d0 = (long) Math.floor((z - radius) / SMALL), d1 = (long) Math.floor((z + radius) / SMALL);
            for (long i = c0; i <= c1; i++) for (long j = d0; j <= d1; j++) for (Island s : smallCell(i, j))
                if (Math.hypot(s.x - x, s.z - z) <= radius) out.add(s);
        }
        return out;
    }

    /** /locate points for island biome `want` (CellLayout index): a point on each island with that biome. */
    public List<double[]> locateCandidates(double x, double z, double radius, java.util.function.IntPredicate want) {
        List<double[]> out = new ArrayList<>();
        for (Island s : within(x, z, radius, false)) {
            int[] bs = switch (s.type) {
                case SOCOTRA -> new int[]{socotraHigh, socotraCoast};
                case AZORES -> new int[]{azores};
                default -> new int[]{aeolian};
            };
            for (int b : bs) {
                if (b < 0 || !want.test(b)) continue;
                double off = b == socotraCoast ? 0.85 * s.r : 0;
                out.add(new double[]{s.x + off, s.z, Math.hypot(s.x + off - x, s.z - z)});
            }
        }
        return out;
    }
}
