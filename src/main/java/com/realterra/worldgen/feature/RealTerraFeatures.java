package com.realterra.worldgen.feature;

import com.realterra.RealTerra;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

public final class RealTerraFeatures {
    private RealTerraFeatures() {}

    public static final Feature<NoneFeatureConfiguration> SLAB_SMOOTHING = new SlabSmoothingFeature();
    public static final Feature<BoulderFeature.Config> BOULDER = new BoulderFeature();

    public static void register() {
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("slab_smoothing"), SLAB_SMOOTHING);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("boulder"), BOULDER);

        // Slab smoothing runs last in every Overworld biome (vanilla placeholders included).
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.TOP_LAYER_MODIFICATION,
                ResourceKey.create(Registries.PLACED_FEATURE, RealTerra.id("slab_smoothing")));
        // Placeholder biomes (Phase 2): generic boulders, rocks and stones until each biome lists its own.
        for (String id : new String[]{"placeholder_boulders", "placeholder_large_rocks", "placeholder_small_stones"}) {
            BiomeModifications.addFeature(BiomeSelectors.foundInOverworld().and(c -> c.getBiomeKey().location().getNamespace().equals("minecraft")),
                    GenerationStep.Decoration.LOCAL_MODIFICATIONS, ResourceKey.create(Registries.PLACED_FEATURE, RealTerra.id(id)));
        }
    }
}
