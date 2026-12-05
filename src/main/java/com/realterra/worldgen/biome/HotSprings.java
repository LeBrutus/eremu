package com.realterra.worldgen.biome;

/**
 * Where the Rocky Mountain Geyser Basin's hot spring pools are. Pure position hash (no world seed: the biome source
 * has none), so the biome source, which marks each pool as the {@code rocky_mountain_hot_spring} sub-biome, and the
 * feature that builds the pool always agree. Pools only form where the climate puts the geyser basin.
 */
public final class HotSprings {
    private HotSprings() {}

    public static final int CELL = 120, MIN_RADIUS = 4, MAX_RADIUS = 20, BIOME_MARGIN = 4;
    public static final double CHANCE = 0.6, GEYSER_CHANCE = 0.4;

    public record Spring(int x, int z, int radius, boolean geyser, long hash) {
        /** Radius of the sub-biome around the pool: 16 blocks, or the pool and a margin if larger. */
        public int biomeRadius() { return Math.max(16, radius + BIOME_MARGIN); }
    }

    static long mix(long a, long b) {
        long h = a * 0x9E3779B97F4A7C15L ^ b * 0xC2B2AE3D27D4EB4FL ^ 0x5DEECE66DL;
        h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29; h *= 0x94D049BB133111EBL; h ^= h >>> 32;
        return h;
    }

    static double unit(long h, int k) { return ((mix(h, k) >>> 11) & ((1L << 53) - 1)) / (double) (1L << 53); }

    /** The spring of cell (i, j), or null if the cell has none. */
    public static Spring inCell(int i, int j) {
        long h = mix(i, j);
        if (unit(h, 0) > CHANCE) return null;
        int pad = MAX_RADIUS + 4;
        int x = i * CELL + pad + (int) (unit(h, 1) * (CELL - 2 * pad)), z = j * CELL + pad + (int) (unit(h, 2) * (CELL - 2 * pad));
        int r = MIN_RADIUS + (int) (Math.pow(unit(h, 3), 1.5) * (MAX_RADIUS - MIN_RADIUS + 1));
        return new Spring(x, z, r, unit(h, 4) < GEYSER_CHANCE, h);
    }

    /** The spring whose sub-biome covers block (x, z), or null. */
    public static Spring covering(int x, int z) {
        Spring s = inCell(Math.floorDiv(x, CELL), Math.floorDiv(z, CELL));
        if (s == null) return null;
        long dx = x - s.x, dz = z - s.z, br = s.biomeRadius();
        return dx * dx + dz * dz <= br * br ? s : null;
    }
}
