package com.realterra.worldgen.feature;

import com.mojang.serialization.Codec;
import com.realterra.RealTerra;
import com.realterra.block.RealTerraBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BambooLeaves;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import net.minecraft.tags.BlockTags;

/**
 * Sagano Bamboo Grove (spec 3.3, round 2 B7). Once per chunk, column by column inside the chunk only (bamboo is
 * vertical, so neighbouring chunks never disagree):
 * <ul>
 * <li>Paths: corridors 3-5 blocks wide along the zero lines of a slow noise, surfaced with coarse dirt, gravel and moss
 * (mossy carpet on the edges); never on slopes steeper than 1:1 or in water.</li>
 * <li>Stands: vanilla bamboo 20-30 blocks tall in dense stands with uneven heights, thick stalks, large leaves on the
 * top segments and small leaves below them; densest along the path edges.</li>
 * <li>Canopy: where the stand noise is high, full {@code realterra:bamboo_canopy_leaves} blocks fill between the stalk
 * tops, so the sky is partly hidden. Placed persistent (nothing in the grove is a log that would keep them).</li>
 * </ul>
 */
public class BambooGroveFeature extends Feature<NoneFeatureConfiguration> {
    public BambooGroveFeature() { super(NoneFeatureConfiguration.CODEC); }

    private static final java.util.Map<Long, SimplexNoise[]> NOISE = new java.util.concurrent.ConcurrentHashMap<>();

    static SimplexNoise[] noises(long seed) {
        if (NOISE.size() > 8) NOISE.clear();
        return NOISE.computeIfAbsent(seed, s -> new SimplexNoise[]{
                new SimplexNoise(new LegacyRandomSource(s ^ 0x5A6A40L)), new SimplexNoise(new LegacyRandomSource(s ^ 0xBA3B00L)),
                new SimplexNoise(new LegacyRandomSource(s ^ 0xC0FFEEL))});
    }

    static long hash(long x, long z, int salt) {
        long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L;
        h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29;
        return h;
    }

    static double rnd(long x, long z, int salt) { return (hash(x, z, salt) >>> 11) * 0x1.0p-53; }

    /** Distance-like value to the nearest path centre line (0 on it); paths are where it is below ~1.0..1.6. */
    static double pathDist(SimplexNoise[] n, double x, double z) {
        double wx = 18 * n[2].getValue(x / 90, z / 90), wz = 18 * n[2].getValue(x / 90 + 31, z / 90 - 17);
        double v = n[0].getValue((x + wx) / 150, (z + wz) / 150);
        // |v| over its gradient: blocks to the zero line
        double e = 1.0;
        double gx = (n[0].getValue((x + wx + e) / 150, (z + wz) / 150) - v) / e, gz = (n[0].getValue((x + wx) / 150, (z + wz + e) / 150) - v) / e;
        double g = Math.max(1e-4, Math.sqrt(gx * gx + gz * gz));
        return Math.abs(v) / g;
    }

    /** B14: vertical spacing of the contour levels the corridors follow (blocks). */
    static final double CONTOUR = 12.0;
    /** Debug (renders only): paths, clearings and fords without stalks and canopy, so they can be seen from above. */
    static final boolean DEBUG_BARE = Boolean.getBoolean("realterra.groveDebug");

