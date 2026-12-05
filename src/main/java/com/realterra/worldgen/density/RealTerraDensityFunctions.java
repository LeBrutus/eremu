package com.realterra.worldgen.density;

import com.realterra.RealTerra;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public final class RealTerraDensityFunctions {
    private RealTerraDensityFunctions() {}

    public static void register() {
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id("warped_noise"), WarpedNoise.DATA_CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id("terrain_height"), TerrainHeight.DATA_CODEC);
    }
}
