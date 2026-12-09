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
    public static final Feature<NoneFeatureConfiguration> RIVER_WATER = new RiverWaterFeature();
    public static final Feature<GiantKelpFeature.Config> GIANT_KELP = new GiantKelpFeature();
    public static final Feature<SargassumFeature.Config> SARGASSUM = new SargassumFeature();
    public static final Feature<NoneFeatureConfiguration> VENT = new VentFeature();
    public static final Feature<RockArchFeature.Config> ROCK_ARCH = new RockArchFeature();
    public static final Feature<NoneFeatureConfiguration> BRINE_POOL = new BrinePoolFeature();
    public static final Feature<NoneFeatureConfiguration> PACK_ICE = new PackIceFeature();
    public static final Feature<GlowLifeFeature.Config> GLOW_LIFE = new GlowLifeFeature();
    public static final Feature<NoneFeatureConfiguration> SHAFT_STALACTITES = new ShaftStalactitesFeature();
    public static final Feature<NoneFeatureConfiguration> CAVERN_SPIKES = new CavernSpikesFeature();
    public static final Feature<com.realterra.worldgen.tree.TreeSpecies> TREE = new com.realterra.worldgen.tree.GeneratedTreeFeature();
    public static final Feature<com.realterra.worldgen.tree.TemplateTreeFeature.Config> TREE_TEMPLATE = new com.realterra.worldgen.tree.TemplateTreeFeature();

    public static void register() {
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("slab_smoothing"), SLAB_SMOOTHING);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("river_water"), RIVER_WATER);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("boulder"), BOULDER);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("basalt_columns"), BASALT_COLUMNS);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("terrace_paddies"), TERRACE_PADDIES);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("gorge_water"), GORGE_WATER);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("canyon_river"), new CanyonRiverFeature());
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("dune_lagoons"), DUNE_LAGOONS);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("tree"), TREE);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("tree_template"), TREE_TEMPLATE);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("fallen_log"), FALLEN_LOG);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("waterfall"), WATERFALL);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("travertine_pools"), TRAVERTINE_POOLS);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("hot_spring"), HOT_SPRING);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("giant_kelp"), GIANT_KELP);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("sargassum"), SARGASSUM);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("vent"), VENT);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("rock_arch"), ROCK_ARCH);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("brine_pool"), BRINE_POOL);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("pack_ice"), PACK_ICE);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("glow_life"), GLOW_LIFE);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("shaft_stalactites"), SHAFT_STALACTITES);
        Registry.register(BuiltInRegistries.FEATURE, RealTerra.id("cavern_spikes"), CAVERN_SPIKES);
        com.realterra.worldgen.placement.LandformMaskFilter.register();
        com.realterra.worldgen.placement.AltitudeFilter.register();
        com.realterra.worldgen.placement.StructureGuard.register();
        com.realterra.worldgen.placement.NoiseMaskFilter.register();
        com.realterra.worldgen.biome.HotSpringBiomeSource.register();
        com.realterra.worldgen.biome.SubBiomeSource.register();

        // Slab smoothing runs last in every Overworld biome (vanilla placeholders included).
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.TOP_LAYER_MODIFICATION,
                ResourceKey.create(Registries.PLACED_FEATURE, RealTerra.id("slab_smoothing")));
        // Placeholder biomes (Phase 2): generic boulders, rocks and stones until each biome lists its own.
        for (String id : new String[]{"placeholder_boulders", "placeholder_large_rocks", "placeholder_small_stones"}) {
            BiomeModifications.addFeature(BiomeSelectors.foundInOverworld().and(c -> c.getBiomeKey().location().getNamespace().equals("minecraft")),
                    GenerationStep.Decoration.LOCAL_MODIFICATIONS, ResourceKey.create(Registries.PLACED_FEATURE, RealTerra.id(id)));
        }
        // Landform archetype features follow their archetype's cell mask (realterra:landform_mask), whichever
        // biome is there, so they are added to every Overworld biome; the generated placed features list them.
        for (String id : new String[]{"landform/terrace_paddies"})
            BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.FLUID_SPRINGS,
                    ResourceKey.create(Registries.PLACED_FEATURE, RealTerra.id(id)));
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.LOCAL_MODIFICATIONS,
                ResourceKey.create(Registries.PLACED_FEATURE, RealTerra.id("landform/basalt_columns")));
        // Round 2: water of the river network's rivers and lakes (canyon and gorge rivers included)
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.LAKES,
                ResourceKey.create(Registries.PLACED_FEATURE, RealTerra.id("river_water")));
        // Interdune lagoons: after terrain, before vegetation and slab smoothing
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.LAKES,
                ResourceKey.create(Registries.PLACED_FEATURE, RealTerra.id("landform/dune_lagoons")));
    }
}
