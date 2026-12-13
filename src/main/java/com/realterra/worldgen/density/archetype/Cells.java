package com.realterra.worldgen.density.archetype;

/** Jittered-grid Voronoi (Worley) helper with a seed, for pillars, domes, volcanoes and atolls. */
public final class Cells {
    private Cells() {}

    public static long hash(long seed, long a, long b) {
        long h = seed ^ (a * 0x9E3779B97F4A7C15L) ^ (b * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29; h *= 0x94D049BB133111EBL; h ^= h >>> 32;
        return h;
    }

    /** Uniform 0..1 from a hash and a channel. */
    public static double rand(long seed, long a, long b, int channel) {
        return (hash(seed + channel * 0x632BE59BD9B4E019L, a, b) >>> 11) * 0x1.0p-53;
    }

    /** Result of a cell lookup: nearest and second-nearest distance, nearest cell centre and id. */
    public static final class Hit {
        public double f1 = Double.MAX_VALUE, f2 = Double.MAX_VALUE, cx, cz;
        public long ix, iz;
    }

    /** Nearest feature points on a grid of `size` blocks, jitter 0..1 of the cell. */
    public static Hit nearest(long seed, double x, double z, double size, double jitter, Hit out) {
        out.f1 = out.f2 = Double.MAX_VALUE;
        long gx = (long) Math.floor(x / size), gz = (long) Math.floor(z / size);
        for (long a = gx - 1; a <= gx + 1; a++) for (long b = gz - 1; b <= gz + 1; b++) {
            double px = (a + 0.5 + (rand(seed, a, b, 0) - 0.5) * jitter) * size;
            double pz = (b + 0.5 + (rand(seed, a, b, 1) - 0.5) * jitter) * size;
            double d = Math.sqrt((px - x) * (px - x) + (pz - z) * (pz - z));
            if (d < out.f1) { out.f2 = out.f1; out.f1 = d; out.cx = px; out.cz = pz; out.ix = a; out.iz = b; }
            else if (d < out.f2) out.f2 = d;
        }
        return out;
    }

    /** Seed derived from a world-seeded noise (density functions do not see the world seed directly). */
    public static long seedFrom(net.minecraft.world.level.levelgen.DensityFunction.NoiseHolder n, int salt) {
        // cached per noise instance and salt: a Perlin sample on every call cost about 9% of chunk generation
        Object noise = n.noise();
        Seed[] slots = SEEDS;
        int i = salt & (slots.length - 1);
        Seed c = slots[i];
        if (c != null && c.noise == noise && c.salt == salt) return c.seed;
        long v = Double.doubleToLongBits(n.getValue(1234.567 + salt * 17.1, 7.89, 345.678 - salt)) * 0x9E3779B97F4A7C15L + salt;
        if (noise != null) slots[i] = new Seed(noise, salt, v);
        return v;
    }

    private record Seed(Object noise, int salt, long seed) {}
    private static final Seed[] SEEDS = new Seed[64];

    /** A bijective 64-bit mixer (murmur3 fmix64): exact keys whose Long hash codes spread well. */
    public static long mix(long k) {
        k ^= k >>> 33; k *= 0xff51afd7ed558ccdL; k ^= k >>> 33; k *= 0xc4ceb9fe1a85ec53L; k ^= k >>> 33;
        return k;
    }
}
