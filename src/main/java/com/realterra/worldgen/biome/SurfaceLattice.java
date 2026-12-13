package com.realterra.worldgen.biome;

import com.realterra.worldgen.density.archetype.Cells;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.concurrent.ConcurrentHashMap;

/**
 * G4a (performance): the final terrain height for biome decisions (cave biomes, depth layers, drowned and shallow
 * rules), read from an 8-block lattice of the router's depth shared by every thread, instead of the whole height chain
 * per column (outside the noise fill none of the chain's per-chunk caches apply, and the real benchmark lost a fifth
 * of its speed to it). Callers that need the exact height near a threshold ask {@link #exact}.
 */
public final class SurfaceLattice {
    private SurfaceLattice() {}

    static final int STEP = 8, MAX = 1 << 21;

    private record Key(Object world, long point) {}
    /** Lattice heights by point, shared by all threads (single points: sparse callers such as structure checks and
     *  Streams Reflowing must not pay for whole tiles they never use). Dropped when large. */
    private static final ConcurrentHashMap<Key, Double> POINTS = new ConcurrentHashMap<>();

    /** The four lattice heights around (x, z), lowest and highest. */
    public record Range(double lo, double hi) {}

    private static final class Front { final long[] key = new long[256]; final double[] h = new double[256]; Object owner; }
    private static final ThreadLocal<Front> FRONT = ThreadLocal.withInitial(Front::new);

    private static double point(Object world, DensityFunction d, int ix, int iz) {
        long p = Cells.mix(((long) ix << 32) ^ (iz & 0xFFFFFFFFL));
        Front f = FRONT.get();
        if (f.owner != world) { java.util.Arrays.fill(f.key, Long.MIN_VALUE); f.owner = world; }
        int i = (int) (p >>> 56);
        if (f.key[i] == p) return f.h[i];
        Key k = new Key(world, p);
        Double v = POINTS.get(k);
        double h;
        if (v != null) h = v;
        else {
            if (POINTS.size() > MAX) POINTS.clear();
            h = height(d, ix * STEP, iz * STEP);
            POINTS.putIfAbsent(k, h);
        }
        f.key[i] = p; f.h[i] = h;
        return h;
    }

    private static double height(DensityFunction d, int x, int z) {
        // the world's wired height where there is one world (the per-chunk sampler's depth is a separate wiring whose
        // column caches start cold: every lattice point cost the whole chain); else the sampler's depth at y 0
        DensityFunction w = CellLayout.last() != null ? com.realterra.worldgen.placement.WiredMasks.lastHeight() : null;
        if (w != null) return w.compute(new DensityFunction.SinglePointContext(x, 0, z));
        return 128.0 * d.compute(new DensityFunction.SinglePointContext(x, 0, z));
    }

    /** Lowest and highest lattice height of the lattice square holding (x, z). {@code world} identifies the seed. */
    public static Range range(Object world, int x, int z, Climate.Sampler sampler) {
        DensityFunction d = sampler.depth();
        int ix = Math.floorDiv(x, STEP), iz = Math.floorDiv(z, STEP);
        double a = point(world, d, ix, iz), b = point(world, d, ix + 1, iz), c = point(world, d, ix, iz + 1), e = point(world, d, ix + 1, iz + 1);
        return new Range(Math.min(Math.min(a, b), Math.min(c, e)), Math.max(Math.max(a, b), Math.max(c, e)));
    }

    private static final class Exact { final long[] key = new long[64]; final double[] h = new double[64]; Object owner; }
    private static final ThreadLocal<Exact> EXACT = ThreadLocal.withInitial(Exact::new);

    /** The exact final height at a column (per-thread cache: callers ask a column for many y). */
    public static double exact(Object world, int x, int z, Climate.Sampler sampler) {
        Exact s = EXACT.get();
        if (s.owner != world) { java.util.Arrays.fill(s.key, Long.MIN_VALUE); s.owner = world; }
        long k = ((long) x << 32) ^ (z & 0xFFFFFFFFL);
        int i = (int) (Cells.mix(k) >>> 58);
        if (s.key[i] == k) return s.h[i];
        double h = height(sampler.depth(), x, z);
        s.key[i] = k; s.h[i] = h;
        return h;
    }

    /** Corner spread (blocks) above which the lattice is not trusted: cliffs, gorges, steep coasts. */
    public static final double SPREAD = 12.0;

    /** The final height for deep tests (cave biomes, depth layers): the lattice low where it is smooth, else exact. */
    public static double surface(Object world, int x, int z, Climate.Sampler sampler) {
        Range r = range(world, x, z, sampler);
        return r.hi - r.lo <= SPREAD ? r.lo : exact(world, x, z, sampler);
    }

    /** Whether the final height at (x, z) is at least {@code level}: from the lattice when all four agree. */
    public static boolean atLeast(Object world, int x, int z, double level, Climate.Sampler sampler) {
        Range r = range(world, x, z, sampler);
        if (r.lo >= level) return true;
        if (r.hi < level) return false;
        return exact(world, x, z, sampler) >= level;
    }
}
