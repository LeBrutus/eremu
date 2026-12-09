package com.realterra.worldgen.placement;

import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Round 2 B9 (performance): the wired terrain height ({@link WiredMasks#height}) sampled on a fixed lattice of
 * {@code step} blocks and cached in tiles of 32 x 32 lattice points shared by all chunks (and threads). Surface rules
 * that look around a column (talus fans, beach widths) read the lattice instead of evaluating the full height chain
 * per sample: a tile is computed once and serves every chunk within its reach. The values are exact at lattice points
 * (the same height function), so results do not depend on which chunk asks first.
 */
public final class HeightLattice {
    private HeightLattice() {}

    static final int TILE = 32;
    private static final int MAX_TILES = 6144;

    private record Key(RandomState state, int step, int tx, int tz) {}

    private static final Map<Key, double[]> TILES = new ConcurrentHashMap<>();

    /** Height at lattice point (ix, iz), i.e. at block (ix * step, iz * step). */
    public static double at(RandomState state, int step, int ix, int iz) {
        int tx = Math.floorDiv(ix, TILE), tz = Math.floorDiv(iz, TILE);
        double[] t = tile(state, step, tx, tz);
        return t[(ix - tx * TILE) * TILE + (iz - tz * TILE)];
    }

    /** Height at the lattice point nearest to a block position. */
    public static double nearest(RandomState state, int step, int x, int z) {
        return at(state, step, Math.floorDiv(x + step / 2, step), Math.floorDiv(z + step / 2, step));
    }

    private static double[] tile(RandomState state, int step, int tx, int tz) {
        Key k = new Key(state, step, tx, tz);
        double[] t = TILES.get(k);
        if (t != null) return t;
        if (TILES.size() > MAX_TILES) TILES.clear();      // crude bound: recomputing is cheap next to holding stale worlds
        DensityFunction h = WiredMasks.height(state);
        double[] v = new double[TILE * TILE];
        int x0 = tx * TILE * step, z0 = tz * TILE * step;
        for (int i = 0; i < TILE; i++) for (int j = 0; j < TILE; j++)
            v[i * TILE + j] = h.compute(new DensityFunction.SinglePointContext(x0 + i * step, 0, z0 + j * step));
        double[] prev = TILES.putIfAbsent(k, v);
        return prev != null ? prev : v;
    }
}
