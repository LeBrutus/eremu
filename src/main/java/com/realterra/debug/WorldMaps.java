package com.realterra.debug;

import com.realterra.worldgen.TerrainConstants;
import com.realterra.worldgen.density.TerrainHeight;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Top-down maps of the base landscape and biomes, sampled straight from the noise router (no chunk generation). */
public final class WorldMaps {
    private WorldMaps() {}

    public record Result(Path heightPng, Path biomePng, Path legend, double minH, double maxH, Map<String, Integer> biomeCounts) {}

    public static Result render(ServerLevel level, int centerX, int centerZ, int size, int step, Path dir, String name) throws IOException {
        Files.createDirectories(dir);
        RandomState rs = level.getChunkSource().randomState();
        NoiseRouter router = rs.router();
        BiomeSource biomes = level.getChunkSource().getGenerator().getBiomeSource();
        Climate.Sampler sampler = rs.sampler();

        DensityFunction heightFn = findHeight(router);
        int px = size / step;
        BufferedImage hImg = new BufferedImage(px, px, BufferedImage.TYPE_INT_RGB);
        BufferedImage bImg = new BufferedImage(px, px, BufferedImage.TYPE_INT_RGB);
        double[][] h = new double[px][px];
        double minH = Double.MAX_VALUE, maxH = -Double.MAX_VALUE;
        Map<String, Integer> counts = new TreeMap<>();
        Map<String, Integer> colors = new HashMap<>();
        for (int i = 0; i < px; i++) {
            for (int j = 0; j < px; j++) {
                int x = centerX - size / 2 + i * step, z = centerZ - size / 2 + j * step;
                var ctx = new DensityFunction.SinglePointContext(x, 0, z);
                double height = heightFn.compute(ctx);
                h[i][j] = height;
                minH = Math.min(minH, height);
                maxH = Math.max(maxH, height);
                int qy = Math.max(TerrainConstants.SEA_LEVEL, (int) height) >> 2;
                Holder<Biome> b = biomes.getNoiseBiome(x >> 2, qy, z >> 2, sampler);
                String id = b.unwrapKey().map(ResourceKey::location).map(Object::toString).orElse("?");
                counts.merge(id, 1, Integer::sum);
                bImg.setRGB(i, j, colors.computeIfAbsent(id, WorldMaps::colorFor));
            }
        }
        for (int i = 0; i < px; i++) {
            for (int j = 0; j < px; j++) {
                double v = h[i][j];
                double shade = 1.0;
                if (i > 0 && j > 0) shade = clamp(1.0 + (h[i][j] - h[i - 1][j - 1]) / (step * 1.5), 0.55, 1.4);
                hImg.setRGB(i, j, heightColor(v, shade));
                // contour every 100 blocks on the biome map
                if (i > 0 && Math.floor(h[i][j] / 100) != Math.floor(h[i - 1][j] / 100)) bImg.setRGB(i, j, darken(bImg.getRGB(i, j)));
            }
        }
        Path hp = dir.resolve(name + "_height.png"), bp = dir.resolve(name + "_biome.png"), lp = dir.resolve(name + "_biome_legend.txt");
        ImageIO.write(hImg, "png", hp.toFile());
        ImageIO.write(bImg, "png", bp.toFile());
        try (Writer w = Files.newBufferedWriter(lp)) {
            w.write(String.format("center %d,%d size %d step %d blocks/pixel; height range %.0f..%.0f%n", centerX, centerZ, size, step, minH, maxH));
            int total = px * px;
            for (var e : counts.entrySet()) {
                w.write(String.format("#%06X  %5.1f%%  %s%n", colors.get(e.getKey()) & 0xFFFFFF, 100.0 * e.getValue() / total, e.getKey()));
            }
        }
        return new Result(hp, bp, lp, minH, maxH, counts);
    }

    /** The seeded realterra:terrain_height (output height) instance inside the router. */
    public static DensityFunction findHeight(NoiseRouter router) {
        DensityFunction[] found = new DensityFunction[1];
        router.depth().mapAll(f -> {
            if (f instanceof TerrainHeight th && th.output() == TerrainHeight.Output.HEIGHT && found[0] == null) found[0] = th;
            return f;
        });
        if (found[0] == null) throw new IllegalStateException("realterra:terrain_height not found in noise router");
        return found[0];
    }

    private static int darken(int rgb) {
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        return ((r * 3 / 5) << 16) | ((g * 3 / 5) << 8) | (b * 3 / 5);
    }

    private static int colorFor(String id) {
        Random r = new Random(id.hashCode() * 0x9E3779B97F4A7C15L);
        float hue = r.nextFloat(), sat = 0.45f + r.nextFloat() * 0.5f, bri = 0.55f + r.nextFloat() * 0.45f;
        if (id.contains("ocean") || id.contains("sea") || id.contains("trench") || id.contains("abyss")) { hue = 0.55f + r.nextFloat() * 0.12f; }
        return java.awt.Color.HSBtoRGB(hue, sat, bri) & 0xFFFFFF;
    }

    private static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }

    private static int heightColor(double y, double shade) {
        double r, g, b;
        int sea = TerrainConstants.SEA_LEVEL;
        if (y < sea) {
            double t = clamp((sea - y) / 550.0, 0, 1);
            r = 40 * (1 - t) + 2 * t; g = 110 * (1 - t) + 10 * t; b = 200 * (1 - t) + 60 * t;
            shade = 1.0 + (shade - 1.0) * 0.3;
        } else {
            double t = clamp((y - sea) / 850.0, 0, 1);
            double[][] stops = {{0, 70, 140, 60}, {0.12, 130, 170, 80}, {0.3, 160, 140, 90}, {0.55, 130, 110, 95}, {0.75, 170, 170, 170}, {1, 255, 255, 255}};
            int k = 1;
            while (k < stops.length - 1 && t > stops[k][0]) k++;
            double u = (t - stops[k - 1][0]) / (stops[k][0] - stops[k - 1][0]);
            u = clamp(u, 0, 1);
            r = stops[k - 1][1] + (stops[k][1] - stops[k - 1][1]) * u;
            g = stops[k - 1][2] + (stops[k][2] - stops[k - 1][2]) * u;
            b = stops[k - 1][3] + (stops[k][3] - stops[k - 1][3]) * u;
        }
        int ri = (int) clamp(r * shade, 0, 255), gi = (int) clamp(g * shade, 0, 255), bi = (int) clamp(b * shade, 0, 255);
        return (ri << 16) | (gi << 8) | bi;
    }
}
