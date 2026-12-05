package com.realterra.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.KelpPlantBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * Ocean block classes (spec "Ocean"). Glowing coral fans and tube worms reuse vanilla's never-dying coral bases
 * (BaseCoralFanBlock, BaseCoralPlantBlock), the sargassum mat vanilla's lily pad; only glow kelp needs its own pair,
 * because vanilla kelp names its body and head blocks directly.
 */
public final class OceanBlocks {
    private OceanBlocks() {}

    static GlowKelp GLOW_KELP;
    static GlowKelpPlant GLOW_KELP_PLANT;

    public static Block glowKelp() { return GLOW_KELP; }
    public static Block glowKelpPlant() { return GLOW_KELP_PLANT; }

    /** Growing tip of glow kelp. */
    public static final class GlowKelp extends KelpBlock {
        public GlowKelp(BlockBehaviour.Properties p) { super(p); }
        @Override protected Block getBodyBlock() { return GLOW_KELP_PLANT; }
    }

    /** Stem of glow kelp. */
    public static final class GlowKelpPlant extends KelpPlantBlock {
        public GlowKelpPlant(BlockBehaviour.Properties p) { super(p); }
        @Override protected GrowingPlantHeadBlock getHeadBlock() { return GLOW_KELP; }
    }
}
