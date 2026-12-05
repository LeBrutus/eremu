package com.realterra.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Grass slab: biome-tinted (see RealTerraClient), shows the snowy side under snow like a grass block, and turns
 * into a dirt slab when a solid block covers it.
 */
public class GrassSlabBlock extends SlabBlock {
    public static final BooleanProperty SNOWY = BlockStateProperties.SNOWY;

    public GrassSlabBlock(Properties props) {
        super(props.randomTicks());
        registerDefaultState(defaultBlockState().setValue(SNOWY, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(SNOWY);
    }

    private static boolean snowy(BlockState above) {
        return above.is(BlockTags.SNOW);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = super.getStateForPlacement(ctx);
        return s == null ? null : s.setValue(SNOWY, snowy(ctx.getLevel().getBlockState(ctx.getClickedPos().above())));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        BlockState s = super.updateShape(state, dir, other, level, pos, otherPos);
        return dir == Direction.UP && s.is(this) ? s.setValue(SNOWY, snowy(other)) : s;
    }

    /** Covered by a block that blocks the top face: becomes dirt (top or double slabs only; a bottom slab's top is open air). */
    static boolean covered(BlockState state, BlockGetter level, BlockPos pos) {
        if (state.getValue(TYPE) == SlabType.BOTTOM) return false;
        BlockPos up = pos.above();
        BlockState above = level.getBlockState(up);
        if (above.is(BlockTags.SNOW) || !above.getFluidState().isEmpty()) return false;
        return above.isFaceSturdy(level, up, Direction.DOWN);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(TYPE) != SlabType.BOTTOM;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (covered(state, level, pos)) {
            level.setBlockAndUpdate(pos, RealTerraBlocks.DIRT_SLAB.defaultBlockState()
                    .setValue(TYPE, state.getValue(TYPE)).setValue(WATERLOGGED, state.getValue(WATERLOGGED)));
        }
    }
}
