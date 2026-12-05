package com.realterra.mixin;

import com.realterra.worldgen.TerrainConstants;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla floods every open aquifer cell below Y -54 with lava. In the deep world that would turn
 * 450 blocks of caves into lava; move the lava level down to just above the floor for any noise
 * settings that start at or below our min Y.
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class NoiseBasedChunkGeneratorMixin {
    @Inject(method = "createFluidPicker", at = @At("HEAD"), cancellable = true)
    private static void realterra$deepLava(NoiseGeneratorSettings settings, CallbackInfoReturnable<Aquifer.FluidPicker> cir) {
        if (settings.noiseSettings().minY() > TerrainConstants.MIN_Y) return;
        int lavaLevel = settings.noiseSettings().minY() + 10;
        Aquifer.FluidStatus lava = new Aquifer.FluidStatus(lavaLevel, Blocks.LAVA.defaultBlockState());
        int sea = settings.seaLevel();
        Aquifer.FluidStatus water = new Aquifer.FluidStatus(sea, settings.defaultFluid());
        int limit = Math.min(lavaLevel, sea);
        cir.setReturnValue(new DeepFluidPicker(limit, lava, water, sea));
    }

    /** RealTerra's global fluid picker; AquiferAirMixin recognises RealTerra worlds by it. */
    public record DeepFluidPicker(int limit, Aquifer.FluidStatus lava, Aquifer.FluidStatus water, int seaLevel) implements Aquifer.FluidPicker {
        @Override public Aquifer.FluidStatus computeFluid(int x, int y, int z) { return y < limit ? lava : water; }
    }
}
