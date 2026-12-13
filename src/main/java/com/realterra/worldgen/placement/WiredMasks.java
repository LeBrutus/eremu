package com.realterra.worldgen.placement;

import com.realterra.worldgen.density.CellMask;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Finds the seed-wired copy of a cell mask inside a world's noise router. Data files name the unwired density
 * function; its noises are only bound to the seed inside RandomState, which offers no public wiring hook.
 * Masks are matched by their biome list and fades.
 */
public final class WiredMasks {
    private WiredMasks() {}

    private static final Map<RandomState, Map<Object, CellMask>> CACHE = new WeakHashMap<>();

    /** B10: identity key (the unwired functions are the registry's own objects; equals would hash deep trees). */
    private record Id(Object o) {
        @Override public boolean equals(Object x) { return x instanceof Id i && i.o == o; }
        @Override public int hashCode() { return System.identityHashCode(o); }
    }
    private static final Map<Id, CellMask> FOUND = new ConcurrentHashMap<>();
    private static final Map<Id, Boolean> IS_OASIS = new ConcurrentHashMap<>();

    /** The cell mask inside an unwired (data file) function; cached per function, since features ask per chunk. */
    public static CellMask find(DensityFunction unwired) {
        return FOUND.computeIfAbsent(new Id(unwired), k -> findUncached(unwired));
    }

