package com.realterra;

import com.realterra.config.RealTerraConfig;
import com.realterra.debug.RealTerraCommands;
import com.realterra.debug.SelfTest;
import com.realterra.worldgen.density.RealTerraDensityFunctions;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public final class RealTerra implements ModInitializer {
    public static final String MOD_ID = "realterra";
    public static final Logger LOGGER = LoggerFactory.getLogger("RealTerra");

    /** Other world-generation mods that replace the Overworld; running alongside them is not supported. */
    private static final List<String> CONFLICTING_WORLDGEN_MODS = List.of(
            "terralith", "tectonic", "lithostitched", "terrablender", "biomesoplenty", "byg", "oh_the_biomes_weve_gone",
            "regions_unexplored", "william_wythers_overhauled_overworld", "wwoo", "geophilic", "terratonic", "larion",
            "lithosphere", "epic_terrain", "continents", "cristellib", "mr_lithosphere", "dungeons_and_taverns_terrain");

    /** The self test's vanilla timing dimension: this mod's features added to every biome stay out of it. */
    public static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> VANILLA_BENCHMARK =
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, id("vanilla_benchmark"));

    public static boolean isBenchmark(net.minecraft.world.level.WorldGenLevel level) {
        return level.getLevel().dimension() == VANILLA_BENCHMARK;
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        RealTerraConfig.load();
        RealTerraDensityFunctions.register();
        com.realterra.block.RealTerraBlocks.register();
        com.realterra.worldgen.surface.RealTerraSurfaceRules.register();
        com.realterra.worldgen.feature.RealTerraFeatures.register();
        CommandRegistrationCallback.EVENT.register((d, ctx, env) -> RealTerraCommands.register(d));
        SelfTest.init();
        // spec Part B 6.2: load the templates at startup and log any block id that cannot be resolved
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(server ->
                com.realterra.worldgen.template.TemplateLibrary.get(server.getResourceManager()));
        // Streams Reflowing bank styles without crafted blocks (packed mud, smooth sandstone). A built-in pack, not
        // mod data: mod data packs load before Streams Reflowing's own, so its files would win.
        net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("realterra").ifPresent(mod ->
                net.fabricmc.fabric.api.resource.ResourceManagerHelper.registerBuiltinResourcePack(id("sr_banks"), mod,
                        net.minecraft.network.chat.Component.literal("RealTerra river banks"),
                        net.fabricmc.fabric.api.resource.ResourcePackActivationType.ALWAYS_ENABLED));
        // test runs only: a plain vanilla Overworld generator in its own dimension, to time against (SelfTest bench)
        if (System.getProperty("realterra.selftest") != null)
            net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("realterra").ifPresent(mod ->
                    net.fabricmc.fabric.api.resource.ResourceManagerHelper.registerBuiltinResourcePack(id("selftest_vanilla"), mod,
                            net.minecraft.network.chat.Component.literal("RealTerra self test vanilla dimension"),
                            net.fabricmc.fabric.api.resource.ResourcePackActivationType.ALWAYS_ENABLED));
        warnAboutConflicts();
        LOGGER.info("RealTerra loaded. This mod is for NEW worlds only: existing worlds will show seams and broken terrain.");
    }

    private static void warnAboutConflicts() {
        for (String id : CONFLICTING_WORLDGEN_MODS) {
            if (FabricLoader.getInstance().isModLoaded(id)) {
                LOGGER.warn("==================================================================");
                LOGGER.warn("RealTerra: world-generation mod '{}' is installed. Running RealTerra", id);
                LOGGER.warn("alongside other Overworld generation mods is NOT supported and will");
                LOGGER.warn("produce broken terrain or crashes. Remove one of them.");
                LOGGER.warn("==================================================================");
            }
        }
        if (FabricLoader.getInstance().isModLoaded("c2me")) {
            LOGGER.warn("RealTerra: C2ME detected. Streams Reflowing has had issues with parallel chunk generation; test without it if rivers look wrong.");
        }
    }
}