    /**
     * B14: the terrain's own 2D height (the router's height function, no caves or water) on a 4-block world lattice
     * covering the chunk and 8 blocks around it, so neighbouring chunks see the same contours. Null when the world's
     * router is not RealTerra's (the corridors then follow the noise lines only, as before).
     */
    static double[][] lattice(WorldGenLevel level, int cx, int cz) {
        net.minecraft.world.level.levelgen.DensityFunction h = null;
        try {
            h = com.realterra.worldgen.placement.WiredMasks.heightOrNull(level.getLevel().getChunkSource().randomState());
        } catch (RuntimeException e) { return null; }
        if (h == null) return null;
        double[][] g = new double[9][9];
        for (int a = 0; a < 9; a++) for (int b = 0; b < 9; b++)
            g[a][b] = h.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(cx - 8 + 4 * a, 0, cz - 8 + 4 * b));
        return g;
    }

    /** Bilinear height from the lattice; x, z within cx-8 .. cx+24. */
    static double latticeH(double[][] g, int cx, int cz, double x, double z) {
        double u = Math.max(0, Math.min(7.999, (x - cx + 8) / 4.0)), v = Math.max(0, Math.min(7.999, (z - cz + 8) / 4.0));
        int a = (int) u, b = (int) v; double fu = u - a, fv = v - b;
        return (g[a][b] * (1 - fu) + g[a + 1][b] * fu) * (1 - fv) + (g[a][b + 1] * (1 - fu) + g[a + 1][b + 1] * fu) * fv;
    }

    /**
     * B14 (spec 3.3: "corridors that follow contours"): blocks to the nearest corridor centre line. On slopes the
     * centre lines are contour lines of the terrain (every {@link #CONTOUR} blocks of height, the levels wobbling
     * slowly with a noise), so the corridors wind around hills and into every side valley, and cross each stream
     * where the stream bed is at the contour's height (the ford). On flat ground, where contours are far apart and
     * meaningless, the old noise lines take over; they fade out as the slope rises.
     */
    static double corridorDist(SimplexNoise[] n, double[][] g, int cx, int cz, double x, double z) {
        double noisePd = pathDist(n, x, z);
        if (g == null) return noisePd;
        double h = latticeH(g, cx, cz, x, z);
        double gx = (latticeH(g, cx, cz, x + 2, z) - latticeH(g, cx, cz, x - 2, z)) / 4;
        double gz = (latticeH(g, cx, cz, x, z + 2) - latticeH(g, cx, cz, x, z - 2)) / 4;
        double grad = Math.sqrt(gx * gx + gz * gz);
        double lv = (h + 0.45 * CONTOUR * n[2].getValue(x / 320.0, z / 320.0)) / CONTOUR;
        double contour = grad < 0.02 ? Double.MAX_VALUE : Math.abs(lv - Math.rint(lv)) * CONTOUR / grad;
        return Math.min(contour, noisePd + Math.max(0, grad - 0.025) * 400);
    }

    /** B14 clearings per 72-block cell (seed-keyed, computed once): {x, z, r}, or an empty array for none. */
    private static final java.util.Map<Long, double[]> CLEARING_CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * B14: a small clearing (radius 5-9) on a corridor, at most one per 72-block cell (60% of cells): the point of a
     * 6x6 sample grid in the cell nearest to a corridor centre line, kept when it is within 2.5 blocks of it and the
     * slope is gentle. {x, z, r} or null.
     */
    static double[] clearing(long seed, SimplexNoise[] n, net.minecraft.world.level.levelgen.DensityFunction h, int a, int b) {
        long key = hash(a, b, (int) (seed ^ (seed >>> 32)));
        double[] c = CLEARING_CACHE.get(key);
        if (c == null) {
            if (CLEARING_CACHE.size() > 65536) CLEARING_CACHE.clear();
            c = computeClearing(n, h, a, b);
            if (c != null) CLEARINGS.incrementAndGet();
            CLEARING_CACHE.put(key, c == null ? new double[0] : c);
        }
        return c == null || c.length == 0 ? null : c;
    }

    private static double[] computeClearing(SimplexNoise[] n, net.minecraft.world.level.levelgen.DensityFunction h, int a, int b) {
        if (rnd(a, b, 13) > 0.6) return null;
        double r = 5 + 4 * rnd(a, b, 14), best = 2.5;
        double[] out = null;
        for (int i = 0; i < 6; i++) for (int j = 0; j < 6; j++) {
            double x = a * 72 + 6 + 12 * i, z = b * 72 + 6 + 12 * j, pd, grad;
            if (h == null) { pd = pathDist(n, x, z); grad = 0; }
            else {
                java.util.function.BiFunction<Double, Double, Double> H = (px, pz) -> h.compute(
                        new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext((int) Math.floor(px), 0, (int) Math.floor(pz)));
                double c = H.apply(x, z), gx = (H.apply(x + 4, z) - H.apply(x - 4, z)) / 8, gz = (H.apply(x, z + 4) - H.apply(x, z - 4)) / 8;
                grad = Math.sqrt(gx * gx + gz * gz);
                double lv = (c + 0.45 * CONTOUR * n[2].getValue(x / 320.0, z / 320.0)) / CONTOUR;
                double contour = grad < 0.02 ? Double.MAX_VALUE : Math.abs(lv - Math.rint(lv)) * CONTOUR / grad;
                pd = Math.min(contour, pathDist(n, x, z) + Math.max(0, grad - 0.025) * 400);
            }
            if (grad <= 0.35 && pd < best) { best = pd; out = new double[]{x, z, r}; }
        }
        return out;
    }

    public static final java.util.concurrent.atomic.AtomicLong FORDS = new java.util.concurrent.atomic.AtomicLong(),
            PATH_COLS = new java.util.concurrent.atomic.AtomicLong(), CLEARINGS = new java.util.concurrent.atomic.AtomicLong(),
            FORD_SEA = new java.util.concurrent.atomic.AtomicLong(), FORD_DEEP = new java.util.concurrent.atomic.AtomicLong(),
            FORD_STEP = new java.util.concurrent.atomic.AtomicLong();

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        SimplexNoise[] n = noises(level.getSeed());
        int cx = ctx.origin().getX() & ~15, cz = ctx.origin().getZ() & ~15;
        Block canopy = RealTerraBlocks.BLOCKS.get(RealTerra.id("bamboo_canopy_leaves"));
        BlockState stalk = Blocks.BAMBOO.defaultBlockState().setValue(BambooStalkBlock.AGE, 1);
        BlockState leafState = canopy == null ? null : canopy.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        double[][] lat = lattice(level, cx, cz);
        net.minecraft.world.level.levelgen.DensityFunction hf = null;
        try { hf = com.realterra.worldgen.placement.WiredMasks.heightOrNull(level.getLevel().getChunkSource().randomState()); }
        catch (RuntimeException ignored) { }
        java.util.List<double[]> clearings = new java.util.ArrayList<>();
        for (int a = Math.floorDiv(cx - 9, 72); a <= Math.floorDiv(cx + 25, 72); a++)
            for (int b = Math.floorDiv(cz - 9, 72); b <= Math.floorDiv(cz + 25, 72); b++) {
                double[] c = clearing(level.getSeed(), n, hf, a, b);
                if (c != null) clearings.add(c);
            }
        int[][] top = new int[18][18];
        for (int i = 0; i < 18; i++) for (int j = 0; j < 18; j++)
        {
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, cx + i - 1, cz + j - 1) - 1;
            // B9: the grove runs after trees and small plants: find the ground under plants and crowns
            for (int d = 0; d < 48 && soft(level.getBlockState(mp.set(cx + i - 1, y, cz + j - 1))); d++) y--;
            top[i][j] = y;
        }
        boolean placed = false;
        int[][] stalkTop = new int[18][18];          // top Y of the stalk placed in a column (0 = none)
        java.util.List<int[]> canopyCols = new java.util.ArrayList<>();
        for (int i = 1; i <= 16; i++) for (int j = 1; j <= 16; j++) {
            int x = cx + i - 1, z = cz + j - 1, y = top[i][j];
            BlockState ground = level.getBlockState(mp.set(x, y, z));
            double pd = corridorDist(n, lat, cx, cz, x, z);
            double width = 1.0 + 1.0 * (0.5 + 0.5 * n[1].getValue(x / 40.0, z / 40.0));      // half width 1..2 -> 3-5 wide
            if (pd < width + 0.5 && ground.getFluidState().is(net.minecraft.tags.FluidTags.WATER)) {
                if (ford(level, mp, x, y, z)) placed = true;
                continue;
            }
            if (!(ground.is(BlockTags.DIRT) || ground.is(Blocks.GRAVEL))) continue;
            if (!free(level.getBlockState(mp.set(x, y + 1, z)))) continue;
            int slope = Math.max(Math.abs(top[i + 1][j] - top[i - 1][j]), Math.abs(top[i][j + 1] - top[i][j - 1]));
            double cl = Double.MAX_VALUE;                                             // clearing: <0 inside
            for (double[] c : clearings) cl = Math.min(cl, Math.hypot(x - c[0], z - c[1]) - c[2]);
            if (pd < width && slope <= 3) {
                PATH_COLS.incrementAndGet();
                double r = rnd(x, z, 1);
                BlockState surf = r < 0.5 ? Blocks.COARSE_DIRT.defaultBlockState() : r < 0.8 ? Blocks.GRAVEL.defaultBlockState()
                        : Blocks.MOSS_BLOCK.defaultBlockState();
                level.setBlock(mp.set(x, y, z), surf, 2);
                for (int k = 1; k <= 2 && !level.getBlockState(mp.set(x, y + k, z)).isAir() && free(level.getBlockState(mp))
                        && !besideWater(level, x, y + k, z); k++)                // B14: never open a gap beside a stream
                    level.setBlock(mp.set(x, y + k, z), Blocks.AIR.defaultBlockState(), 2);      // no ferns left standing on gravel
                if (pd > width - 0.8 && rnd(x, z, 2) < 0.35) level.setBlock(mp.set(x, y + 1, z), Blocks.MOSS_CARPET.defaultBlockState(), 2);
                placed = true;
                continue;
            }
            if (cl < 0) {                                                            // clearing: open ground, moss
                if (cl > -1.5 && rnd(x, z, 15) < 0.3 && free(level.getBlockState(mp.set(x, y + 1, z))))
                    level.setBlock(mp, Blocks.MOSS_CARPET.defaultBlockState(), 2);
                if (ground.is(Blocks.PODZOL) && rnd(x, z, 16) < 0.4) level.setBlock(mp.set(x, y, z), Blocks.MOSS_BLOCK.defaultBlockState(), 2);
                continue;
            }
            double stand = n[1].getValue(x / 70.0, z / 70.0);                       // stand density: -1..1
            double edge = Math.max(0, 1.0 - (Math.min(pd - width, cl) ) / 4.0);     // densest along path and clearing edges
            double p = 0.22 + 0.18 * stand + 0.3 * edge;
            if (!DEBUG_BARE && rnd(x, z, 3) < p) {
                int h = 20 + (int) (rnd(x, z, 4) * 11);                              // 20-30 tall, uneven
                if (y + h + 2 >= level.getMaxBuildHeight()) continue;
                boolean clear = true;
                for (int k = 1; k <= h && clear; k++) clear = free(level.getBlockState(mp.set(x, y + k, z)));
                if (!clear) continue;
                int large = 2 + (int) (rnd(x, z, 5) * 2), small = 2 + (int) (rnd(x, z, 6) * 3);   // top 4-6 segments leafy
                for (int k = 1; k <= h; k++) {
                    BambooLeaves lv = k > h - large ? BambooLeaves.LARGE : k > h - large - small ? BambooLeaves.SMALL : BambooLeaves.NONE;
                    level.setBlock(mp.set(x, y + k, z), stalk.setValue(BambooStalkBlock.LEAVES, lv).setValue(BambooStalkBlock.STAGE, k == h ? 1 : 0), 2);
                }
                stalkTop[i][j] = y + h;
                placed = true;
            } else if (leafState != null && stand > 0.15 && pd > width + 2 && rnd(x, z, 7) < 0.25 + 0.6 * (stand - 0.15)) {
                canopyCols.add(new int[]{i, j});
            }
        }
        // canopy: one or two leaf blocks between the stalk tops where the stand is densest, always beside the leafy
        // top of a neighbouring stalk (never floating)
        for (int[] cc : canopyCols) {
            int i = cc[0], j = cc[1], x = cx + i - 1, z = cz + j - 1, best = 0;
            for (int a2 = i - 1; a2 <= i + 1; a2++) for (int b2 = j - 1; b2 <= j + 1; b2++) best = Math.max(best, stalkTop[a2][b2]);
            if (best == 0) continue;
            int ly = best - 1 - (int) (rnd(x, z, 8) * 3);
            for (int k = 0; k < (rnd(x, z, 9) < 0.3 ? 2 : 1); k++) {
                if (ly + k < level.getMaxBuildHeight() && level.getBlockState(mp.set(x, ly + k, z)).isAir())
                    level.setBlock(mp, leafState, 2);
            }
        }
        return placed;
    }

    /**
     * B14 ford (spec 3.3: "corridors cross streams at shallow, rocky fords"): where a corridor meets water no deeper
     * than 4, the bed is raised to one block under the surface with cobblestone, mossy cobblestone and gravel, and
     * some mossy stepping stones stand at the surface. Deeper water (a real river) is left alone.
     */
    private static boolean ford(WorldGenLevel level, BlockPos.MutableBlockPos mp, int x, int ySurf, int z) {
        if (ySurf <= level.getSeaLevel()) { FORD_SEA.incrementAndGet(); return false; }   // streams only, never the sea shallows
        int bed = ySurf;
        while (bed > ySurf - 6 && level.getBlockState(mp.set(x, bed, z)).getFluidState().is(net.minecraft.tags.FluidTags.WATER)) bed--;
        int depth = ySurf - bed;                                      // water blocks above the bed
        if (depth < 1 || depth > 4 || level.getBlockState(mp.set(x, bed, z)).getFluidState().is(net.minecraft.tags.FluidTags.WATER)) { FORD_DEEP.incrementAndGet(); return false; }
        // flat stretches only: no air beside the water column and no higher water beside it (a cascade step, where a
        // raised bed would leave the step's air over stone)
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            for (int y = bed; y <= ySurf; y++)
                if (level.getBlockState(m.set(x + d[0], y, z + d[1])).isAir()) { FORD_STEP.incrementAndGet(); return false; }
            if (level.getBlockState(m.set(x + d[0], ySurf + 1, z + d[1])).getFluidState().is(net.minecraft.tags.FluidTags.WATER)) {
                FORD_STEP.incrementAndGet(); return false; }
        }
        for (int y = bed; y < ySurf; y++) {
            double r = rnd(x * 31 + y, z, 17);
            level.setBlock(mp.set(x, y, z), r < 0.4 ? Blocks.COBBLESTONE.defaultBlockState() : r < 0.75
                    ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.GRAVEL.defaultBlockState(), 2);
        }
        if (rnd(x, z, 18) < 0.22) level.setBlock(mp.set(x, ySurf, z), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
        FORDS.incrementAndGet();
        return true;
    }

    private static boolean besideWater(WorldGenLevel level, int x, int y, int z) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
            if (level.getBlockState(m.set(x + d[0], y, z + d[1])).getFluidState().is(net.minecraft.tags.FluidTags.WATER)) return true;
        return level.getBlockState(m.set(x, y + 1, z)).getFluidState().is(net.minecraft.tags.FluidTags.WATER);
    }

    /** Air or a small plant a stalk or a path may replace (grass, ferns, moss carpet). */
    private static boolean free(BlockState s) {
        return s.isAir() || (s.canBeReplaced() && s.getFluidState().isEmpty() && !s.is(BlockTags.LEAVES));
    }

    /** Above the ground: air, plants, leaves, logs, bamboo (walked down through to find the ground). */
    private static boolean soft(BlockState s) {
        return free(s) || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.is(Blocks.BAMBOO);
    }
}