    private static CellMask findUncached(DensityFunction unwired) {
        CellMask[] m = new CellMask[1];
        unwired.mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> { if (f instanceof CellMask c) m[0] = c; return f; });
        if (m[0] == null) throw new IllegalArgumentException("not a realterra:cell_mask: " + unwired);
        return m[0];
    }

    private static final Map<RandomState, DensityFunction> OASES = new WeakHashMap<>();

    /**
     * A mask for a pool feature: a cell mask, or, when the data file names an oasis density function
     * ({@code realterra:oasis} with {@code mask_out}), the oasis mask of the world's wired oasis landform (the mask_out
     * twin itself is not part of the router). Returns a constant 0 when the router has no oasis.
     */
    public static DensityFunction poolMask(RandomState state, DensityFunction unwired) {
        boolean isOasis = IS_OASIS.computeIfAbsent(new Id(unwired), k -> {
            boolean[] oasis = new boolean[1];
            unwired.mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> {
                if (f instanceof com.realterra.worldgen.density.archetype.Landform l && l.kind() == com.realterra.worldgen.density.archetype.Landform.Kind.OASIS) oasis[0] = true;
                return f; });
            return oasis[0];
        });
        if (!isOasis) return wired(state, unwired);
        synchronized (OASES) {
            return OASES.computeIfAbsent(state, s -> {
                com.realterra.worldgen.density.archetype.Landform[] l = new com.realterra.worldgen.density.archetype.Landform[1];
                s.router().finalDensity().mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> {
                    if (f instanceof com.realterra.worldgen.density.archetype.Landform x && x.kind() == com.realterra.worldgen.density.archetype.Landform.Kind.OASIS && l[0] == null) l[0] = x;
                    return f; });
                if (l[0] == null) return DensityFunctions.zero();
                com.realterra.worldgen.density.archetype.Landform o = l[0];
                return new DensityFunction.SimpleFunction() {
                    @Override public double compute(FunctionContext c) { return o.oasisMask(c); }
                    @Override public double minValue() { return 0; }
                    @Override public double maxValue() { return 1; }
                    @Override public net.minecraft.util.KeyDispatchDataCodec<? extends DensityFunction> codec() { throw new UnsupportedOperationException(); }
                };
            });
        }
    }

    private static final Map<RandomState, com.realterra.worldgen.density.archetype.Landform[]> HILLS = new WeakHashMap<>();

    /** The wired rock hill landforms (realterra:rock_hills) of this world's noise router. */
    public static com.realterra.worldgen.density.archetype.Landform[] rockHills(RandomState state) {
        synchronized (HILLS) {
            return HILLS.computeIfAbsent(state, s -> {
                java.util.List<com.realterra.worldgen.density.archetype.Landform> l = new java.util.ArrayList<>();
                java.util.Set<Object> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
                s.router().finalDensity().mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> {
                    if (f instanceof com.realterra.worldgen.density.archetype.Landform x && x.kind() == com.realterra.worldgen.density.archetype.Landform.Kind.ROCK_HILLS && seen.add(x)) l.add(x);
                    return f; });
                return l.toArray(new com.realterra.worldgen.density.archetype.Landform[0]);
            });
        }
    }

    private static final Map<RandomState, com.realterra.worldgen.density.archetype.Landform[]> TERRACES = new WeakHashMap<>();

    /** G3: the wired contour terrace landforms (realterra:contour_terraces) of this world's noise router. */
    public static com.realterra.worldgen.density.archetype.Landform[] terraces(RandomState state) {
        synchronized (TERRACES) {
            return TERRACES.computeIfAbsent(state, s -> {
                java.util.List<com.realterra.worldgen.density.archetype.Landform> l = new java.util.ArrayList<>();
                java.util.Set<Object> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
                s.router().finalDensity().mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> {
                    if (f instanceof com.realterra.worldgen.density.archetype.Landform x && x.kind() == com.realterra.worldgen.density.archetype.Landform.Kind.CONTOUR_TERRACES && seen.add(x)) l.add(x);
                    return f; });
                return l.toArray(new com.realterra.worldgen.density.archetype.Landform[0]);
            });
        }
    }

    private static final Map<RandomState, com.realterra.worldgen.density.archetype.Landform[]> LAVAKA = new WeakHashMap<>();

    /** G3: the wired lavaka landforms (realterra:lavaka) of this world's noise router. */
    public static com.realterra.worldgen.density.archetype.Landform[] lavaka(RandomState state) {
        synchronized (LAVAKA) {
            return LAVAKA.computeIfAbsent(state, s -> {
                java.util.List<com.realterra.worldgen.density.archetype.Landform> l = new java.util.ArrayList<>();
                java.util.Set<Object> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
                s.router().finalDensity().mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> {
                    if (f instanceof com.realterra.worldgen.density.archetype.Landform x && x.kind() == com.realterra.worldgen.density.archetype.Landform.Kind.LAVAKA && seen.add(x)) l.add(x);
                    return f; });
                return l.toArray(new com.realterra.worldgen.density.archetype.Landform[0]);
            });
        }
    }

    private static final Map<RandomState, com.realterra.worldgen.density.Landmarks[]> LANDMARKS = new WeakHashMap<>();

    /** B13: the landmarks function(s) of this world's noise router. */
    public static com.realterra.worldgen.density.Landmarks[] landmarks(RandomState state) {
        synchronized (LANDMARKS) {
            return LANDMARKS.computeIfAbsent(state, s -> {
                java.util.List<com.realterra.worldgen.density.Landmarks> l = new java.util.ArrayList<>();
                java.util.Set<Object> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
                s.router().finalDensity().mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> {
                    if (f instanceof com.realterra.worldgen.density.Landmarks x && seen.add(x)) l.add(x);
                    return f; });
                return l.toArray(new com.realterra.worldgen.density.Landmarks[0]);
            });
        }
    }

    private static final Map<RandomState, DensityFunction> HEIGHT = new WeakHashMap<>();

    /** The seed-wired terrain height (2D, before 3D detail and caves) of this world's noise router. */
    public static DensityFunction height(RandomState state) {
        DensityFunction h = heightOrNull(state);
        if (h == null) throw new IllegalStateException("terrain height not found in noise router");
        return h;
    }

    private static final Map<RandomState, com.realterra.worldgen.density.Solid3D[]> SOLIDS = new WeakHashMap<>();
    private record LastSolids(RandomState state, com.realterra.worldgen.density.Solid3D[] solids) {}
    private static volatile LastSolids lastSolids;

    /** B10: the wired 3D landforms (pillars, fins) of this world's router; B16: and the 3D landmarks. */
    public static com.realterra.worldgen.density.Solid3D[] solids3d(RandomState state) {
        LastSolids l = lastSolids;
        if (l != null && l.state == state) return l.solids;
        com.realterra.worldgen.density.Solid3D[] r;
        synchronized (SOLIDS) {
            r = SOLIDS.computeIfAbsent(state, s -> {
                java.util.List<com.realterra.worldgen.density.Solid3D> out = new java.util.ArrayList<>();
                java.util.Set<Object> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
                s.router().finalDensity().mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> {
                    if (f instanceof com.realterra.worldgen.density.archetype.Landform x && x.kind().is3d() && seen.add(x)) out.add(x);
                    if (f instanceof com.realterra.worldgen.density.LandmarkSolids x && seen.add(x)) out.add(x);
                    return f; });
                return out.toArray(new com.realterra.worldgen.density.Solid3D[0]);
            });
        }
        lastSolids = new LastSolids(state, r);
        return r;
    }

    /**
     * B10: an upper bound of the generated ground at a column: the 2D height and the tops of 3D landforms (pillars,
     * fins), each taken as the max over the 4 corners of the noise cell holding the column (the density is
     * interpolated between them). NaN for a router that is not RealTerra's.
     */
    public static double groundTop(RandomState state, int x, int z, int cellW) {
        DensityFunction h = heightOrNull(state);
        if (h == null) return Double.NaN;
        var solids = solids3d(state);
        int x0 = Math.floorDiv(x, cellW) * cellW, z0 = Math.floorDiv(z, cellW) * cellW;
        double top = Double.NEGATIVE_INFINITY;
        for (int i = 0; i <= 1; i++) for (int j = 0; j <= 1; j++) {
            int cx = x0 + i * cellW, cz = z0 + j * cellW;
            top = Math.max(top, h.compute(new DensityFunction.SinglePointContext(cx, 0, cz)));
            for (var s : solids) top = Math.max(top, s.topBound(cx, cz));
        }
        return top;
    }

    private record Last(RandomState state, DensityFunction height) {}
    private static volatile Last last;
    private static final DensityFunction NONE = net.minecraft.world.level.levelgen.DensityFunctions.zero();

    /**
     * B10: the wired height, or null for a router that is not RealTerra's (other dimensions, vanilla presets). The last
     * answer is kept in a volatile field, so the hot path (surface rules, height queries on many threads) takes no lock.
     */
    public static DensityFunction heightOrNull(RandomState state) {
        Last l = last;
        if (l != null && l.state == state) return l.height == NONE ? null : l.height;
        DensityFunction h;
        synchronized (HEIGHT) {
            h = HEIGHT.computeIfAbsent(state, s -> {
                try { return com.realterra.debug.WorldMaps.findHeight(s.router()); }
                catch (IllegalStateException e) { return NONE; }
            });
        }
        last = new Last(state, h);
        if (h != NONE) lastReal = h;
        return h == NONE ? null : h;
    }

    private static volatile DensityFunction lastReal;

    /**
     * G4a: the wired height of the last RealTerra world asked for (its column caches are the ones the noise fill
     * warms), for callers that hold only a climate sampler. Null before any. Only meaningful with one world loaded.
     */
    public static DensityFunction lastHeight() { return lastReal; }

    public static CellMask wired(RandomState state, DensityFunction unwired) {
        Object key = find(unwired).key();
        Map<Object, CellMask> byState;
        synchronized (CACHE) {
            byState = CACHE.computeIfAbsent(state, s -> {
                Map<Object, CellMask> all = new ConcurrentHashMap<>();
                s.router().finalDensity().mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> { if (f instanceof CellMask c) all.putIfAbsent(c.key(), c); return f; });
                return all;
            });
        }
        CellMask c = byState.get(key);
        if (c == null) throw new IllegalStateException("cell mask is not part of this world's noise router");
        return c;
    }

    private static final Map<RandomState, Object> RIVERS = new WeakHashMap<>();

    /** The river network of this world's noise router, or null if the router has no realterra:river_carve. */
    public static com.realterra.worldgen.water.RiverNetwork rivers(RandomState state) {
        Object n;
        synchronized (RIVERS) {
            n = RIVERS.computeIfAbsent(state, s -> {
                com.realterra.worldgen.water.RiverCarve[] c = new com.realterra.worldgen.water.RiverCarve[1];
                s.router().finalDensity().mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> {
                    if (f instanceof com.realterra.worldgen.water.RiverCarve r && c[0] == null) c[0] = r; return f; });
                com.realterra.worldgen.water.RiverNetwork net = c[0] == null ? null : c[0].network();
                return net == null ? Boolean.FALSE : net;
            });
        }
        return n instanceof com.realterra.worldgen.water.RiverNetwork r ? r : null;
    }

    private static final Map<RandomState, Object> EROSION = new WeakHashMap<>();

    /** The seed-wired erosion filter of this world's noise router (spec A4.6), or null if it has none. */
    public static com.realterra.worldgen.density.ErosionFilter erosion(RandomState state) {
        Object n;
        synchronized (EROSION) {
            n = EROSION.computeIfAbsent(state, s -> {
                com.realterra.worldgen.density.ErosionFilter[] c = new com.realterra.worldgen.density.ErosionFilter[1];
                s.router().finalDensity().mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> {
                    if (f instanceof com.realterra.worldgen.density.ErosionFilter r && c[0] == null) c[0] = r; return f; });
                return c[0] == null ? Boolean.FALSE : c[0];
            });
        }
        return n instanceof com.realterra.worldgen.density.ErosionFilter r ? r : null;
    }
}
