package com.realterra.worldgen.density;

/**
 * B16: a 3D term of the final density that can rise above the 2D terrain height (karst towers, fins and arches,
 * landmark arches and bridges). The fast height scan and the Streams Reflowing estimate (B10) read these.
 */
public interface Solid3D {
    /** Upper bound of the solid's top at the column; -inf (or NaN) where the solid is absent. */
    double topBound(int x, int z);

    /**
     * True when the 2D height estimate cannot be trusted where {@link #topBound} exceeds it (overhangs, towers,
     * arches): the caller then scans the column exactly.
     */
    boolean isPillars();
}
