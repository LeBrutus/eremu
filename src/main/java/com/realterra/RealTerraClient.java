package com.realterra;

import net.fabricmc.api.ClientModInitializer;

public final class RealTerraClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Cloud height: see mixin.client.OverworldCloudHeightMixin. Colour providers and render layers arrive with the blocks.
    }
}
