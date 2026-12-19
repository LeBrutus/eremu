package com.realterra.worldgen.feature;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Terrace paddies (contour terraces): on each flat tread, ground columns whose four neighbours are solid ground at the
 * same level become one block of still water over mud. The tread edges stay grass, so every pond is held by a bund.
 * Runs once per chunk, over the chunk.
 */
public class TerracePaddyFeature extends Feature<NoneFeatureConfiguration> {
    public TerracePaddyFeature() { super(NoneFeatureConfiguration.CODEC); }

    static boolean soil(BlockState s) {
        return s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.MUD) || s.is(Blocks.PODZOL);
    }

    /**
     * G4e: which paddy of its tread a column belongs to. Cross-bunds run where this changes: the level lines of a smooth
     * value noise (about 22 blocks), so paddies are irregular, curved fields along the contour, never squares.
     */
    static int paddy(int x, int z) {
        double u = x / 22.0, v = z / 22.0;
        int a = (int) Math.floor(u), b = (int) Math.floor(v);
        double fu = u - a, fv = v - b;
        fu = fu * fu * (3 - 2 * fu); fv = fv * fv * (3 - 2 * fv);
        double n = lerp(fv, lerp(fu, r(a, b), r(a + 1, b)), lerp(fu, r(a, b + 1), r(a + 1, b + 1)));
        return (int) Math.floor(n * 3.0);
    }

    private static double lerp(double t, double a, double b) { return a + t * (b - a); }

    private static double r(int a, int b) {
        long h = a * 0x9E3779B97F4A7C15L ^ b * 0xC2B2AE3D27D4EB4FL ^ 0x5DEECE66DL;
        h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29;
        return (h >>> 11) * 0x1.0p-53;
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        int x0 = ctx.origin().getX() & ~15, z0 = ctx.origin().getZ() & ~15;
        int[][] h = new int[18][18];
        for (int i = 0; i < 18; i++) for (int j = 0; j < 18; j++) h[i][j] = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x0 + i - 1, z0 + j - 1) - 1;
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        boolean any = false;
        // G3: put every column back on its tread. The terrain density is interpolated over 4-block cells, so the
        // 3-block steps followed the cell grid (a square grid of risers instead of contour lines). Columns within 3
        // blocks of their exact terrace height are cut down or built up to it; rivers and other cuts stay. The border
        // columns are only computed (their own chunk shapes them the same way), so the pond test below agrees.
        var terr = com.realterra.worldgen.placement.WiredMasks.terraces(level.getLevel().getChunkSource().randomState());
        if (terr.length > 0) for (int i = 0; i < 18; i++) for (int j = 0; j < 18; j++) {
            int x = x0 + i - 1, z = z0 + j - 1, top = h[i][j];
            if (top <= level.getSeaLevel() + 1) continue;
            double t = Double.NaN;
            var at = new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 0, z);
            for (var l : terr) { t = l.terraceTarget(at); if (!Double.isNaN(t)) break; }
            if (Double.isNaN(t)) continue;
            int target = (int) Math.floor(t);
            if (Math.abs(target - top) > 3 || target <= level.getSeaLevel() + 1) continue;
            // G4e: a border column belongs to the next chunk, which shapes it to the same tread; it may already carry
            // a rice plant or water (not soil), so take its tread height without looking at its blocks
            if (i == 0 || j == 0 || i == 17 || j == 17) { h[i][j] = target; continue; }
            BlockState topState = level.getBlockState(mp.set(x, top, z));
            if (!soil(topState)) {
                // a riser the surface rule left as bare rock: the tread gets grass like the rest
                if (!(topState.is(Blocks.STONE) || topState.is(Blocks.ANDESITE) || topState.is(Blocks.GRANITE) || topState.is(Blocks.DIORITE)
                        || topState.is(Blocks.TUFF) || topState.is(Blocks.GRAVEL) || topState.is(Blocks.COBBLESTONE))) continue;
                topState = Blocks.GRASS_BLOCK.defaultBlockState();
                if (target == top) {
                    // G4e: a tread already at its height but topped with gravel or bare rock (the dry strips along
                    // chunk edges): it was skipped before, failed the soil test and kept its neighbours dry too
                    level.setBlock(mp.set(x, top, z), topState, 2);
                    any = true;
                    continue;
                }
            }
            if (target == top) continue;
            h[i][j] = target;
            if (i == 0 || j == 0 || i == 17 || j == 17) continue;
            if (target < top) {
                for (int y = top; y > target; y--) level.setBlock(mp.set(x, y, z), Blocks.AIR.defaultBlockState(), 2);
            } else {
                for (int y = top; y < target; y++) level.setBlock(mp.set(x, y, z), Blocks.DIRT.defaultBlockState(), 2);
            }
            level.setBlock(mp.set(x, target, z), topState, 2);
            any = true;
        }
        boolean[][] pond = new boolean[16][16];
        for (int i = 0; i < 16; i++) for (int j = 0; j < 16; j++) {
            int y = h[i + 1][j + 1];
            if (y <= level.getSeaLevel() + 1 || !soil(level.getBlockState(mp.set(x0 + i, y, z0 + j)))) continue;
            boolean ok = true;
            int id = paddy(x0 + i, z0 + j);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                int ni = i + 1 + d.getStepX(), nj = j + 1 + d.getStepZ();
                // G4e: a neighbour in the next chunk is judged by its computed tread height only (that chunk is shaped
                // later): the block test kept every chunk's edge dry, a bund on a 16-block grid (owner: a waffle)
                boolean inside = ni >= 1 && ni <= 16 && nj >= 1 && nj <= 16;
                if (h[ni][nj] != y || (inside && !soil(level.getBlockState(mp.set(x0 + i + d.getStepX(), y, z0 + j + d.getStepZ()))))
                        || paddy(x0 + i + d.getStepX(), z0 + j + d.getStepZ()) != id) { ok = false; break; }
            }
            pond[i][j] = ok;
        }
        for (int i = 0; i < 16; i++) for (int j = 0; j < 16; j++) {
            if (!pond[i][j]) continue;
            int y = h[i + 1][j + 1];
            level.setBlock(mp.set(x0 + i, y + 1, z0 + j), Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(mp.set(x0 + i, y, z0 + j), Blocks.WATER.defaultBlockState(), 2);
            level.setBlock(mp.set(x0 + i, y - 1, z0 + j), Blocks.MUD.defaultBlockState(), 2);
            any = true;
        }
        return any;
    }
}
