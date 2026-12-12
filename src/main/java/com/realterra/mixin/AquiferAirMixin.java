package com.realterra.mixin;

import net.minecraft.core.QuartPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Open-air shortcut for the aquifer (performance). Vanilla runs a search over 12 nearby aquifer cells for every
 * non-solid block; in a 1536-block world most of those are the open sky above the terrain, where the answer is
 * always air. Every aquifer's fluid level is at most max(sea level, preliminary surface at its centre column)
 * (Aquifer.computeFluid / computeRandomizedFluidSurfaceLevel), and the barrier pressure between two levels can only
 * turn air solid within a few blocks of them. So above the highest such level near the chunk, plus a margin, the
 * result is air and the search is skipped. Applies only to RealTerra's generator (its fluid picker).
 */
@Mixin(Aquifer.NoiseBasedAquifer.class)
public abstract class AquiferAirMixin {
    @Shadow @Final private NoiseChunk noiseChunk;
    @Shadow @Final private Aquifer.FluidPicker globalFluidPicker;
    @Shadow @Final private int minGridX;
    @Shadow @Final private int minGridZ;
    @Shadow @Final private int gridSizeX;
    @Shadow @Final private int gridSizeZ;
    @Shadow private boolean shouldScheduleFluidUpdate;

    /** Margin above the highest fluid level (barrier pressure reaches about 5 blocks; aquifer centres are on the 4-block surface lattice). */
    @Unique private static final int MARGIN = 16;
    @Unique private int realterra$airFrom = Integer.MIN_VALUE;

    @Inject(method = "computeSubstance", at = @At("HEAD"), cancellable = true)
    private void realterra$openAir(DensityFunction.FunctionContext ctx, double density, CallbackInfoReturnable<BlockState> cir) {
        if (density > 0.0) return;
        int airFrom = realterra$airFrom;
        if (airFrom == Integer.MIN_VALUE) realterra$airFrom = airFrom = realterra$computeAirFrom();
        if (ctx.blockY() >= airFrom) {
            shouldScheduleFluidUpdate = false;
            cir.setReturnValue(Blocks.AIR.defaultBlockState());
        }
    }

    /**
     * Shallow seas and coastal flats below sea level are always flooded. Vanilla gives an aquifer near the surface the
     * sea only where the preliminary surface + 8 is below sea level, and otherwise rolls a local level from the
     * floodedness noise, which is usually "dry". Vanilla oceans are deep enough for that never to matter; RealTerra's
     * coastal shelves and lowlands are 1-8 blocks deep, so wide strips of them came out as dry ground under sea level
     * beside the sea (gallery, seed 12345: 85% of the Alabaster Coast's dry ground, 39% of Moab's). Deep caves (more
     * than 12 blocks under the surface) keep the vanilla behaviour, so sealed caves stay sealed. Aquifer centres above
     * sea level are included: their sea-level water is air above y 63, and leaving them vanilla made a 16-block
     * checkerboard of wet and dry cells.
     */
    @Inject(method = "computeFluid", at = @At("HEAD"), cancellable = true)
    private void realterra$shallowSea(int x, int y, int z, CallbackInfoReturnable<Aquifer.FluidStatus> cir) {
        if (!(globalFluidPicker instanceof com.realterra.worldgen.DeepFluidPicker p)) return;
        int surface = noiseChunk.preliminarySurfaceLevel(x, z);
        if (surface < p.seaLevel() && y >= surface - 12) cir.setReturnValue(p.computeFluid(x, y, z));
    }

    @Unique
    private int realterra$computeAirFrom() {
        if (!(globalFluidPicker instanceof com.realterra.worldgen.DeepFluidPicker p)) return Integer.MAX_VALUE;
        int max = p.seaLevel();
        // aquifer centres lie in [cell*16, cell*16+9] for the cells this aquifer covers
        int x0 = QuartPos.toBlock(QuartPos.fromBlock(minGridX * 16)), x1 = (minGridX + gridSizeX - 1) * 16 + 9;
        int z0 = QuartPos.toBlock(QuartPos.fromBlock(minGridZ * 16)), z1 = (minGridZ + gridSizeZ - 1) * 16 + 9;
        for (int x = x0; x <= x1; x += 4)
            for (int z = z0; z <= z1; z += 4)
                max = Math.max(max, noiseChunk.preliminarySurfaceLevel(x, z));
        return max + MARGIN;
    }
}
