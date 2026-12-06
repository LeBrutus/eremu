package com.realterra.worldgen.placement;

import com.realterra.worldgen.density.CellMask;
import net.minecraft.world.level.levelgen.DensityFunction;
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

    public static CellMask find(DensityFunction unwired) {
        CellMask[] m = new CellMask[1];
        unwired.mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> { if (f instanceof CellMask c) m[0] = c; return f; });
        if (m[0] == null) throw new IllegalArgumentException("not a realterra:cell_mask: " + unwired);
        return m[0];
    }

    private static final Map<RandomState, DensityFunction> HEIGHT = new WeakHashMap<>();

    /** The seed-wired terrain height (2D, before 3D detail and caves) of this world's noise router. */
    public static DensityFunction height(RandomState state) {
        synchronized (HEIGHT) {
            return HEIGHT.computeIfAbsent(state, s -> com.realterra.debug.WorldMaps.findHeight(s.router()));
        }
    }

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
}
