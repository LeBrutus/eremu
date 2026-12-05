package com.realterra.worldgen.biome;

/**
 * Where small pool sub-biomes are: the Rocky Mountain Geyser Basin's hot springs ({@link #HOT}) and the Gulf of Mexico's
 * brine pools ({@link #BRINE}). Pure position hash (no world seed: the biome source has none), so the biome source,
 * which marks each pool as its sub-biome, and the feature that builds the pool always agree. Pools only form where
 * the climate puts the host biome.
 */
public final class HotSprings {

    public static final HotSprings HOT = new HotSprings("hot_springs", 120, 4, 20, 4, 16, 0.6, 0.4, 0);
    /** Brine pools: wider, fewer; "special" marks a pool with a cave-like overhanging rim. */
    public static final HotSprings BRINE = new HotSprings("brine_pools", 160, 7, 26, 3, 12, 0.55, 0.5, 0x5A17L);

    // backwards-compatible constants of the hot spring set
    public static final int CELL = HOT.cell, MIN_RADIUS = HOT.minRadius, MAX_RADIUS = HOT.maxRadius;

    public final String name;
    public final int cell, minRadius, maxRadius, margin, minBiomeRadius;
    public final double chance, specialChance;
    final long salt;

    private HotSprings(String name, int cell, int minRadius, int maxRadius, int margin, int minBiomeRadius, double chance, double specialChance, long salt) {
        this.name = name; this.cell = cell; this.minRadius = minRadius; this.maxRadius = maxRadius; this.margin = margin;
        this.minBiomeRadius = minBiomeRadius; this.chance = chance; this.specialChance = specialChance; this.salt = salt;
    }

    public static HotSprings byName(String n) {
        return n.equals(BRINE.name) ? BRINE : HOT;
    }

    /** One pool. {@code geyser} is the special flag: a geyser vent for hot springs, an overhanging rim for brine pools. */
    public record Spring(int x, int z, int radius, boolean geyser, long hash, int biomeRadius) {
        public int biomeRadius() { return biomeRadius; }
    }

    static long mix(long a, long b) {
        long h = a * 0x9E3779B97F4A7C15L ^ b * 0xC2B2AE3D27D4EB4FL ^ 0x5DEECE66DL;
        h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29; h *= 0x94D049BB133111EBL; h ^= h >>> 32;
        return h;
    }

    static double unit(long h, int k) { return ((mix(h, k) >>> 11) & ((1L << 53) - 1)) / (double) (1L << 53); }

    /** The pool of cell (i, j), or null if the cell has none. */
    public Spring poolInCell(int i, int j) {
        long h = mix(i, j) ^ salt * 0x2545F4914F6CDD1DL;
        if (unit(h, 0) > chance) return null;
        int pad = maxRadius + 4;
        int x = i * cell + pad + (int) (unit(h, 1) * (cell - 2 * pad)), z = j * cell + pad + (int) (unit(h, 2) * (cell - 2 * pad));
        int r = minRadius + (int) (Math.pow(unit(h, 3), 1.5) * (maxRadius - minRadius + 1));
        return new Spring(x, z, r, unit(h, 4) < specialChance, h, Math.max(minBiomeRadius, r + margin));
    }

    /** The pool whose sub-biome covers block (x, z), or null. */
    public Spring poolCovering(int x, int z) {
        Spring s = poolInCell(Math.floorDiv(x, cell), Math.floorDiv(z, cell));
        if (s == null) return null;
        long dx = x - s.x, dz = z - s.z, br = s.biomeRadius();
        return dx * dx + dz * dz <= br * br ? s : null;
    }

    public static Spring inCell(int i, int j) { return HOT.poolInCell(i, j); }
    public static Spring covering(int x, int z) { return HOT.poolCovering(x, z); }
}
