package com.realterra.block;

import com.realterra.RealTerra;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Hoe interactions copied from the base blocks where a slab counterpart exists:
 * coarse dirt slab -> dirt slab, rooted dirt slab -> dirt slab (drops hanging roots).
 * Farmland and path have no slab form, so tilling or pathing other slabs does nothing.
 */
final class SlabInteractions {
    private SlabInteractions() {}

    static void register() {
        Block coarse = BuiltInRegistries.BLOCK.get(RealTerra.id("coarse_dirt_slab"));
        Block rooted = BuiltInRegistries.BLOCK.get(RealTerra.id("rooted_dirt_slab"));
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (!(stack.getItem() instanceof HoeItem)) return InteractionResult.PASS;
            BlockPos pos = hit.getBlockPos();
            BlockState state = level.getBlockState(pos);
            if (!state.is(coarse) && !state.is(rooted)) return InteractionResult.PASS;
            if (hit.getDirection() == Direction.DOWN) return InteractionResult.PASS;
            if (!level.isClientSide) {
                level.setBlockAndUpdate(pos, RealTerraBlocks.DIRT_SLAB.defaultBlockState()
                        .setValue(SlabBlock.TYPE, state.getValue(SlabBlock.TYPE)).setValue(SlabBlock.WATERLOGGED, state.getValue(SlabBlock.WATERLOGGED)));
                if (state.is(rooted)) Block.popResourceFromFace(level, pos, hit.getDirection(), new ItemStack(Items.HANGING_ROOTS));
                stack.hurtAndBreak(1, player, hand == net.minecraft.world.InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            }
            level.playSound(player, pos, SoundEvents.HOE_TILL, SoundSource.BLOCKS, 1.0F, 1.0F);
            return InteractionResult.sidedSuccess(level.isClientSide);
        });
    }
}
