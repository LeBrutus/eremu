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

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        SimplexNoise[] n = noises(level.getSeed());
        int cx = ctx.origin().getX() & ~15, cz = ctx.origin().getZ() & ~15;
        Block canopy = RealTerraBlocks.BLOCKS.get(RealTerra.id("bamboo_canopy_leaves"));
        BlockState stalk = Blocks.BAMBOO.defaultBlockState().setValue(BambooStalkBlock.AGE, 1);
        BlockState leafState = canopy == null ? null : canopy.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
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
            if (!(ground.is(BlockTags.DIRT) || ground.is(Blocks.GRAVEL))) continue;
            if (!free(level.getBlockState(mp.set(x, y + 1, z)))) continue;
            int slope = Math.max(Math.abs(top[i + 1][j] - top[i - 1][j]), Math.abs(top[i][j + 1] - top[i][j - 1]));
            double pd = pathDist(n, x, z);
            double width = 1.0 + 1.0 * (0.5 + 0.5 * n[1].getValue(x / 40.0, z / 40.0));      // half width 1..2 -> 3-5 wide
            if (pd < width && slope <= 2) {
                double r = rnd(x, z, 1);
                BlockState surf = r < 0.5 ? Blocks.COARSE_DIRT.defaultBlockState() : r < 0.8 ? Blocks.GRAVEL.defaultBlockState()
                        : Blocks.MOSS_BLOCK.defaultBlockState();
                level.setBlock(mp.set(x, y, z), surf, 2);
                for (int k = 1; k <= 2 && !level.getBlockState(mp.set(x, y + k, z)).isAir() && free(level.getBlockState(mp)); k++)
                    level.setBlock(mp, Blocks.AIR.defaultBlockState(), 2);      // no ferns left standing on gravel
                if (pd > width - 0.8 && rnd(x, z, 2) < 0.35) level.setBlock(mp.set(x, y + 1, z), Blocks.MOSS_CARPET.defaultBlockState(), 2);
                placed = true;
                continue;
            }
            double stand = n[1].getValue(x / 70.0, z / 70.0);                       // stand density: -1..1
            double edge = Math.max(0, 1.0 - (pd - width) / 4.0);                     // densest along the path edges
            double p = 0.22 + 0.18 * stand + 0.3 * edge;
            if (rnd(x, z, 3) < p) {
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

    /** Air or a small plant a stalk or a path may replace (grass, ferns, moss carpet). */
    private static boolean free(BlockState s) {
        return s.isAir() || (s.canBeReplaced() && s.getFluidState().isEmpty() && !s.is(BlockTags.LEAVES));
    }

    /** Above the ground: air, plants, leaves, logs, bamboo (walked down through to find the ground). */
    private static boolean soft(BlockState s) {
        return free(s) || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.is(Blocks.BAMBOO);
    }
}
