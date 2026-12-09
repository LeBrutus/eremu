package com.realterra.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Fallen leaves (spec Part B 1.8): a leaf carpet that lies only on the ground: a block with a full top face or a
 * bottom slab (where it sits half a block lower, see {@link SlabSeat}). Never on top of a plant, a carpet or in water,
 * which a plain carpet allows (it only needs a non-empty block under it).
 */
public class FallenLeavesBlock extends CarpetBlock {
    public FallenLeavesBlock(Properties props) { super(props); }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState b = level.getBlockState(below);
        if (!level.getFluidState(pos).isEmpty()) return false;
        return SlabSeat.bottomSlab(b) || b.isFaceSturdy(level, below, Direction.UP);
    }
}
