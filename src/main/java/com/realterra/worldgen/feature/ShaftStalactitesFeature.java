package com.realterra.worldgen.feature;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Stalactites on the walls of the Great Blue Hole below Y -50: from a water block, look out sideways for the shaft
 * wall, set a small dripstone ledge against it and hang a waterlogged stalactite of 1-5 blocks under the ledge.
 */
public class ShaftStalactitesFeature extends Feature<NoneFeatureConfiguration> {
    public ShaftStalactitesFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource r = ctx.random();
        BlockPos o = ctx.origin();
        if (o.getY() > -50 || !level.getBlockState(o).is(Blocks.WATER)) return false;
        Direction d = Direction.Plane.HORIZONTAL.getRandomDirection(r);
        BlockPos.MutableBlockPos p = o.mutable();
        for (int i = 0; i < 12; i++) {
            BlockPos next = p.relative(d);
            BlockState s = level.getBlockState(next);
            if (s.isSolidRender(level, next)) {
                // p is the water block in front of the wall: a ledge there, a stalactite under it
                int len = 1 + r.nextInt(5);
                for (int k = 1; k <= len; k++) if (!level.getBlockState(p.below(k)).is(Blocks.WATER)) return false;
                level.setBlock(p, Blocks.DRIPSTONE_BLOCK.defaultBlockState(), 2);
                for (int k = 1; k <= len; k++) {
                    DripstoneThickness t = k == len ? DripstoneThickness.TIP : k == len - 1 ? DripstoneThickness.FRUSTUM
                            : k == 1 ? DripstoneThickness.BASE : DripstoneThickness.MIDDLE;
                    level.setBlock(p.below(k), Blocks.POINTED_DRIPSTONE.defaultBlockState()
                            .setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN)
                            .setValue(PointedDripstoneBlock.THICKNESS, t)
                            .setValue(BlockStateProperties.WATERLOGGED, true), 2);
                }
                return true;
            }
            if (!s.is(Blocks.WATER)) return false;
            p.move(d);
        }
        return false;
    }
}
