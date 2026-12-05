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

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        int x0 = ctx.origin().getX() & ~15, z0 = ctx.origin().getZ() & ~15;
        int[][] h = new int[18][18];
        for (int i = 0; i < 18; i++) for (int j = 0; j < 18; j++) h[i][j] = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x0 + i - 1, z0 + j - 1) - 1;
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        boolean any = false;
        boolean[][] pond = new boolean[16][16];
        for (int i = 0; i < 16; i++) for (int j = 0; j < 16; j++) {
            int y = h[i + 1][j + 1];
            if (y <= level.getSeaLevel() + 1 || !soil(level.getBlockState(mp.set(x0 + i, y, z0 + j)))) continue;
            boolean ok = true;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                int ni = i + 1 + d.getStepX(), nj = j + 1 + d.getStepZ();
                if (h[ni][nj] != y || !soil(level.getBlockState(mp.set(x0 + i + d.getStepX(), y, z0 + j + d.getStepZ())))) { ok = false; break; }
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
