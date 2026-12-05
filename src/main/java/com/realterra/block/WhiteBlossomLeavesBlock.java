package com.realterra.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.ParticleUtils;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/** White blossom leaves (Hokkaido): cherry leaves recoloured white, dropping white petals (client display only). */
public class WhiteBlossomLeavesBlock extends LeavesBlock {
    public static final MapCodec<WhiteBlossomLeavesBlock> CODEC = simpleCodec(WhiteBlossomLeavesBlock::new);
    public static SimpleParticleType PETALS;

    public WhiteBlossomLeavesBlock(Properties props) { super(props); }

    @Override
    public MapCodec<WhiteBlossomLeavesBlock> codec() { return CODEC; }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        super.animateTick(state, level, pos, random);
        if (PETALS != null && random.nextInt(10) == 0) {
            BlockPos below = pos.below();
            BlockState b = level.getBlockState(below);
            if (!isFaceFull(b.getCollisionShape(level, below), Direction.UP)) ParticleUtils.spawnParticleBelow(level, pos, random, PETALS);
        }
    }
}
