package com.realterra.worldgen.feature;

import com.realterra.block.RealTerraBlocks;
import com.realterra.config.RealTerraConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.Fluids;

/**
 * Last-step pass that smooths one-block steps. Reads the chunk plus a 1-block border.
 * For each surface column: if a 4-neighbour's ground is exactly 1 higher, put this column's matching slab on top;
 * on snow, grade the snow layer (1-7) by how many neighbours are higher instead. Columns topped by a plant,
 * trunk or water are skipped; slabs at or below sea level next to water are waterlogged.
 * Place once per chunk (count 1, no spreading): the origin is the chunk.
 */
public class SlabSmoothingFeature extends Feature<NoneFeatureConfiguration> {
    public SlabSmoothingFeature() { super(NoneFeatureConfiguration.CODEC); }

    private static final int UNKNOWN = Integer.MIN_VALUE;
    /** Bumps and pits removed so far (self test). */
    public static final java.util.concurrent.atomic.AtomicLong BUMPS = new java.util.concurrent.atomic.AtomicLong();

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        // G4b: the pass now runs when the chunk's light is computed (SlabPassMixin), once all eight neighbours have
        // placed their features: neighbours' boulders, basalt columns and coast sand landed on this chunk after
        // its decoration and left a third of the steps without half-steps. Kept registered for old configs.
        return false;
    }

    /** The slab pass over one chunk; {@code level} must allow writes in that chunk and reads one block around it. */
    public static boolean smoothChunk(WorldGenLevel level, ChunkPos cp) {
        if (com.realterra.RealTerra.isBenchmark(level)) return false;
        if (!RealTerraConfig.get().slabSmoothing) return false;
        int x0 = cp.getMinBlockX() - 1, z0 = cp.getMinBlockZ() - 1;
        int[][] ground = new int[18][18];
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 18; i++) for (int j = 0; j < 18; j++) ground[i][j] = groundY(level, mp, x0 + i, z0 + j);
        int sea = level.getSeaLevel();
        boolean guard = !com.realterra.worldgen.placement.StructureGuard.boxes(level, cp).isEmpty();
        boolean any = false;
        int bumps = 0;
        // spec A4.9: no isolated single-block bumps or pits on soil (a column higher, or lower, than all four
        // neighbours), before the slabs follow the contours. Only bare soil: nothing standing on it, outside structures.
        for (int i = 1; i <= 16; i++) for (int j = 1; j <= 16; j++) {
            int g = ground[i][j];
            if (g == UNKNOWN || g <= sea) continue;
            int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
            int[] nb = {ground[i - 1][j], ground[i + 1][j], ground[i][j - 1], ground[i][j + 1]};
            boolean known = true;
            for (int n : nb) { if (n == UNKNOWN) known = false; lo = Math.min(lo, n); hi = Math.max(hi, n); }
            if (!known || (g <= lo && g >= hi) || (g > lo && g < hi) || (g == lo) || (g == hi)) continue;   // flat or a slope
            int x = x0 + i, z = z0 + j;
            BlockState top = level.getBlockState(mp.set(x, g, z));
            if (!top.is(BlockTags.DIRT) && !top.is(BlockTags.SAND) && !top.is(Blocks.GRAVEL)) continue;
            if (!level.getBlockState(mp.set(x, g + 1, z)).isAir()) continue;
            if (guard && com.realterra.worldgen.placement.StructureGuard.near(level, mp.set(x, g + 1, z), 1)) continue;
            // G4 §10: never open a hole beside water (a neighbour chunk's water was already sealed against this block)
            boolean wet = false;
            for (Direction d : Direction.Plane.HORIZONTAL) wet |= level.getFluidState(mp.set(x + d.getStepX(), g, z + d.getStepZ())).is(net.minecraft.tags.FluidTags.WATER);
            mp.set(x, g, z);
            if (wet && g > hi) continue;
            if (g > hi) {           // bump: drop the top block one level
                level.setBlock(mp.set(x, g - 1, z), top, 2);
                level.setBlock(mp.set(x, g, z), Blocks.AIR.defaultBlockState(), 2);
                ground[i][j] = g - 1;
            } else {                // pit: raise it one level, the old top becomes the soil under it
                BlockState under = top.is(Blocks.GRASS_BLOCK) || top.is(Blocks.PODZOL) || top.is(Blocks.MYCELIUM) ? Blocks.DIRT.defaultBlockState() : top;
                level.setBlock(mp.set(x, g + 1, z), top, 2);
                level.setBlock(mp.set(x, g, z), under, 2);
                ground[i][j] = g + 1;
            }
            bumps++;
            any = true;
        }
        // G4 §4: smooth contours before the half-steps. Terrain density is interpolated over 4-block cells, so a
        // contour line across gentle ground zig-zags one block in and out; a soil or sand column whose ground differs
        // by one from three or four of its neighbours (which agree) joins them. Two sweeps, so a jag two columns
        // wide straightens too. Only bare soil or sand with air (or a small plant) above, outside structures.
        for (int sweep = 0; sweep < 2; sweep++) {
            for (int i = 1; i <= 16; i++) for (int j = 1; j <= 16; j++) {
                int g = ground[i][j];
                if (g == UNKNOWN || g <= sea) continue;
                int[] nb = {ground[i - 1][j], ground[i + 1][j], ground[i][j - 1], ground[i][j + 1]};
                int up = 0, down = 0, unknown = 0;
                for (int n : nb) { if (n == UNKNOWN) unknown++; else if (n == g + 1) up++; else if (n == g - 1) down++; }
                if (unknown > 0 || (up < 3 && down < 3)) continue;
                int x = x0 + i, z = z0 + j;
                BlockState top = level.getBlockState(mp.set(x, g, z));
                if (!top.is(BlockTags.DIRT) && !top.is(BlockTags.SAND) && !top.is(Blocks.GRAVEL) && !top.is(Blocks.SNOW_BLOCK)) continue;
                if (!clearPlant(level, mp, x, g + 1, z)) continue;
                if (guard && com.realterra.worldgen.placement.StructureGuard.near(level, mp.set(x, g + 1, z), 1)) continue;
                if (up >= 3) {
                    BlockState under = top.is(Blocks.GRASS_BLOCK) || top.is(Blocks.PODZOL) || top.is(Blocks.MYCELIUM) ? Blocks.DIRT.defaultBlockState() : top;
                    level.setBlock(mp.set(x, g + 1, z), top, 2);
                    level.setBlock(mp.set(x, g, z), under, 2);
                    ground[i][j] = g + 1;
                } else {
                    level.setBlock(mp.set(x, g - 1, z), top, 2);
                    level.setBlock(mp.set(x, g, z), Blocks.AIR.defaultBlockState(), 2);
                    ground[i][j] = g - 1;
                }
                bumps++;
                any = true;
            }
        }
        // spec A4.7: snow never sits on faces steeper than about 50 degrees (snow layers dropped on every top block)
        for (int i = 1; i <= 16; i++) for (int j = 1; j <= 16; j++) {
            int g = ground[i][j];
            if (g == UNKNOWN || ground[i - 1][j] == UNKNOWN || ground[i + 1][j] == UNKNOWN || ground[i][j - 1] == UNKNOWN || ground[i][j + 1] == UNKNOWN) continue;
            double gx = (ground[i + 1][j] - ground[i - 1][j]) / 2.0, gz = (ground[i][j + 1] - ground[i][j - 1]) / 2.0;
            if (gx * gx + gz * gz <= 1.19 * 1.19) continue;   // tan 50 degrees
            if (level.getBlockState(mp.set(x0 + i, g + 1, z0 + j)).is(Blocks.SNOW)) { level.setBlock(mp, Blocks.AIR.defaultBlockState(), 2); any = true; }
        }
        for (int i = 1; i <= 16; i++) {
            for (int j = 1; j <= 16; j++) {
                int g = ground[i][j];
                if (g == UNKNOWN) continue;
                int x = x0 + i, z = z0 + j;
                BlockState groundState = level.getBlockState(mp.set(x, g, z));
                BlockState above = level.getBlockState(mp.set(x, g + 1, z));
                int higher = 0;
                int[] nb = {ground[i - 1][j], ground[i + 1][j], ground[i][j - 1], ground[i][j + 1]};
                for (int n : nb) if (n == g + 1) higher++;
                if (higher == 0) continue;
                // never inside a village (or any structure): its paths and floors are meant to be stepped
                if (guard && com.realterra.worldgen.placement.StructureGuard.near(level, mp.set(x, g + 1, z), 1)) continue;

                if (above.is(Blocks.SNOW)) {
                    int layers = Math.min(7, Math.max(above.getValue(SnowLayerBlock.LAYERS), 1 + 2 * higher));
                    level.setBlock(mp, above.setValue(SnowLayerBlock.LAYERS, layers), 2);
                    any = true;
                    continue;
                }
                // G4 §4: a small plant (grass tuft, fern, flower, dead bush) gives way to the half-step: it was the
                // reason most grassland steps had none. Trunks, crops, water and anything else keep the column.
                if (!above.isAir()) {
                    if (!clearPlant(level, mp, x, g + 1, z)) continue;
                    above = Blocks.AIR.defaultBlockState();
                }
                if (groundState.is(Blocks.SNOW_BLOCK) || groundState.is(Blocks.POWDER_SNOW)) {
                    level.setBlock(mp, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, Math.min(7, 1 + 2 * higher)), 2);
                    any = true;
                    continue;
                }
                Block slab = RealTerraBlocks.SLAB_FOR.get(groundState.getBlock());
                if (slab == null) continue;
                BlockState s = slab.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
                if (g + 1 <= sea && nextToWater(level, mp, x, g + 1, z)) s = s.setValue(SlabBlock.WATERLOGGED, true);
                level.setBlock(mp.set(x, g + 1, z), s, 2);
                any = true;
            }
        }
        if (bumps > 0) BUMPS.addAndGet(bumps);
        return any;
    }

    /** Whether (x, y, z) is air or a small plant, which is then removed (both halves of a double plant). */
    private static boolean clearPlant(WorldGenLevel level, BlockPos.MutableBlockPos mp, int x, int y, int z) {
        BlockState s = level.getBlockState(mp.set(x, y, z));
        if (s.isAir()) return true;
        if (!s.getFluidState().isEmpty() || s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.is(BlockTags.SAPLINGS)
                || s.is(Blocks.SNOW) || s.is(BlockTags.CROPS)) return false;
        if (!(s.is(BlockTags.REPLACEABLE) || s.is(BlockTags.FLOWERS) || s.is(Blocks.DEAD_BUSH) || s.is(Blocks.SWEET_BERRY_BUSH)
                || s.is(Blocks.BROWN_MUSHROOM) || s.is(Blocks.RED_MUSHROOM) || s.is(Blocks.MOSS_CARPET))) return false;
        if (s.hasProperty(net.minecraft.world.level.block.DoublePlantBlock.HALF)) {
            BlockState up = level.getBlockState(mp.set(x, y + 1, z));
            if (up.getBlock() == s.getBlock()) level.setBlock(mp, Blocks.AIR.defaultBlockState(), 2);
        }
        level.setBlock(mp.set(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        return true;
    }

    private static boolean nextToWater(WorldGenLevel level, BlockPos.MutableBlockPos mp, int x, int y, int z) {
        int[][] off = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] o : off) if (level.getFluidState(mp.set(x + o[0], y, z + o[1])).is(Fluids.WATER)) return true;
        return false;
    }

    /** Y of the top ground block of the column (not plants, leaves, logs, snow layers, slabs or water); UNKNOWN if none nearby. */
    private static int groundY(WorldGenLevel level, BlockPos.MutableBlockPos mp, int x, int z) {
        // G4b: the higher of the generation heightmap and the post-feature one. The _WG maps stop following a chunk
        // once its own features are done, so boulders, basalt columns and sand that neighbours put on it later stood
        // above the scan's start: their steps were never seen (a third of the Black Forest and South Iceland steps)
        int top = Math.max(level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z), level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z)) - 1;
        for (int y = top; y > top - 48 && y > level.getMinBuildHeight(); y--) {
            BlockState s = level.getBlockState(mp.set(x, y, z));
            if (s.isAir() || s.is(Blocks.SNOW) || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.is(BlockTags.SLABS)
                    || s.is(BlockTags.REPLACEABLE) || s.is(BlockTags.FLOWERS) || !s.getFluidState().isEmpty()
                    || !s.isCollisionShapeFullBlock(level, mp)) continue;
            return y;
        }
        return UNKNOWN;
    }
}
