package com.realterra.mixin;

import com.realterra.block.SlabSeat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Spec Part B 1.7: a snow layer can rest on a bottom slab (vanilla wants a full top face); ice slabs excepted, as ice. */
@Mixin(SnowLayerBlock.class)
public abstract class SnowLayerSlabMixin {
    @Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
    private void realterra$onSlab(BlockState state, LevelReader level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        BlockState below = level.getBlockState(pos.below());
        if (SlabSeat.bottomSlab(below) && !below.is(net.minecraft.tags.BlockTags.ICE)) cir.setReturnValue(true);
    }
}
