package com.realterra.mixin.client;

import com.realterra.config.RealTerraConfig;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Moves the Overworld's vanilla cloud layer to config cloudHeight. Sodium reads the same getter. */
@Mixin(DimensionSpecialEffects.class)
public abstract class OverworldCloudHeightMixin {
    @Inject(method = "getCloudHeight", at = @At("HEAD"), cancellable = true)
    private void realterra$cloudHeight(CallbackInfoReturnable<Float> cir) {
        if ((Object) this instanceof DimensionSpecialEffects.OverworldEffects) {
            cir.setReturnValue((float) RealTerraConfig.get().cloudHeight);
        }
    }
}
