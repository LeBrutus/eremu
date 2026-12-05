package com.realterra.worldgen.placement;

import com.realterra.worldgen.density.ClimateMask;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Finds the seed-wired copy of a climate mask inside a world's noise router. Data files name the unwired density
 * function; its noises are only bound to the seed inside RandomState, which offers no public wiring hook.
 * Masks are matched by their slot list.
 */
public final class WiredMasks {
    private WiredMasks() {}

    private static final Map<RandomState, Map<List<ClimateMask.Slot>, ClimateMask>> CACHE = new WeakHashMap<>();

    public static ClimateMask find(DensityFunction unwired) {
        ClimateMask[] m = new ClimateMask[1];
        unwired.mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> { if (f instanceof ClimateMask c) m[0] = c; return f; });
        if (m[0] == null) throw new IllegalArgumentException("not a realterra:climate_mask: " + unwired);
        return m[0];
    }

    private static final Map<RandomState, DensityFunction> HEIGHT = new WeakHashMap<>();

    /** The seed-wired terrain height (2D, before 3D detail and caves) of this world's noise router. */
    public static DensityFunction height(RandomState state) {
        synchronized (HEIGHT) {
            return HEIGHT.computeIfAbsent(state, s -> com.realterra.debug.WorldMaps.findHeight(s.router()));
        }
    }

    public static ClimateMask wired(RandomState state, DensityFunction unwired) {
        List<ClimateMask.Slot> key = find(unwired).slots();
        Map<List<ClimateMask.Slot>, ClimateMask> byState;
        synchronized (CACHE) {
            byState = CACHE.computeIfAbsent(state, s -> {
                Map<List<ClimateMask.Slot>, ClimateMask> all = new ConcurrentHashMap<>();
                s.router().finalDensity().mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> { if (f instanceof ClimateMask c) all.putIfAbsent(c.slots(), c); return f; });
                return all;
            });
        }
        ClimateMask c = byState.get(key);
        if (c == null) throw new IllegalStateException("climate mask is not part of this world's noise router");
        return c;
    }
}
