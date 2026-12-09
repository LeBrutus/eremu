package com.realterra.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Spec Part B 1.7: things that sit on the ground (plants, flowers, saplings, grass, fallen leaves, carpets, snow
 * layers) rest on the surface of a bottom slab, half a block lower than on a full block. Nothing is stored: whether a
 * block is seated is read from the block under it (two under for the top half of a tall plant), so it holds across
 * reloads and follows the slab if it changes. Full blocks placed by players keep the block grid (they stand on the
 * slab's top half); only these small non-full blocks are lowered.
 */
public final class SlabSeat {
    private SlabSeat() {}

    /** Kinds of block that can be seated (cheap test first: most states are none of these). */
    public static boolean seatable(Block b) {
        return b instanceof BushBlock || b instanceof CarpetBlock || b instanceof SnowLayerBlock;
    }

    /** A bottom slab (a surface at half height): snow slabs included. */
    public static boolean bottomSlab(BlockState s) {
        return s.getBlock() instanceof SlabBlock && s.hasProperty(SlabBlock.TYPE) && s.getValue(SlabBlock.TYPE) == SlabType.BOTTOM;
    }

    /** Whether this block sits on a bottom slab (and so is drawn and collides half a block lower). */
    public static boolean seated(BlockState state, BlockGetter level, BlockPos pos) {
        if (level == null || pos == null) return false;
        Block b = state.getBlock();
        if (!seatable(b)) return false;
        BlockPos below = pos.below();
        if (b instanceof DoublePlantBlock && state.hasProperty(DoublePlantBlock.HALF) && state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER)
            below = below.below();
        return bottomSlab(level.getBlockState(below));
    }
}
