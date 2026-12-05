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
    public static final Feature<BasaltColumnsFeature.Config> BASALT_COLUMNS = new BasaltColumnsFeature();
    public static final Feature<NoneFeatureConfiguration> TERRACE_PADDIES = new TerracePaddyFeature();
    public static final Feature<GorgeWaterFeature.Config> GORGE_WATER = new GorgeWaterFeature();
    public static final Feature<DuneLagoonsFeature.Config> DUNE_LAGOONS = new DuneLagoonsFeature();
    public static final Feature<FallenLogFeature.Config> FALLEN_LOG = new FallenLogFeature();
    public static final Feature<WaterfallFeature.Config> WATERFALL = new WaterfallFeature();
    public static final Feature<TravertinePoolsFeature.Config> TRAVERTINE_POOLS = new TravertinePoolsFeature();
    public static final Feature<NoneFeatureConfiguration> HOT_SPRING = new HotSpringFeature();
    public static final Feature<com.realterra.worldgen.tree.TreeSpecies> TREE = new com.realterra.worldgen.tree.GeneratedTreeFeature();
    public static final Feature<com.realterra.worldgen.tree.TemplateTreeFeature.Config> TREE_TEMPLATE = new com.realterra.worldgen.tree.TemplateTreeFeature();

    public static void register() {
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("slab_smoothing"), SLAB_SMOOTHING);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("boulder"), BOULDER);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("basalt_columns"), BASALT_COLUMNS);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("terrace_paddies"), TERRACE_PADDIES);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("gorge_water"), GORGE_WATER);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("dune_lagoons"), DUNE_LAGOONS);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("tree"), TREE);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("tree_template"), TREE_TEMPLATE);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("fallen_log"), FALLEN_LOG);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("waterfall"), WATERFALL);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("travertine_pools"), TRAVERTINE_POOLS);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("hot_spring"), HOT_SPRING);
        com.realterra.worldgen.placement.LandformMaskFilter.register();
        com.realterra.worldgen.placement.AltitudeFilter.register();
        com.realterra.worldgen.placement.NoiseMaskFilter.register();
        com.realterra.worldgen.biome.HotSpringBiomeSource.register();

        // Slab smoothing runs last in every Overworld biome (vanilla placeholders included).
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.TOP_LAYER_MODIFICATION,
                ResourceKey.create(Registries.PLACED_FEATURE, RealTerra.id("slab_smoothing")));
        // Placeholder biomes (Phase 2): generic boulders, rocks and stones until each biome lists its own.
        for (String id : new String[]{"placeholder_boulders", "placeholder_large_rocks", "placeholder_small_stones"}) {
            BiomeModifications.addFeature(BiomeSelectors.foundInOverworld().and(c -> c.getBiomeKey().location().getNamespace().equals("minecraft")),
                    GenerationStep.Decoration.LOCAL_MODIFICATIONS, ResourceKey.create(Registries.PLACED_FEATURE, RealTerra.id(id)));
        }
        // Landform archetype features follow their archetype's climate mask (realterra:landform_mask), whichever
        // biome is there, so they are added to every Overworld biome; the generated placed features list them.
        for (String id : new String[]{"landform/gorge_water", "landform/terrace_paddies"})
            BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.FLUID_SPRINGS,
                    ResourceKey.create(Registries.PLACED_FEATURE, RealTerra.id(id)));
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.LOCAL_MODIFICATIONS,
                ResourceKey.create(Registries.PLACED_FEATURE, RealTerra.id("landform/basalt_columns")));
        // Interdune lagoons: after terrain, before vegetation and slab smoothing
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.LAKES,
                ResourceKey.create(Registries.PLACED_FEATURE, RealTerra.id("landform/dune_lagoons")));
    }
}
