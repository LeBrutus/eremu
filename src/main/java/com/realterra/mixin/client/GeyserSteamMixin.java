package com.realterra.mixin.client;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.FluidTags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Geyser vents (hot spring pools): steam rising from the water surface above a magma block, client display ticks
 * only. Only in the geyser basin and its hot spring sub-biome, so ordinary magma under water is unchanged.
 */
@Mixin(Block.class)
public abstract class GeyserSteamMixin {
    @Inject(method = "animateTick", at = @At("HEAD"))
    private void realterra$steam(BlockState state, Level level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (!state.is(Blocks.MAGMA_BLOCK) || !level.getFluidState(pos.above()).is(FluidTags.WATER)) return;
        var biome = level.getBiome(pos).unwrapKey().map(k -> k.location().toString()).orElse("");
        if (!biome.equals("realterra:rocky_mountain_hot_spring") && !biome.equals("realterra:rocky_mountain_geyser_basin")) return;
        BlockPos.MutableBlockPos p = pos.mutable().move(0, 1, 0);
        for (int i = 0; i < 8 && level.getFluidState(p).is(FluidTags.WATER); i++) p.move(0, 1, 0);
        if (!level.getBlockState(p).isAir()) return;
        boolean burst = random.nextInt(12) == 0;
        int n = burst ? 14 : 3;
        for (int i = 0; i < n; i++) {
            double x = p.getX() + 0.5 + random.nextGaussian() * (burst ? 0.25 : 0.4), z = p.getZ() + 0.5 + random.nextGaussian() * (burst ? 0.25 : 0.4);
            double vy = burst ? 0.35 + random.nextDouble() * 0.35 : 0.04 + random.nextDouble() * 0.05;
            level.addParticle(burst ? ParticleTypes.CLOUD : ParticleTypes.POOF, x, p.getY() + 0.1, z, 0, vy, 0);
        }
    }
}
