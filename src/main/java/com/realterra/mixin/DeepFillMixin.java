package com.realterra.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.realterra.worldgen.BaseHeightScan;
import com.realterra.worldgen.placement.WiredMasks;
import net.minecraft.core.Holder;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * B10 (real-world speed): below Y -16 the surface rules turn every stone block into deepslate, one locked block write
 * each; our world goes down to Y -512, so that was about 500 writes per column. For RealTerra's router the noise fill
 * now writes deepslate itself where the rules always would: from 5 blocks above the bedrock floor up to the lower of
 * Y -16 and 64 blocks under the chunk's lowest ground (the surface gate opens at most 8 blocks under it). Cave floors
 * there still get their tuff and basalt: {@link SurfaceDeepslateMixin} hands those blocks back to the rules.
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class DeepFillMixin {
    @Shadow @Final private Holder<NoiseGeneratorSettings> settings;

    @Inject(method = "doFill", at = @At("HEAD"), require = 0)
    private void realterra$deepRange(Blender blender, StructureManager structures, RandomState state, ChunkAccess chunk,
                                     int minCellY, int cellCountY, CallbackInfoReturnable<ChunkAccess> cir) {
        BaseHeightScan.DEEP.remove();
        if (!blender.equals(Blender.empty()) || WiredMasks.heightOrNull(state) == null) return;
        int minY = settings.value().noiseSettings().minY();
        if (minY > com.realterra.worldgen.TerrainConstants.MIN_Y) return;
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        var h = WiredMasks.heightOrNull(state);
        double low = Double.POSITIVE_INFINITY;
        for (int i = 0; i <= 16; i += 4) for (int j = 0; j <= 16; j += 4)
            low = Math.min(low, h.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x0 + i, 0, z0 + j)));
        int top = (int) Math.min(-17, Math.floor(low) - 64);
        BaseHeightScan.DEEP.set(new int[]{minY + 5, top});
    }

    @Inject(method = "doFill", at = @At("RETURN"), require = 0)
    private void realterra$deepClear(Blender blender, StructureManager structures, RandomState state, ChunkAccess chunk,
                                     int minCellY, int cellCountY, CallbackInfoReturnable<ChunkAccess> cir) {
        BaseHeightScan.DEEP.remove();
    }

    @WrapOperation(method = "doFill", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/NoiseChunk;getInterpolatedState()Lnet/minecraft/world/level/block/state/BlockState;"), require = 0)
    private BlockState realterra$deepslate(NoiseChunk noise, Operation<BlockState> original) {
        BlockState s = original.call(noise);
        if (s != null) return s;
        int[] r = BaseHeightScan.DEEP.get();
        if (r == null) return null;
        int y = noise.blockY();
        if (y >= r[0] && y <= r[1]) {
            if (BaseHeightScan.DEEP_LOGGED.compareAndSet(false, true))
                com.realterra.RealTerra.LOGGER.info("RealTerra: deepslate written by the noise fill below Y {}", r[1]);
            return Blocks.DEEPSLATE.defaultBlockState();
        }
        return null;
    }
}
