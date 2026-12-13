package com.realterra.worldgen.density;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.worldgen.TerrainConstants;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * {@code realterra:shore_shelf}: a beach along every coast. Within {@code reach} blocks of open sea ({@code sea}, the
 * cheap base height, below sea level; landforms are faded out at the coast, so its coastline is the final one) the land is held down to a flat strip 1 block above the sea, {@code min_width} to
 * {@code max_width} blocks wide (varying along the coast), rising behind it at {@code rise} blocks per block. The hold
 * fades out towards {@code reach}, so the land behind keeps its shape. {@code mask} (0..1) switches it off where
 * cliffs meet the sea on purpose (fjords, karst bays, ice shelf). 2D; cache in JSON.
 */
public record ShoreShelf(DensityFunction input, DensityFunction sea, DensityFunction mask, int minWidth, int maxWidth, int reach, double rise)
        implements DensityFunction {

    public static final MapCodec<ShoreShelf> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("input").forGetter(ShoreShelf::input),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("sea").forGetter(ShoreShelf::sea),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("mask").forGetter(ShoreShelf::mask),
            Codec.INT.optionalFieldOf("min_width", 4).forGetter(ShoreShelf::minWidth),
            Codec.INT.optionalFieldOf("max_width", 12).forGetter(ShoreShelf::maxWidth),
            Codec.INT.optionalFieldOf("reach", 28).forGetter(ShoreShelf::reach),
            Codec.DOUBLE.optionalFieldOf("rise", 0.45).forGetter(ShoreShelf::rise)
    ).apply(i, ShoreShelf::new));
    public static final KeyDispatchDataCodec<ShoreShelf> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    @Override
    public double compute(FunctionContext ctx) {
        double h = input.compute(ctx);
        double sea = TerrainConstants.SEA_LEVEL;
        if (h < sea) return h;
        // open sea within reach is impossible if the base terrain here is high (base coasts rise slower than this)
        if (this.sea.compute(ctx) > sea + 90) return h;
        int x = ctx.blockX(), z = ctx.blockZ();
        // no low base anywhere within reach (coarse: the lowest base on a 32-block lattice over the 64-block cells
        // around, with a margin for dips between lattice points; the base is the smooth continental height): no sea
        // to find (G4a speed)
        if (nearMin(x >> 6, z >> 6) >= sea + 10) return h;
        // distance to the nearest open sea, in 3-block rings
        int d = -1;
        for (int r = 3; r <= reach && d < 0; r += 3) {
            for (int[] v : DIRS) {
                int s = v[0] != 0 && v[1] != 0 ? (int) Math.round(r * 0.7071) : r;
                int px = x + v[0] * s, pz = z + v[1] * s;
                // open sea by the cheap base height, confirmed on the shaped terrain (a dune field or a raised
                // landform on a low base is land, not sea)
                // (G4a: both on the 4-block lattice, where the noise fill evaluates the height chain anyway: exact ring
                // points made the base height dense around every coast, and G4a has three times the coastline)
                if (base(px, pz) < sea - 1 && shaped(px, pz) < sea - 1) { d = r; break; }
            }
        }
        if (d < 0) return h;
        double m = mask.compute(ctx);
        if (m >= 1) return h;
        double t = hash01(x >> 3, z >> 3) * 0.35 + 0.65 * smoothNoise(x, z);
        double width = minWidth + (maxWidth - minWidth) * t;
        double allowed = sea + 1 + Math.max(0, d - width) * rise;
        if (h <= allowed) return h;
        // full hold over the inner part of the reach, then back to the land's own shape
        double fade = 1 - smooth((d - 0.55 * reach) / (0.45 * reach));
        double w = fade * (1 - m);
        return h - (h - allowed) * w;
    }

    /** Lowest base height on the 32-block lattice over the 3 x 3 cells of 64 blocks around cell (cx, cz) (cached). */
    private double nearMin(int cx, int cz) {
        Coarse c = COARSE.get();
        if (c.owner != this.sea) { java.util.Arrays.fill(c.nKey, Long.MIN_VALUE); java.util.Arrays.fill(c.cKey, Long.MIN_VALUE); c.owner = this.sea; }
        long k = ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
        int i = (int) (com.realterra.worldgen.density.archetype.Cells.mix(k) >>> 55);
        if (c.nKey[i] == k) return c.nVal[i];
        double m = Double.POSITIVE_INFINITY;
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) m = Math.min(m, cellMin(c, cx + a, cz + b));
        c.nKey[i] = k; c.nVal[i] = m;
        return m;
    }

    private double cellMin(Coarse c, int cx, int cz) {
        long k = ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
        int i = (int) (com.realterra.worldgen.density.archetype.Cells.mix(k) >>> 54);
        if (c.cKey[i] == k) return c.cVal[i];
        double m = Double.POSITIVE_INFINITY;
        for (int a = 0; a <= 64; a += 32) for (int b = 0; b <= 64; b += 32)
            m = Math.min(m, this.sea.compute(new SinglePointContext((cx << 6) + a, 0, (cz << 6) + b)));
        c.cKey[i] = k; c.cVal[i] = m;
        return m;
    }

    private static final class Coarse {
        final long[] nKey = new long[512]; final double[] nVal = new double[512];
        final long[] cKey = new long[1024]; final double[] cVal = new double[1024];
        Object owner;
    }
    private static final ThreadLocal<Coarse> COARSE = ThreadLocal.withInitial(Coarse::new);

    /** Base height at the 4-block lattice point nearest to (x, z). */
    private double base(int x, int z) {
        return this.sea.compute(new SinglePointContext((x + 2) & ~3, 0, (z + 2) & ~3));
    }

    /** Shaped terrain height on a 4-block lattice, cached per thread (ring samples of nearby columns repeat). */
    private double shaped(int x, int z) {
        int qx = x >> 2, qz = z >> 2;
        long key = ((long) qx << 32) ^ (qz & 0xFFFFFFFFL);
        Lattice c = LATTICE.get();
        int i = (int) ((key * 0x9E3779B97F4A7C15L) >>> 52);
        if (c.owner[i] == this && c.keys[i] == key) return c.vals[i];
        double v = input.compute(new SinglePointContext(qx << 2, 0, qz << 2));
        c.owner[i] = this; c.keys[i] = key; c.vals[i] = v;
        return v;
    }

    private static final class Lattice {
        final Object[] owner = new Object[4096];
        final long[] keys = new long[4096];
        final double[] vals = new double[4096];
    }
    private static final ThreadLocal<Lattice> LATTICE = ThreadLocal.withInitial(Lattice::new);

    private static double smooth(double t) { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); }

    private static double hash01(long a, long b) {
        long h = a * 0x9E3779B97F4A7C15L ^ b * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29;
        return (h >>> 11) * 0x1.0p-53;
    }

    /** Value noise with a 64-block wavelength: the beach widens and narrows along the coast. */
    private static double smoothNoise(int x, int z) {
        double fx = x / 64.0, fz = z / 64.0;
        long ix = (long) Math.floor(fx), iz = (long) Math.floor(fz);
        double tx = fx - ix, tz = fz - iz;
        tx = tx * tx * (3 - 2 * tx); tz = tz * tz * (3 - 2 * tz);
        double a = hash01(ix, iz + 7777), b = hash01(ix + 1, iz + 7777), c = hash01(ix, iz + 7778), e = hash01(ix + 1, iz + 7778);
        return a + (b - a) * tx + (c - a) * tz + (a - b - c + e) * tx * tz;
    }

    @Override public void fillArray(double[] ds, ContextProvider p) { p.fillAllDirectly(ds, this); }
    @Override public DensityFunction mapAll(Visitor v) {
        return v.apply(new ShoreShelf(input.mapAll(v), sea.mapAll(v), mask.mapAll(v), minWidth, maxWidth, reach, rise));
    }
    @Override public double minValue() { return input.minValue(); }
    @Override public double maxValue() { return input.maxValue(); }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
