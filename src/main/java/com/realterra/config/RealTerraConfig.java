package com.realterra.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.realterra.RealTerra;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * config/realterra.json. JSON has no comments, so every key has a sibling "_comment_<key>" entry
 * that is rewritten on every save.
 *
 * Worldgen-affecting keys apply only to newly generated chunks: changing them on an existing world
 * causes seams at the border between old and new chunks.
 */
public final class RealTerraConfig {
    public static final String FILE = "realterra.json";

    public int cloudHeight = 300;
    public double verticalScale = 2.5;
    public double horizontalScale = 1.0;
    public double biomeScale = 1.0;
    public boolean slabSmoothing = true;
    public double boulderDensity = 1.0;
    public double waterfallDensity = 1.0;

    private static final Map<String, String> COMMENTS = new LinkedHashMap<>();
    static {
        String seam = " WORLDGEN: applies to newly generated chunks only; changing it on an existing world causes visible seams.";
        COMMENTS.put("cloudHeight", "Y level of the vanilla cloud layer in the Overworld (client side). Default 300.");
        COMMENTS.put("verticalScale", "Terrain height multiplier versus vanilla (above sea level). Default 2.5." + seam);
        COMMENTS.put("horizontalScale", "Terrain stretch multiplier: larger = wider continents, ranges and valleys. Default 1.0." + seam);
        COMMENTS.put("biomeScale", "Climate noise stretch multiplier: larger = bigger biomes. Default 1.0." + seam);
        COMMENTS.put("slabSmoothing", "Smooth one-block steps with slabs and snow layers. Turn off for performance testing." + seam);
        COMMENTS.put("boulderDensity", "Global boulder density multiplier, 0 disables boulders." + seam);
        COMMENTS.put("waterfallDensity", "Cliff waterfall density multiplier, 0 disables waterfalls." + seam);
    }

    private static RealTerraConfig instance;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static RealTerraConfig get() {
        if (instance == null) load();
        return instance;
    }

    public static synchronized void load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve(FILE);
        RealTerraConfig cfg = new RealTerraConfig();
        if (Files.exists(path)) {
            try (Reader r = Files.newBufferedReader(path)) {
                RealTerraConfig read = GSON.fromJson(r, RealTerraConfig.class);
                if (read != null) cfg = read;
            } catch (Exception e) {
                RealTerra.LOGGER.error("Could not read config/{}, using defaults", FILE, e);
            }
        }
        cfg.clamp();
        instance = cfg;
        save(cfg, path);
    }

    private void clamp() {
        cloudHeight = Math.max(-512, Math.min(1024, cloudHeight));
        verticalScale = Math.max(0.25, Math.min(4.0, verticalScale));
        horizontalScale = Math.max(0.1, Math.min(10.0, horizontalScale));
        biomeScale = Math.max(0.1, Math.min(10.0, biomeScale));
        boulderDensity = Math.max(0, boulderDensity);
        waterfallDensity = Math.max(0, waterfallDensity);
    }

    private static void save(RealTerraConfig cfg, Path path) {
        JsonObject tree = GSON.toJsonTree(cfg).getAsJsonObject();
        JsonObject out = new JsonObject();
        for (String key : tree.keySet()) {
            String c = COMMENTS.get(key);
            if (c != null) out.addProperty("_comment_" + key, c);
            out.add(key, tree.get(key));
        }
        try {
            Files.createDirectories(path.getParent());
            try (Writer w = Files.newBufferedWriter(path)) { GSON.toJson(out, w); }
        } catch (IOException e) {
            RealTerra.LOGGER.error("Could not write config/{}", FILE, e);
        }
    }
}
