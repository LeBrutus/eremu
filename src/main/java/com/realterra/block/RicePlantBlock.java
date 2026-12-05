package com.realterra.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/**
 * Rice plant: two blocks tall, the lower half standing in shallow water on dirt or mud (a paddy), the upper half in
 * the air. Ages 0-3 like a crop, slowly ripening from green to gold.
 */
public class RicePlantBlock extends DoublePlantBlock implements SimpleWaterloggedBlock {
    public static final MapCodec<RicePlantBlock> CODEC = simpleCodec(RicePlantBlock::new);
    public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    public RicePlantBlock(Properties props) {
        super(props.randomTicks());
        registerDefaultState(stateDefinition.any().setValue(HALF, DoubleBlockHalf.LOWER).setValue(AGE, 0).setValue(WATERLOGGED, false));
    }

    @Override
    public MapCodec<RicePlantBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(AGE, WATERLOGGED);
    }

    @Override
    protected boolean mayPlaceOn(BlockState below, BlockGetter level, BlockPos pos) {
        return below.is(BlockTags.DIRT);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockState lower = level.getBlockState(pos.below());
            return lower.is(this) && lower.getValue(HALF) == DoubleBlockHalf.LOWER;
        }
        return level.getFluidState(pos).is(Fluids.WATER) && mayPlaceOn(level.getBlockState(pos.below()), level, pos.below())
                && level.getFluidState(pos.above()).isEmpty();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = super.getStateForPlacement(ctx);
        return s == null ? null : s.setValue(WATERLOGGED, ctx.getLevel().getFluidState(ctx.getClickedPos()).is(Fluids.WATER));
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        BlockState s = super.updateShape(state, dir, other, level, pos, otherPos);
        // keep both halves at the same age
        if (s.is(this) && dir.getAxis() == Direction.Axis.Y && other.is(this) && other.getValue(AGE) != s.getValue(AGE)) s = s.setValue(AGE, other.getValue(AGE));
        return s;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER && state.getValue(AGE) < 3;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(6) != 0 || level.getRawBrightness(pos.above(), 0) < 9) return;
        int age = state.getValue(AGE) + 1;
        level.setBlock(pos, state.setValue(AGE, age), 2);
        BlockState up = level.getBlockState(pos.above());
        if (up.is(this)) level.setBlock(pos.above(), up.setValue(AGE, age), 2);
    }

    /** Worldgen placement: both halves, lower half waterlogged. */
    public void placePlant(LevelAccessor level, BlockPos pos, int age, int flags) {
        level.setBlock(pos, defaultBlockState().setValue(AGE, age).setValue(WATERLOGGED, true), flags);
        level.setBlock(pos.above(), defaultBlockState().setValue(HALF, DoubleBlockHalf.UPPER).setValue(AGE, age), flags);
    }
}
