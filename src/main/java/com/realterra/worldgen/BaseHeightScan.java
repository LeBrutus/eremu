package com.realterra.worldgen;

/** B10: settings of the fast getBaseHeight start (see {@code BaseHeightScanMixin}). */
public final class BaseHeightScan {
    private BaseHeightScan() {}
    /** Blocks above max(2D height, sea level) where the scan starts; the self test reports the largest overshoot seen. */
    public static final int MARGIN = 48;
    /** Self test: turn the fast start off on this thread to compare with the full scan. */
    public static final ThreadLocal<Boolean> FULL_SCAN = ThreadLocal.withInitial(() -> false);
    /** Queries answered with the fast start (diagnostics). */
    public static final java.util.concurrent.atomic.AtomicLong FAST = new java.util.concurrent.atomic.AtomicLong();
    /** Deepslate range {min y, max y} of the chunk being filled on this thread (DeepFillMixin). */
    public static final ThreadLocal<int[]> DEEP = new ThreadLocal<>();
    public static final java.util.concurrent.atomic.AtomicBoolean DEEP_LOGGED = new java.util.concurrent.atomic.AtomicBoolean();
    /** Noise cells filled with the limit, and the cells a full fill would have used (diagnostics). */
    public static final java.util.concurrent.atomic.AtomicLong FILL_CELLS = new java.util.concurrent.atomic.AtomicLong(),
            FILL_CELLS_FULL = new java.util.concurrent.atomic.AtomicLong();

    /** Calls answered with the 2D estimate for Streams Reflowing (diagnostics). */
    public static final java.util.concurrent.atomic.AtomicLong SR_FAST = new java.util.concurrent.atomic.AtomicLong();
    private static final StackWalker WALKER = StackWalker.getInstance();

    /** True when the current getBaseHeight call comes from Streams Reflowing's stream planning (a few frames up). */
    /** Off with -Drealterra.srEstimate=false (A/B checks of Streams Reflowing's plans). */
    public static final boolean SR_ESTIMATE = !"false".equals(System.getProperty("realterra.srEstimate"));

    public static boolean fromStreamsReflowing() {
        if (!SR_ESTIMATE) return false;
        return WALKER.walk(s -> s.skip(2).limit(6).anyMatch(f -> f.getClassName().startsWith("dev.streamsreflowing.")));
    }

    /**
     * B10: cheap answer to getBaseHeight from the 2D terrain height (no 3D density, aquifer or caves); null inside karst
     * tower footprints, where only the exact scan is right: the
     * height above the top solid block, raised to the sea level for heightmaps that count water. Also null when
     * the router is not RealTerra's.
     */
    public static Integer estimate(net.minecraft.world.level.levelgen.RandomState state,
                                   net.minecraft.world.level.levelgen.Heightmap.Types type, int x, int z, int seaLevel) {
        var h = com.realterra.worldgen.placement.WiredMasks.heightOrNull(state);
        if (h == null) return null;
        double t = h.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 0, z));
        for (var s : com.realterra.worldgen.placement.WiredMasks.solids3d(state))   // inside a karst tower footprint: no
            if (s.isPillars() && s.topBound(x, z) > t) return null;             // estimate, the caller scans exactly
        int top = (int) Math.ceil(t);
        boolean water = type != net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG
                && type != net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR;
        return water ? Math.max(top, seaLevel) : top;
    }
}
