package com.realterra.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.level.block.LeavesBlock;

/**
 * White blossom leaves (Hokkaido): cherry leaves recoloured white. No falling petals: spec Part B 0.5 (no particles,
 * other mods handle them). The particle type stays registered so existing client registration keeps loading.
 */
public class WhiteBlossomLeavesBlock extends LeavesBlock {
    public static final MapCodec<WhiteBlossomLeavesBlock> CODEC = simpleCodec(WhiteBlossomLeavesBlock::new);
    public static SimpleParticleType PETALS;

    public WhiteBlossomLeavesBlock(Properties props) { super(props); }

    @Override
    public MapCodec<WhiteBlossomLeavesBlock> codec() { return CODEC; }
}
