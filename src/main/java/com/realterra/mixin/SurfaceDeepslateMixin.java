package com.realterra.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.BlockColumn;
import net.minecraft.world.level.levelgen.SurfaceSystem;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * B10: companion of {@link DeepFillMixin}. Surface rules run only on default-block (stone) states, so deepslate written
 * by the noise fill is left alone: no rule evaluation, no block write. Near a cave floor (within 16 blocks under air
 * or fluid in the column) deepslate below Y -16 is shown to the rules as stone again, so cave floors keep their tuff
 * and basalt patches exactly as before. In other worlds there is no deepslate in the column at this stage.
 */
@Mixin(SurfaceSystem.class)
public abstract class SurfaceDeepslateMixin {
    @Shadow @Final private BlockState defaultBlock;

    /**
     * G4d speed: the column state lives in two locals of buildSurface shared with this handler (MixinExtras @Share),
     * not in a ThreadLocal: a ThreadLocal lookup per block was 5% of all chunk generation time on C2ME's many threads.
     * lastY holds y + 4096 of the last block seen (0 = none yet in this call), airY the y of the last air or fluid
     * block above in this column.
     */
    @WrapOperation(method = "buildSurface", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/BlockColumn;getBlock(I)Lnet/minecraft/world/level/block/state/BlockState;", ordinal = 0), require = 0)
    private BlockState realterra$floorsOnly(BlockColumn column, int y, Operation<BlockState> original,
                                            @Share("lastY") LocalIntRef lastY, @Share("airY") LocalIntRef airY) {
        BlockState s = original.call(column, y);
        int prev = lastY.get();
        if (prev == 0 || y >= prev - 4096) airY.set(y + 1);   // a new column starts at its top
        lastY.set(y + 4096);
        if (s.isAir() || !s.getFluidState().isEmpty()) { airY.set(y); return s; }
        if (y < -16 && s.is(Blocks.DEEPSLATE) && airY.get() - y <= 16) return defaultBlock;
        return s;
    }
}
