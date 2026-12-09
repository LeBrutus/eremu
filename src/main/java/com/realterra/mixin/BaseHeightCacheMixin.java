package com.realterra.mixin;

import com.realterra.worldgen.BaseHeightCache;
import com.realterra.worldgen.BaseHeightScan;
import com.realterra.worldgen.placement.WiredMasks;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * B10: getBaseHeight for RealTerra's router. Streams Reflowing plans its watersheds from millions of height queries;
 * those get the 2D terrain height estimate ({@link BaseHeightScan#estimate}), which reads the tiled column caches
 * the chunk generator fills anyway, instead of a 3D density scan. Other callers (structures, spawn search) keep the
 * exact scan, memoised per column in {@link BaseHeightCache}.
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class BaseHeightCacheMixin {

    @Inject(method = "getBaseHeight", at = @At("HEAD"), cancellable = true, require = 0)
    private void realterra$cachedHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState state,
                                        CallbackInfoReturnable<Integer> cir) {
        if (BaseHeightScan.FULL_SCAN.get() || WiredMasks.heightOrNull(state) == null) return;
        if (BaseHeightScan.fromStreamsReflowing()) {         // its stream planning gets the cached 2D height estimate
            Integer e = BaseHeightScan.estimate(state, type, x, z, ((NoiseBasedChunkGenerator) (Object) this).getSeaLevel());
            if (e != null) {
                if (BaseHeightScan.SR_FAST.getAndIncrement() == 0)
                    com.realterra.RealTerra.LOGGER.info("RealTerra: Streams Reflowing height queries use the 2D terrain height estimate");
                cir.setReturnValue(e);
                return;
            }
        }
        int v = BaseHeightCache.get(state, type.ordinal(), x, z);
        if (v != BaseHeightCache.EMPTY) cir.setReturnValue(v);
    }

    @Inject(method = "getBaseHeight", at = @At("RETURN"), require = 0)
    private void realterra$storeHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState state,
                                       CallbackInfoReturnable<Integer> cir) {
        if (BaseHeightScan.FULL_SCAN.get() || WiredMasks.heightOrNull(state) == null) return;
        BaseHeightCache.put(state, type.ordinal(), x, z, cir.getReturnValueI());
    }
}
