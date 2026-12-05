package com.realterra.mixin;

import com.realterra.block.RealTerraBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Snow falling on a smoothing slab: vanilla leaves bottom slabs bare (a snow layer cannot rest on them), so the slab
 * is swapped for a snow slab that remembers it. Same conditions as vanilla snow: raining, snow accumulation on, a
 * biome cold enough to snow at that height, block light below 10, open sky above the slab.
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelSnowMixin {
    @Inject(method = "tickPrecipitation", at = @At("TAIL"))
    private void realterra$snowOnSlab(BlockPos column, CallbackInfo ci) {
        ServerLevel level = (ServerLevel) (Object) this;
        if (!level.isRaining() || level.getGameRules().getInt(GameRules.RULE_SNOW_ACCUMULATION_HEIGHT) <= 0) return;
        BlockPos above = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
        BlockPos slabPos = above.below();
        if (!level.getBlockState(above).isAir() || level.getBrightness(LightLayer.BLOCK, above) >= 10) return;
        if (level.getBiome(above).value().warmEnoughToRain(above)) return;
        BlockState snow = RealTerraBlocks.SNOW_SLAB.snowOn(level.getBlockState(slabPos));
        if (snow != null) level.setBlockAndUpdate(slabPos, snow);
    }
}
