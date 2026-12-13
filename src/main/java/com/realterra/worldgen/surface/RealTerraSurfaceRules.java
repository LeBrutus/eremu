package com.realterra.worldgen.surface;

import com.realterra.RealTerra;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public final class RealTerraSurfaceRules {
    private RealTerraSurfaceRules() {}

    public static void register() {
        Registry.register(BuiltInRegistries.MATERIAL_CONDITION, RealTerra.id("slope"), SlopeCondition.CODEC);
        Registry.register(BuiltInRegistries.MATERIAL_CONDITION, RealTerra.id("soil_depth"), SoilDepthCondition.CODEC);
        Registry.register(BuiltInRegistries.MATERIAL_CONDITION, RealTerra.id("rock_hill"), RockHillCondition.CODEC);
        Registry.register(BuiltInRegistries.MATERIAL_CONDITION, RealTerra.id("lavaka"), LavakaCondition.CODEC);
        Registry.register(BuiltInRegistries.MATERIAL_CONDITION, RealTerra.id("landmark_rock"), LandmarkRockCondition.CODEC);
        Registry.register(BuiltInRegistries.MATERIAL_CONDITION, RealTerra.id("snow_line"), SnowLineCondition.CODEC);
        Registry.register(BuiltInRegistries.MATERIAL_CONDITION, RealTerra.id("exposed"), ExposedCondition.CODEC);
        Registry.register(BuiltInRegistries.MATERIAL_CONDITION, RealTerra.id("near_cliff"), NearCliffCondition.CODEC);
        Registry.register(BuiltInRegistries.MATERIAL_CONDITION, RealTerra.id("dithered_biome"), DitheredBiomeCondition.CODEC);
        Registry.register(BuiltInRegistries.MATERIAL_CONDITION, RealTerra.id("surface_gate"), SurfaceGateCondition.CODEC);
        Registry.register(BuiltInRegistries.MATERIAL_CONDITION, RealTerra.id("shore"), ShoreCondition.CODEC);
        Registry.register(BuiltInRegistries.MATERIAL_RULE, RealTerra.id("palette"), PaletteRule.CODEC);
        Registry.register(BuiltInRegistries.MATERIAL_RULE, RealTerra.id("gradient"), GradientRule.CODEC);
        Registry.register(BuiltInRegistries.MATERIAL_RULE, RealTerra.id("talus"), TalusRule.CODEC);
        Registry.register(BuiltInRegistries.MATERIAL_RULE, RealTerra.id("strata"), StrataRule.CODEC);
    }
}
