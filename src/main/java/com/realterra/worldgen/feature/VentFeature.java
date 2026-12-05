package com.realterra.worldgen.feature;

import com.realterra.block.RealTerraBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Hydrothermal vent chimney (Mid-Atlantic Ridge): a rough column of basalt and blackstone, 4-16 blocks, with a magma
 * block in its throat; magma, glowing tube worms and glow lichen on the floor around it.
 */
public class VentFeature extends Feature<NoneFeatureConfiguration> {
    public VentFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource r = ctx.random();
        BlockPos o = ctx.origin();
        if (!level.getBlockState(o).is(Blocks.WATER) || level.getBlockState(o.below()).getFluidState().isSource()) return false;
        int h = 4 + r.nextInt(13);
        if (!level.getBlockState(o.above(h + 2)).is(Blocks.WATER)) return false;
        BlockState worms = RealTerraBlocks.get("glowing_tube_worms").defaultBlockState();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        double base = 1.6 + r.nextDouble() * 1.2;
        for (int y = -2; y < h; y++) {
            double rad = Math.max(0.6, base * (1.0 - 0.6 * Math.max(0, y) / h));
            int ri = (int) Math.ceil(rad);
            for (int dx = -ri; dx <= ri; dx++) for (int dz = -ri; dz <= ri; dz++) {
                if (dx * dx + dz * dz > rad * rad + r.nextFloat()) continue;
                BlockState s = r.nextFloat() < 0.55 ? Blocks.BASALT.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState();
                level.setBlock(p.set(o.getX() + dx, o.getY() + y, o.getZ() + dz), s, 2);
            }
        }
        // throat: magma under one block of water at the top
        level.setBlock(p.set(o.getX(), o.getY() + h - 1, o.getZ()), Blocks.MAGMA_BLOCK.defaultBlockState(), 2);
        level.setBlock(p.set(o.getX(), o.getY() + h, o.getZ()), Blocks.WATER.defaultBlockState(), 2);
        // floor around: magma seeps, tube worms, glow lichen
        for (int i = 0; i < 40; i++) {
            int x = o.getX() + r.nextInt(13) - 6, z = o.getZ() + r.nextInt(13) - 6;
            int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, x, z);
            p.set(x, y, z);
            if (!level.getBlockState(p).is(Blocks.WATER) || !level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) continue;
            float k = r.nextFloat();
            if (k < 0.12) level.setBlock(p.below(), Blocks.MAGMA_BLOCK.defaultBlockState(), 2);
            else if (k < 0.65) level.setBlock(p, worms, 2);
            else if (k < 0.8) level.setBlock(p, Blocks.GLOW_LICHEN.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(Direction.DOWN), true)
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, true), 2);
        }
        return true;
    }
}
