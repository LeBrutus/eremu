package com.realterra.mixin;

import com.realterra.block.SlabSeat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Spec Part B 1.7: blocks seated on a bottom slab ({@link SlabSeat}) are drawn and collide half a block lower. The
 * model offset moves the drawing (and the outline of plants whose shape follows their offset); every other shape
 * (saplings, double plants, carpets, fallen leaves, snow layers) is moved here, once.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class SlabSeatMixin {
    private BlockState realterra$self() { return (BlockState) (Object) this; }

    @Inject(method = "getOffset", at = @At("RETURN"), cancellable = true)
    private void realterra$seatOffset(BlockGetter level, BlockPos pos, CallbackInfoReturnable<Vec3> cir) {
        BlockState s = realterra$self();
        if (!SlabSeat.seatable(s.getBlock()) || !SlabSeat.seated(s, level, pos)) return;
        cir.setReturnValue(cir.getReturnValue().add(0, -0.5, 0));
    }

    private VoxelShape realterra$lower(VoxelShape shape, BlockGetter level, BlockPos pos) {
        BlockState s = realterra$self();
        if (!SlabSeat.seatable(s.getBlock()) || shape.isEmpty() || !SlabSeat.seated(s, level, pos)) return shape;
        // already lowered: a plant whose shape follows its (seated) offset, or a collision or visual shape that vanilla
        // builds from the shape moved here
        if (shape.min(net.minecraft.core.Direction.Axis.Y) < -1e-6) return shape;
        return shape.move(0, -0.5, 0);
    }

    @Inject(method = "getShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            at = @At("RETURN"), cancellable = true)
    private void realterra$seatShape(BlockGetter level, BlockPos pos, CollisionContext ctx, CallbackInfoReturnable<VoxelShape> cir) {
        cir.setReturnValue(realterra$lower(cir.getReturnValue(), level, pos));
    }

    @Inject(method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            at = @At("RETURN"), cancellable = true)
    private void realterra$seatCollision(BlockGetter level, BlockPos pos, CollisionContext ctx, CallbackInfoReturnable<VoxelShape> cir) {
        cir.setReturnValue(realterra$lower(cir.getReturnValue(), level, pos));
    }

    @Inject(method = "getVisualShape", at = @At("RETURN"), cancellable = true)
    private void realterra$seatVisual(BlockGetter level, BlockPos pos, CollisionContext ctx, CallbackInfoReturnable<VoxelShape> cir) {
        cir.setReturnValue(realterra$lower(cir.getReturnValue(), level, pos));
    }
}
