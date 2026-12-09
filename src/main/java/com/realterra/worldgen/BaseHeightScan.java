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
}
