package com.realterra;

import com.realterra.block.RealTerraBlocks;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.GrassColor;

public final class RealTerraClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Cloud height: mixin.client.OverworldCloudHeightMixin.
        ColorProviderRegistry.BLOCK.register((state, level, pos, tint) ->
                level != null && pos != null ? BiomeColors.getAverageGrassColor(level, pos) : GrassColor.getDefaultColor(), RealTerraBlocks.GRASS_SLAB);
        ColorProviderRegistry.ITEM.register((stack, tint) -> GrassColor.getDefaultColor(), RealTerraBlocks.GRASS_SLAB);
        BlockRenderLayerMap.INSTANCE.putBlock(RealTerraBlocks.GRASS_SLAB, RenderType.cutoutMipped());
        RealTerraBlocks.LEAVES.forEach(b -> BlockRenderLayerMap.INSTANCE.putBlock(b, RenderType.cutoutMipped()));
        RealTerraBlocks.FALLEN_LEAVES.forEach(b -> BlockRenderLayerMap.INSTANCE.putBlock(b, RenderType.cutoutMipped()));
        RealTerraBlocks.OCEAN_CUTOUT.forEach(b -> BlockRenderLayerMap.INSTANCE.putBlock(b, RenderType.cutout()));
        RealTerraBlocks.PLANTS.forEach(b -> BlockRenderLayerMap.INSTANCE.putBlock(b, RenderType.cutout()));
        net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance().register(
                com.realterra.block.WhiteBlossomLeavesBlock.PETALS, com.realterra.client.WhitePetalParticle.Provider::new);
    }
}
