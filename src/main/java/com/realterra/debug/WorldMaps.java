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
        String[][] ids = new String[px][px];
        @SuppressWarnings("unchecked") java.util.List<Float>[] climate = new java.util.List[5];
        for (int k = 0; k < 5; k++) climate[k] = new java.util.ArrayList<>();
        // one grayscale map per climate parameter (-1 black .. 1 white), sampled every 2nd pixel
        BufferedImage[] cImg = new BufferedImage[5];
        for (int k = 0; k < 5; k++) cImg[k] = new BufferedImage(px / 2, px / 2, BufferedImage.TYPE_INT_RGB);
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
                if ((i & 1) == 0 && (j & 1) == 0) {
                    Climate.TargetPoint tp = sampler.sample(x >> 2, qy, z >> 2);
                    long[] v = {tp.temperature(), tp.humidity(), tp.continentalness(), tp.erosion(), tp.weirdness()};
                    for (int k = 0; k < 5; k++) {
                        float c = Climate.unquantizeCoord(v[k]);
                        if ((i & 3) == 0 && (j & 3) == 0) climate[k].add(c);
                        if (i / 2 < px / 2 && j / 2 < px / 2) { int g = (int) clamp((c + 1) * 127.5, 0, 255); cImg[k].setRGB(i / 2, j / 2, g * 0x010101); }
                    }
                }
                String id = b.unwrapKey().map(ResourceKey::location).map(Object::toString).orElse("?");
                counts.merge(id, 1, Integer::sum);
                ids[i][j] = id;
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
        // G4: raw grids for tools/relief_gate.py (heights as little-endian float32, biome index per pixel as uint16,
        // row = z, column = x), plus the index -> biome id list
        {
            List<String> names = new ArrayList<>(counts.keySet());
            Map<String, Integer> idx = new HashMap<>();
            for (int k = 0; k < names.size(); k++) idx.put(names.get(k), k);
            var hb = java.nio.ByteBuffer.allocate(px * px * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            var bb = java.nio.ByteBuffer.allocate(px * px * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            for (int j = 0; j < px; j++) for (int i = 0; i < px; i++) { hb.putFloat((float) h[i][j]); bb.putShort((short) (int) idx.get(ids[i][j])); }
            Files.write(dir.resolve(name + "_height.f32"), hb.array());
            Files.write(dir.resolve(name + "_biome.u16"), bb.array());
            Files.write(dir.resolve(name + "_biome_ids.txt"), (centerX + " " + centerZ + " " + size + " " + step + "\n" + String.join("\n", names) + "\n").getBytes());
        }
        String[] cn = {"temperature", "humidity", "continentalness", "erosion", "weirdness"};
        for (int k = 0; k < 5; k++) ImageIO.write(cImg[k], "png", dir.resolve(name + "_climate_" + cn[k] + ".png").toFile());
        Map<String, List<double[]>> regions = regionSizes(ids, step);
        try (Writer w = Files.newBufferedWriter(lp)) {
            w.write(String.format("center %d,%d size %d step %d blocks/pixel; height range %.0f..%.0f%n", centerX, centerZ, size, step, minH, maxH));
            int total = px * px;
            for (var e : counts.entrySet()) {
                w.write(String.format("#%06X  %5.1f%%  %s%n", colors.get(e.getKey()) & 0xFFFFFF, 100.0 * e.getValue() / total, e.getKey()));
            }
            w.write(String.format("%nClimate percentiles over the map (5 / 25 / 50 / 75 / 95 %%):%n"));
            String[] names = {"temperature", "humidity", "continentalness", "erosion", "weirdness"};
            for (int k = 0; k < 5; k++) {
                var l = climate[k];
                java.util.Collections.sort(l);
                if (l.isEmpty()) continue;
                java.util.function.IntFunction<Float> q = pc -> l.get(Math.min(l.size() - 1, l.size() * pc / 100));
                w.write(String.format("  %-16s %6.2f %6.2f %6.2f %6.2f %6.2f%n", names[k], q.apply(5), q.apply(25), q.apply(50), q.apply(75), q.apply(95)));
            }
            w.write(String.format("%nRegion sizes (connected areas not touching the map edge, >= 64 px): count, median and max%n"
                    + "  'across' = diameter of a circle of equal area; 'extent' = longest bounding-box side, in blocks%n"));
            for (var e : new TreeMap<>(regions).entrySet()) {
                List<double[]> l = e.getValue();
                if (l.isEmpty()) continue;
                l.sort(Comparator.comparingDouble(a -> a[0]));
                double[] med = l.get(l.size() / 2), max = l.get(l.size() - 1);
                w.write(String.format("  %-44s n=%-3d across median %5.0f max %5.0f | extent median %5.0f max %5.0f%n", e.getKey(), l.size(),
                        med[0], max[0], l.stream().mapToDouble(a -> a[1]).sorted().toArray()[l.size() / 2], l.stream().mapToDouble(a -> a[1]).max().orElse(0)));
            }
        }
        return new Result(hp, bp, lp, minH, maxH, counts);
    }

    /** Connected same-biome regions: list of {across, extent} in blocks per biome (regions touching the edge skipped). */
    static Map<String, List<double[]>> regionSizes(String[][] ids, int step) {
        int n = ids.length;
        boolean[][] seen = new boolean[n][n];
        Map<String, List<double[]>> out = new HashMap<>();
        int[] qx = new int[n * n], qz = new int[n * n];
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
            if (seen[i][j]) continue;
            String id = ids[i][j];
            int head = 0, tail = 0, area = 0, x0 = i, x1 = i, z0 = j, z1 = j;
            boolean edge = false;
            qx[tail] = i; qz[tail++] = j; seen[i][j] = true;
            while (head < tail) {
                int x = qx[head], z = qz[head++];
                area++;
                x0 = Math.min(x0, x); x1 = Math.max(x1, x); z0 = Math.min(z0, z); z1 = Math.max(z1, z);
                if (x == 0 || z == 0 || x == n - 1 || z == n - 1) edge = true;
                int[][] nb = {{x + 1, z}, {x - 1, z}, {x, z + 1}, {x, z - 1}};
                for (int[] p : nb) {
                    if (p[0] < 0 || p[1] < 0 || p[0] >= n || p[1] >= n || seen[p[0]][p[1]] || !ids[p[0]][p[1]].equals(id)) continue;
                    seen[p[0]][p[1]] = true; qx[tail] = p[0]; qz[tail++] = p[1];
                }
            }
            if (edge || area < 64) continue;
            double across = 2 * Math.sqrt(area / Math.PI) * step, extent = (Math.max(x1 - x0, z1 - z0) + 1) * step;
            out.computeIfAbsent(id, k -> new ArrayList<>()).add(new double[]{across, extent});
        }
        return out;
    }

    /** The seeded realterra:terrain_height (output height) instance inside the router. */
    public static DensityFunction findHeight(NoiseRouter router) {
        // depth = height / 128 - y / 128, with height = flat_cache(archetype chain over terrain_height). mapAll visits
        // children first, so the last flat_cache seen is the height itself (the archetype masks inside come earlier).
        DensityFunction[] found = new DensityFunction[1];
        // debug: RT_MAPFN maps an intermediate layer of the height chain instead of the height: ReliefEnvelope (after
        // the relief envelope), ErosionFilter (after erosion) or RiverCarve (the landform-shaped terrain the rivers
        // route over, i.e. before the river carving)
        // (ReliefEnvelope:base and ReliefEnvelope:inland map the envelope's continental base and inland share)
        String want0 = System.getenv("RT_MAPFN");
        if (want0 != null && !want0.isEmpty()) {
            String want = want0.split(":")[0], part = want0.contains(":") ? want0.split(":")[1] : "";
            router.depth().mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> {
                if (found[0] == null && f.getClass().getSimpleName().equals(want))
                    found[0] = f instanceof com.realterra.worldgen.water.RiverCarve rc ? rc.input()
                            : f instanceof com.realterra.worldgen.density.ReliefEnvelope re && part.equals("base") ? re.base()
                            : f instanceof com.realterra.worldgen.density.ReliefEnvelope re && part.equals("inland")
                                ? net.minecraft.world.level.levelgen.DensityFunctions.add(net.minecraft.world.level.levelgen.DensityFunctions.constant(63),
                                    net.minecraft.world.level.levelgen.DensityFunctions.mul(net.minecraft.world.level.levelgen.DensityFunctions.constant(100), re.inland()))
                            : f;
                return f;
            });
            String dbg = System.getenv("RT_ENVDBG");   // "x,z;x,z": print the envelope's cells at these columns
            if (dbg != null && found[0] instanceof com.realterra.worldgen.density.ReliefEnvelope re) {
                for (String pt : dbg.split(";")) {
                    String[] xz = pt.split(",");
                    com.realterra.worldgen.density.ReliefEnvelope.DBG = true;
                    double v = re.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(Integer.parseInt(xz[0].trim()), 0, Integer.parseInt(xz[1].trim())));
                    com.realterra.worldgen.density.ReliefEnvelope.DBG = false;
                    System.out.println("ENVDBG " + pt + " -> " + v);
                }
            }
            if (found[0] != null) return found[0];
        }
        var flat =net.minecraft.resources.ResourceLocation.withDefaultNamespace("flat_cache");
        router.depth().mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> {
            if (!(f instanceof net.minecraft.world.level.levelgen.DensityFunctions.HolderHolder)
                    && flat.equals(net.minecraft.core.registries.BuiltInRegistries.DENSITY_FUNCTION_TYPE.getKey(f.codec().codec()))) found[0] = f;
            else if (found[0] == null && f instanceof TerrainHeight th && th.output() == TerrainHeight.Output.HEIGHT) found[0] = th;
            return f;
        });
        if (found[0] == null) throw new IllegalStateException("terrain height not found in noise router");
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
