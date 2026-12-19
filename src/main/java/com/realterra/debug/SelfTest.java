package com.realterra.debug;

import com.realterra.RealTerra;
import com.realterra.worldgen.TerrainConstants;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.LevelResource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.locks.LockSupport;

/**
 * Headless world check, driven by system properties on a dedicated server:
 *   -Drealterra.selftest=RADIUS_CHUNKS      generate (2R+1)^2 chunks around each centre, scan them, write report, stop server
 *   -Drealterra.selftest.centers=x,z;x,z    block coordinates (default 0,0)
 *   -Drealterra.selftest.maps=SIZE:STEP,..  noise maps to render around 0,0 (default 32768:32,8192:8)
 *   -Drealterra.selftest.areamap=SIZE:STEP  also a height / biome map around every test area
 *   -Drealterra.selftest.keep=true          keep the server running afterwards
 * Output goes to <world>/realterra-selftest/.
 */
public final class SelfTest {
    private SelfTest() {}

    public static final TagKey<Block> GENERATION_WHITELIST = TagKey.create(Registries.BLOCK, RealTerra.id("generation_whitelist"));

    public static void init() {
        String r = System.getProperty("realterra.selftest");
        if (r == null) return;
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            try {
                run(server, Integer.parseInt(r));
            } catch (Throwable t) {
                RealTerra.LOGGER.error("Self test failed", t);
            }
            if (!Boolean.getBoolean("realterra.selftest.keep")) server.halt(false);
        });
    }

    /**
     * G4 §10 straight-river gate: every river edge within 8000 blocks of the origin; an edge whose course never leaves
     * its straight chord by 4% of its length (5 blocks on a 128-block edge) counts as a straight segment.
     */
    private static void riverBends(ServerLevel level, PrintWriter rep) {
        var rnet = com.realterra.worldgen.placement.WiredMasks.rivers(level.getChunkSource().randomState());
        if (rnet == null) { rep.println("River bends: no river network"); return; }
        int G = com.realterra.worldgen.water.RiverNetwork.G, edges = 0, straight = 0;
        double sum = 0, min = Double.MAX_VALUE;
        String worst = "";
        for (long i = -8000 / G; i <= 8000 / G; i++) for (long j = -8000 / G; j <= 8000 / G; j++) {
            double b = rnet.edgeBend(i, j);
            if (Double.isNaN(b)) continue;
            edges++; sum += b;
            if (b < 0.04) straight++;
            if (b < min) { min = b; worst = (long) rnet.nodeX(i, j) + "," + (long) rnet.nodeZ(i, j); }
        }
        rep.printf("River bends: %d river edges, mean bend %.3f, least %.3f at %s, straight (< 0.04) %d -> %s%n",
                edges, edges == 0 ? 0 : sum / edges, min, worst, straight, straight == 0 ? "PASS" : "FAIL");
    }

    private static void run(MinecraftServer server, int radius) throws Exception {
        ServerLevel level = server.overworld();
        Path out = server.getWorldPath(LevelResource.ROOT).resolve("realterra-selftest");
        Files.createDirectories(out);
        PrintWriter rep = new PrintWriter(Files.newBufferedWriter(out.resolve("report.txt")));
        rep.printf("RealTerra self test, seed %d%n", level.getSeed());
        rep.printf("Dimension: minY %d height %d, sea level %d%n", level.getMinBuildHeight(), level.getHeight(), level.getSeaLevel());

        climateStats(level, rep);
        String maps = System.getProperty("realterra.selftest.maps", "32768:32,8192:8");
        for (String m : maps.split(",")) {
            if (m.isBlank()) continue;
            String[] p = m.split(":");
            long t0 = System.nanoTime();
            var res = WorldMaps.render(level, 0, 0, Integer.parseInt(p[0]), Integer.parseInt(p[1]), out, "noise_" + p[0]);
            rep.printf("Noise map %s: base height %.0f..%.0f (%.1fs) -> %s%n", m, res.minH(), res.maxH(), (System.nanoTime() - t0) / 1e9, res.heightPng().getFileName());
            for (var e : res.biomeCounts().entrySet()) rep.printf("    %-48s %d%n", e.getKey(), e.getValue());
            StringBuilder absent = new StringBuilder();
            for (var e : com.realterra.worldgen.biome.CellLayout.CONFIG.biomes) if (!res.biomeCounts().containsKey(e.id)) absent.append(' ').append(e.id);
            rep.printf("  biomes absent from this map:%s%n", absent.length() == 0 ? " none" : absent);
        }

        cellChecks(level, rep);
        cavernStats(level, out, rep);
        riverBends(level, rep);

        List<int[]> centers = new ArrayList<>();
        for (String c : System.getProperty("realterra.selftest.centers", "0,0").split(";")) {
            if (c.trim().startsWith("biome:")) {
                String id = c.trim().substring(6);
                if (!id.contains(":")) id = "realterra:" + id;      // B9: a bare name means a RealTerra biome
                int[] f = findBiome(level, id);
                rep.printf("Biome %s: %s%n", id, f == null ? "not found within 24000 blocks" : "inner point " + f[0] + "," + f[1]);
                if (f != null) centers.add(f);
                continue;
            }
            if (c.trim().startsWith("landmark:")) {           // B13: the nearest placed landmark of a biome
                String id = c.trim().substring(9);
                if (!id.contains(":")) id = "realterra:" + id;
                int[] hit = findLandmark(level, id);
                rep.printf("Landmark of %s: %s%n", id, hit == null ? "none within 40 grid squares" : "at " + hit[0] + "," + hit[1]);
                if (hit != null) landmarkProfile(level, hit, rep);
                if (hit != null) centers.add(hit);
                continue;
            }
            if (c.trim().startsWith("stream:")) {             // B14: the nearest small stream inside the biome (fords)
                String id = c.trim().substring(7);
                if (!id.contains(":")) id = "realterra:" + id;
                final String bid = id;
                int[] f = findBiome(level, id), hit = null;
                var net = com.realterra.worldgen.water.RiverNetwork.only();
                var hf = com.realterra.worldgen.placement.WiredMasks.height(level.getChunkSource().randomState());
                var src = level.getChunkSource().getGenerator().getBiomeSource();
                var sampler = level.getChunkSource().randomState().sampler();
                int[] why = new int[4];
                if (f != null && net != null)
                    search:
                    for (int r = 0; r <= 4000; r += 16) for (int k = 0; k < Math.max(1, r / 8); k++) {
                        double a = 6.283 * k / Math.max(1, r / 8);
                        int x = f[0] + (int) (r * Math.cos(a)), z = f[1] + (int) (r * Math.sin(a));
                        var q = net.query(x, z);
                        if (q.dist > q.half) { why[0]++; continue; }
                        if (q.half > 6) { why[1]++; continue; }
                        if (!(q.level > TerrainConstants.SEA_LEVEL + 1)) { why[2]++; continue; }
                        int y = (int) hf.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 0, z));
                        boolean in = src.getNoiseBiome(x >> 2, y >> 2, z >> 2, sampler).unwrapKey().map(kk -> kk.location().toString().equals(bid)).orElse(false);
                        if (in) { hit = new int[]{x, z}; break search; }
                        why[3]++;
                    }
                rep.printf("Stream in %s: %s (start %s, net %s; points off a river %d, too wide %d, at sea level %d, other biome %d)%n", id,
                        hit == null ? "not found" : "at " + hit[0] + "," + hit[1], f == null ? "none" : f[0] + "," + f[1], net != null, why[0], why[1], why[2], why[3]);
                if (hit != null) centers.add(hit);
                continue;
            }
            if (c.trim().startsWith("canyon:")) {             // B12: a canyon river (Colorado), near the biome's inner point
                String id = c.trim().substring(7);
                if (!id.contains(":")) id = "realterra:" + id;
                int[] f = findBiome(level, id), hit = null;
                var net = com.realterra.worldgen.water.RiverNetwork.only();
                var hf = com.realterra.worldgen.placement.WiredMasks.height(level.getChunkSource().randomState());
                double best = 0;
                if (f != null && net != null)
                    for (int r = 0; r <= 6000; r += 32) for (int k = 0; k < Math.max(1, r / 16); k++) {
                        double a = 6.283 * k / Math.max(1, r / 16);
                        int x = f[0] + (int) (r * Math.cos(a)), z = f[1] + (int) (r * Math.sin(a));
                        var q = net.query(x, z);
                        if (q.kind != com.realterra.worldgen.water.RiverNetwork.CANYON || q.dist > q.half + 20) continue;
                        double rim = 0;                     // deepest: the lowest of the 4 terrain heights 150 blocks away
                        rim = Math.min(Math.min(hf.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x + 150, 0, z)),
                                        hf.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x - 150, 0, z))),
                                Math.min(hf.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 0, z + 150)),
                                        hf.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 0, z - 150))));
                        if (rim - q.level > best) { best = rim - q.level; hit = new int[]{x, z}; }
                    }
                rep.printf("Canyon river in %s: %s%n", id, hit == null ? "not found" : "at " + hit[0] + "," + hit[1]);
                if (hit != null) {                          // the canyon depth around: rim (routing height) over the water
                    var q = net.query(hit[0], hit[1]);
                    double rim = com.realterra.worldgen.placement.WiredMasks.height(level.getChunkSource().randomState())
                            .compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(hit[0] + 150, 0, hit[1]));
                    rep.printf("  water level %.1f, half width %.1f; terrain 150 blocks east %.1f; depth (lowest side) %.0f%n", q.level, q.half, rim, best);
                }
                if (hit != null) centers.add(hit);
                continue;
            }
            if (c.trim().startsWith("shore:")) {
                String id = c.trim().substring(6);
                int[] f = findShore(level, id);
                rep.printf("Shore of %s: %s%n%s%n", id, f == null ? "not found within 24000 blocks" : "at " + f[0] + "," + f[1], shoreProfile);
                if (f != null) centers.add(f);
                continue;
            }
            if (c.trim().startsWith("peakof:")) {
                String name = c.trim().substring(7);
                int[] f = findLandformPeak(level, name);
                rep.printf("Archetype %s: %s%n", name, f == null ? "no effect found" : "largest effect at " + f[0] + "," + f[1] + " (" + f[2] + " blocks)");
                if (f != null) centers.add(new int[]{f[0], f[1]});
                continue;
            }
            if (c.trim().startsWith("mask:")) {
                String name = c.trim().substring(5);
                int[] f = findMask(level, name);
                rep.printf("Archetype %s: %s%n", name, f == null ? "mask core not found within 40000 blocks" : "mask core " + f[0] + "," + f[1]);
                if (f != null) centers.add(f);
                continue;
            }
            if (c.trim().startsWith("pool:")) {
                String[] q = c.trim().substring(5).split("=");
                int[] f = findPool(level, q[0], q[1]);
                rep.printf("Pool %s: %s (springs looked at %d, sited %d)%n", q[0], f == null ? "none within 30000 blocks" : "at " + f[0] + "," + f[1] + " radius " + f[2], poolsSeen, poolsSited);
                if (f != null) centers.add(new int[]{f[0], f[1]});
                continue;
            }
            if (c.trim().startsWith("village")) {
                // village[:n]: the n nearest villages to the origin (each its own test area)
                String[] q = c.trim().split(":");
                int n = q.length > 1 ? Integer.parseInt(q[1]) : 1;
                BlockPos from = BlockPos.ZERO;
                for (int k = 0; k < n; k++) {
                    var found = level.getChunkSource().getGenerator().findNearestMapStructure(level,
                            level.registryAccess().registryOrThrow(Registries.STRUCTURE).getTag(net.minecraft.tags.StructureTags.VILLAGE).orElseThrow(),
                            from, 100, false);
                    if (found == null) { rep.printf("Village %d: none found%n", k + 1); break; }
                    BlockPos v = found.getFirst();
                    rep.printf("Village %d: %s at %d,%d%n", k + 1, found.getSecond().unwrapKey().map(r -> r.location().toString()).orElse("?"), v.getX(), v.getZ());
                    centers.add(new int[]{v.getX(), v.getZ()});
                    from = v.offset(2400, 0, 1200);
                }
                continue;
            }
            if (c.trim().startsWith("locate:")) {
                int[] f = LOCATED.get(c.trim().substring(7));
                rep.printf("Located %s: %s%n", c.trim().substring(7), f == null ? "not found" : f[0] + "," + f[1]);
                if (f != null) centers.add(f);
                continue;
            }
            if (c.trim().startsWith("river:")) {
                // river:<biome>: the river of the network nearest to the biome's located point, inside that biome
                String id = "realterra:" + c.trim().substring(6);
                var rnet = com.realterra.worldgen.placement.WiredMasks.rivers(level.getChunkSource().randomState());
                int[] o = findBiome(level, id), f = null;
                int want = com.realterra.worldgen.biome.CellLayout.index(id);
                if (rnet != null && o != null) {
                    int G = com.realterra.worldgen.water.RiverNetwork.G;
                    double best = Double.MAX_VALUE, thr = com.realterra.worldgen.water.RiverNetwork.CONFIG.threshold;
                    for (long i = Math.floorDiv(o[0] - 5000, G); i <= Math.floorDiv(o[0] + 5000, G); i++)
                        for (long j = Math.floorDiv(o[1] - 5000, G); j <= Math.floorDiv(o[1] + 5000, G); j++) {
                            var n = rnet.node(i, j);
                            if (n.down() < 0 || n.acc() < thr || n.biome() != want) continue;
                            var d = rnet.node(n.di(), n.dj());
                            if (d.biome() != want) continue;
                            double dist = Math.hypot(n.x() - o[0], n.z() - o[1]);
                            if (dist < best) { best = dist; f = new int[]{(int) ((n.x() + d.x()) / 2), (int) ((n.z() + d.z()) / 2)}; }
                        }
                }
                rep.printf("River in %s: %s%n", id, f == null ? "none within 5000 blocks of the located biome" : "at " + f[0] + "," + f[1]);
                if (f != null) centers.add(f);
                continue;
            }
            if (c.trim().equals("canyonriver")) {
                // the Colorado canyon river: a column under the river level (Y 79) with canyon floor 8 blocks to both sides
                var h = WorldMaps.findHeight(level.getChunkSource().randomState().router());
                var src = level.getChunkSource().getGenerator().getBiomeSource();
                var sampler = level.getChunkSource().randomState().sampler();
                java.util.function.BiFunction<Integer, Integer, Double> ht = (x, z) -> h.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 0, z));
                int[] f = null, o = findBiome(level, "realterra:colorado_plateau");
                search:
                for (int r = 0; o != null && r <= 1600; r += 8)
                    for (int a = o[0] - r; a <= o[0] + r; a += 8) for (int b = o[1] - r; b <= o[1] + r; b += 8) {
                        if (Math.max(Math.abs(a - o[0]), Math.abs(b - o[1])) != r) continue;
                        double y = ht.apply(a, b);
                        if (y > 78.5 || y < 70) continue;
                        if (!(ht.apply(a + 8, b) > 79.5 && ht.apply(a - 8, b) > 79.5 || ht.apply(a, b + 8) > 79.5 && ht.apply(a, b - 8) > 79.5)) continue;
                        if (!src.getNoiseBiome(a >> 2, 80 >> 2, b >> 2, sampler).unwrapKey().map(k -> k.location().getPath().equals("colorado_plateau")).orElse(false)) continue;
                        f = new int[]{a, b};
                        break search;
                    }
                rep.printf("Colorado canyon river: %s%n", f == null ? "none within 1600 blocks of the biome" : "at " + f[0] + "," + f[1]);
                if (f != null) centers.add(f);
                continue;
            }
            if (c.trim().equals("bluehole")) {
                int[] f = findBlueHole(level);
                rep.printf("Great Blue Hole shaft: %s%n", f == null ? "none within 30000 blocks" : "at " + f[0] + "," + f[1] + " radius " + f[2]);
                if (f != null) centers.add(new int[]{f[0], f[1]});
                continue;
            }
            if (c.trim().equals("peak")) {
                int[] pk = findPeak(level);
                rep.printf("Highest base terrain within 6000 blocks: %d,%d (Y %d)%n", pk[0], pk[1], pk[2]);
                centers.add(new int[]{pk[0], pk[1]});
                continue;
            }
            String[] p = c.split(",");
            centers.add(new int[]{Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim())});
        }
        ServerChunkCache cache = level.getChunkSource();
        Set<ResourceKey<Block>> notWhitelisted = new TreeSet<>(Comparator.comparing(k -> k.location().toString()));
        long totalNanos = 0;
        int totalChunks = 0;
        for (int[] c : centers) {
            int cx = c[0] >> 4, cz = c[1] >> 4;
            long t0 = System.nanoTime();
            List<CompletableFuture<?>> futures = new ArrayList<>();
            List<ChunkPos> order = new ArrayList<>();
            for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) order.add(new ChunkPos(cx + dx, cz + dz));
            int batch = 256;
            for (int i = 0; i < order.size(); i += batch) {
                futures.clear();
                for (ChunkPos p : order.subList(i, Math.min(order.size(), i + batch))) futures.add(cache.getChunkFuture(p.x, p.z, ChunkStatus.FULL, true));
                CompletableFuture<Void> all = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
                long deadline = System.nanoTime() + 300_000_000_000L;
                while (!all.isDone()) {
                    if (!cache.pollTask()) LockSupport.parkNanos(200_000);
                    if (System.nanoTime() > deadline) throw new IllegalStateException("chunk batch did not finish in 5 minutes (generation error? see log)");
                }
                cache.tick(() -> true, true);
            }
            long nanos = System.nanoTime() - t0;
            totalNanos += nanos;
            totalChunks += order.size();
            rep.printf("%nArea around %d,%d: %d chunks in %.1fs (%.1f ms/chunk)%n", c[0], c[1], order.size(), nanos / 1e9, nanos / 1e6 / order.size());
            rep.printf("  column-cache wirings so far %d; heap used %d MB%n", com.realterra.worldgen.density.ColumnCache.WIRINGS.get(),
                    (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) >> 20);
            scan(level, order, rep, out, "area_" + c[0] + "_" + c[1], notWhitelisted);
            glowCheck(level, order, rep);
            brineCheck(level, order, rep);
            carryOverCheck(level, order, rep);
            vegetationCheck(level, order, rep);
            geologyCheck(level, order, rep);
            streamCheck(level, order, rep);
            riverCheck(level, c[0], c[1], order, rep);
            riverMap(level, c[0], c[1], out, rep);
            double[] co = caveOpenings(level, cx, cz, radius);
            rep.printf("  cave openings: %.0f sky-lit cave voxels, %.0f columns, %.1f entrances per km^2%n", co[0], co[1], co[2]);
            int[] sd = SHORE_DIRS.get(c[0] + "," + c[1]);
            if (sd != null) {
                // the generated beach: top block and biome every 2 blocks towards the sea
                StringBuilder sb = new StringBuilder("  beach blocks to the sea (three profiles 40 blocks apart along the coast):");
                for (int side : new int[]{-40, 0, 40})
                for (int k = -8; k <= 24; k += 2) {
                    int px = c[0] + sd[0] * k + sd[1] * side, pz = c[1] + sd[1] * k + sd[0] * side;
                    if (k == -8) sb.append(String.format("%n   profile at %+d:", side));
                    int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, px, pz) - 1;
                    BlockPos bp = new BlockPos(px, y, pz);
                    sb.append(String.format("%n    %+d: y %d %s [%s]", k, y, net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(bp).getBlock()).getPath(),
                            level.getBiome(bp.above()).unwrapKey().map(r -> r.location().getPath()).orElse("?")));
                }
                rep.println(sb);
            }
            villagerCheck(level, order, rep);
            String am = System.getProperty("realterra.selftest.areamap", "");
            if (!am.isBlank()) {
                String[] p = am.split(":");
                var res = WorldMaps.render(level, c[0], c[1], Integer.parseInt(p[0]), Integer.parseInt(p[1]), out, "area_" + c[0] + "_" + c[1] + "_map");
                rep.printf("  map %s around it: height %.0f..%.0f -> %s%n", am, res.minH(), res.maxH(), res.heightPng().getFileName());
            }
        }
        snowSlabCheck(level, centers, rep);
        baseHeightCheck(level, centers, rep);
        { var ls = com.realterra.worldgen.density.Landmarks.STATS; rep.printf("Landmarks (B13): candidates by outcome: no landmark biome %d, near the biome edge %d, river %d, ground %d, placed %d; placed so far %s%n", ls.get(0), ls.get(1), ls.get(2), ls.get(3), ls.get(4), com.realterra.worldgen.density.Landmarks.PLACED); }
        { rep.printf("Sagano corridors (B14): path columns %d, ford columns %d (path over water skipped: sea level %d, deeper than 4 %d, cascade step %d), clearings %d%n", com.realterra.worldgen.feature.BambooGroveFeature.PATH_COLS.get(), com.realterra.worldgen.feature.BambooGroveFeature.FORDS.get(), com.realterra.worldgen.feature.BambooGroveFeature.FORD_SEA.get(), com.realterra.worldgen.feature.BambooGroveFeature.FORD_DEEP.get(), com.realterra.worldgen.feature.BambooGroveFeature.FORD_STEP.get(), com.realterra.worldgen.feature.BambooGroveFeature.CLEARINGS.get()); }
        { var bs = com.realterra.worldgen.water.RiverCarve.BUTTE_STATS; rep.printf("Canyon buttes (B12): candidates by outcome: chance %d, not in a canyon %d, no room %d, too low %d, too wide %d, placed %d; first placed %s%n", bs.get(0), bs.get(1), bs.get(2), bs.get(3), bs.get(4), bs.get(5), com.realterra.worldgen.water.RiverCarve.BUTTE_PLACED); }
        slabSeatCheck(level, rep);
        templateCheck(level, out, rep);
        String bench = System.getProperty("realterra.selftest.bench", "");
        if (!bench.isBlank()) benchmark(level.getServer(), bench, rep);
        rep.printf("%nTotal: %d chunks, %.1f ms/chunk%n", totalChunks, totalNanos / 1e6 / Math.max(1, totalChunks));
        Runtime rt = Runtime.getRuntime();
        rep.printf("Column caches made by seed wiring: %d (about one set per world expected); heap used %d MB of %d MB%n",
                com.realterra.worldgen.density.ColumnCache.WIRINGS.get(), (rt.totalMemory() - rt.freeMemory()) >> 20, rt.maxMemory() >> 20);
        rep.printf("Blocks outside #realterra:generation_whitelist: %s%n", notWhitelisted.isEmpty() ? "none" : notWhitelisted);
        rep.close();
        RealTerra.LOGGER.info("Self test written to {}", out.toAbsolutePath());
    }

    /**
     * Round 1 checks of the cell layout: /locate time and distance for every cell biome (vanilla's /locate search:
     * radius 6400, step 32), same-biome neighbours, and distinct biomes along 3000-block walks.
     */
    /** B10: the fast getBaseHeight start (BaseHeightScanMixin) must give the same heights as the full top-down scan. */
    /** B13: the landmarks density function of the router, or null. */
    static com.realterra.worldgen.density.Landmarks landmarks(ServerLevel level) {
        com.realterra.worldgen.density.Landmarks[] out = new com.realterra.worldgen.density.Landmarks[1];
        level.getChunkSource().randomState().router().finalDensity().mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> {
            if (f instanceof com.realterra.worldgen.density.Landmarks l && out[0] == null) out[0] = l;
            return f;
        });
        return out[0];
    }

    /** B13: centre of the nearest placed landmark of biome id, spiralling over the landmark grid from 0,0. */
    /**
     * B16: for a 3D landmark (arch, bridge), the solid runs of the final density along its axis, so the opening under
     * an arch or a bridge deck can be checked without a picture: "u:[from-to]..." every 4 blocks.
     */
    static void landmarkProfile(ServerLevel level, int[] at, PrintWriter rep) {
        var lm = landmarks(level);
        if (lm == null) return;
        double g = com.realterra.worldgen.density.Landmarks.CONFIG.grid;
        var s = lm.site((long) Math.floor(at[0] / g), (long) Math.floor(at[1] / g));
        if (s == null || !java.util.Set.of("arch", "sea_arch", "bridge").contains(s.def().shape)) return;
        var fd = level.getChunkSource().randomState().router().finalDensity();
        double ca = Math.cos(s.r3() * Math.PI), sa = Math.sin(s.r3() * Math.PI);
        int lo = (int) s.ground() - 6, hi = (int) (Math.max(s.ground(), 60) + s.def().height + 8);
        double reach = s.def().radius + s.def().width + 4;
        StringBuilder sb = new StringBuilder();
        int openings = 0;
        for (double u = -reach; u <= reach; u += 4) {
            int x = (int) Math.floor(s.x() + u * ca), z = (int) Math.floor(s.z() + u * sa);
            sb.append(String.format(" %+d:", (int) u));
            int runStart = Integer.MIN_VALUE, runs = 0;
            for (int y = lo; y <= hi + 1; y++) {
                boolean solid = y <= hi && fd.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, y, z)) > 0;
                if (solid && runStart == Integer.MIN_VALUE) runStart = y;
                if (!solid && runStart != Integer.MIN_VALUE) { sb.append('[').append(runStart).append('-').append(y - 1).append(']'); runStart = Integer.MIN_VALUE; runs++; }
            }
            if (runs >= 2) openings++;
        }
        rep.printf("  3D landmark %s at %d,%d (ground %.0f, axis %.0f deg): columns with an opening under rock %d; solid runs along the axis:%s%n",
                s.def().shape, (int) s.x(), (int) s.z(), s.ground(), s.r3() * 180, openings, sb);
    }

    static int[] findLandmark(ServerLevel level, String id) {
        String shape = null;                                  // B16: landmark:<biome>/<shape> picks one of a biome's landmarks
        if (id.contains("/")) { shape = id.substring(id.indexOf('/') + 1); id = id.substring(0, id.indexOf('/')); }
        var lm = landmarks(level);
        if (lm == null) return null;
        for (int ring = 0; ring <= 40; ring++)
            for (long a = -ring; a <= ring; a++) for (long b = -ring; b <= ring; b++) {
                if (Math.max(Math.abs(a), Math.abs(b)) != ring) continue;
                var s = lm.site(a, b);
                if (s != null && s.def().biome.equals(id) && (shape == null || shape.equals(s.def().shape))) return new int[]{(int) s.x(), (int) s.z()};
            }
        return null;
    }

    private static void baseHeightCheck(ServerLevel level, List<int[]> centers, PrintWriter rep) {
        var gen = level.getChunkSource().getGenerator();
        var rs = level.getChunkSource().randomState();
        var h = com.realterra.worldgen.placement.WiredMasks.heightOrNull(rs);
        if (h == null) { rep.println("Base height fast scan: not a RealTerra router"); return; }
        int n = 0, bad = 0; double over = -1e9; String worst = "";
        java.util.List<Integer> estErr = new java.util.ArrayList<>(); int estBig = 0, estExact = 0;
        long tFast = 0, tFull = 0;
        java.util.Random r = new java.util.Random(77);
        for (int[] c : centers) for (int k = 0; k < 300; k++) {
            int x = c[0] + r.nextInt(1200) - 600, z = c[1] + r.nextInt(1200) - 600;
            for (var type : new net.minecraft.world.level.levelgen.Heightmap.Types[]{
                    net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG}) {
                long t0 = System.nanoTime();
                int fast = gen.getBaseHeight(x, z, type, level, rs);
                long t1 = System.nanoTime();
                com.realterra.worldgen.BaseHeightScan.FULL_SCAN.set(true);
                int full;
                try { full = gen.getBaseHeight(x, z, type, level, rs); }
                finally { com.realterra.worldgen.BaseHeightScan.FULL_SCAN.set(false); }
                long t2 = System.nanoTime();
                tFast += t1 - t0; tFull += t2 - t1; n++;
                double est = Math.max(com.realterra.worldgen.placement.WiredMasks.groundTop(rs, x, z, 4), level.getSeaLevel());
                if (full - est > over) { over = full - est; worst = x + "," + z; }
                Integer e2d = com.realterra.worldgen.BaseHeightScan.estimate(rs, type, x, z, level.getSeaLevel());
                if (e2d == null) { estErr.add(0); estExact++; }
                else { int d = Math.abs(e2d - full); estErr.add(d);
                    if (d > 16 && estBig++ < 8) rep.printf("  2D estimate off by %d at %d,%d %s: estimate %d, exact %d, biome %s%n", e2d - full, x, z, type, e2d, full,
                            level.getChunkSource().getGenerator().getBiomeSource().getNoiseBiome(x >> 2, full >> 2, z >> 2, rs.sampler()).unwrapKey().map(rk -> rk.location().getPath()).orElse("?")); }
                if (fast != full) { bad++; if (bad <= 5) rep.printf("  base height mismatch at %d,%d %s: fast %d, full %d (2D estimate %.1f)%n", x, z, type, fast, full, est); }
            }
        }
        estErr.sort(null);
        if (!estErr.isEmpty()) rep.printf("Streams Reflowing 2D height estimate (B10): %d queries (%d inside karst towers answered exactly), |answer - exact| median %d, p90 %d, p99 %d, max %d blocks; %.1f%% within 2 blocks%n",
                estErr.size(), estExact, estErr.get(estErr.size() / 2), estErr.get(estErr.size() * 9 / 10), estErr.get(estErr.size() * 99 / 100), estErr.get(estErr.size() - 1),
                100.0 * estErr.stream().filter(d -> d <= 2).count() / estErr.size());
        // B10 noise fill limit: no solid density at noise-cell corners above the cut (max(ground top, sea) + margin)
        var fd = rs.router().finalDensity();
        int corners = 0, solid = 0; String firstSolid = "";
        for (int[] c : centers) for (int k = 0; k < 150; k++) {
            int x = Math.floorDiv(c[0] + r.nextInt(1200) - 600, 4) * 4, z = Math.floorDiv(c[1] + r.nextInt(1200) - 600, 4) * 4;
            double cut = Math.max(com.realterra.worldgen.placement.WiredMasks.groundTop(rs, x, z, 4), level.getSeaLevel()) + com.realterra.worldgen.BaseHeightScan.MARGIN;
            for (int y = Math.floorDiv((int) Math.ceil(cut), 8) * 8; y <= Math.min(1016, cut + 240); y += 8) {
                corners++;
                if (fd.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, y, z)) > 0) {
                    if (solid++ == 0) firstSolid = x + "," + y + "," + z;
                }
            }
        }
        rep.printf("Noise fill limit (B10): %d cell corners above the cut checked, %d solid%s%n", corners, solid, solid > 0 ? " (first at " + firstSolid + ")" : "");
        // timing on cold columns: fast and full each on their own fresh set (the comparison above warms the caches)
        long tf = 0, tF = 0; int m = 0;
        for (int[] c : centers) for (int k = 0; k < 100; k++) {
            int x = c[0] + 2000 + r.nextInt(1200), z = c[1] + 2000 + r.nextInt(1200);
            long t0 = System.nanoTime();
            gen.getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, rs);
            long t1 = System.nanoTime();
            com.realterra.worldgen.BaseHeightScan.FULL_SCAN.set(true);
            try { gen.getBaseHeight(x + 3001, z - 3001, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, rs); }
            finally { com.realterra.worldgen.BaseHeightScan.FULL_SCAN.set(false); }
            long t2 = System.nanoTime();
            tf += t1 - t0; tF += t2 - t1; m++;
        }
        tFast = tf; tFull = tF;
        rep.printf("Base height fast scan (B10): %d queries, %d mismatches; highest ground above max(2D height, sea) %.1f blocks at %s (margin %d, fast starts %d); cold-column time fast %.3f ms, full %.3f ms per query%n",
                n, bad, over, worst, com.realterra.worldgen.BaseHeightScan.MARGIN, com.realterra.worldgen.BaseHeightScan.FAST.get(), tFast / 1e6 / m, tFull / 1e6 / m);
    }

    private static void cellChecks(ServerLevel level, PrintWriter rep) {
        var src = level.getChunkSource().getGenerator().getBiomeSource();
        var sampler = level.getChunkSource().randomState().sampler();
        var cfg = com.realterra.worldgen.biome.CellLayout.CONFIG;
        net.minecraft.world.level.biome.BiomeSource inner = src instanceof com.realterra.worldgen.biome.SubBiomeSource s ? s.parent() : src;
        if (!(inner instanceof com.realterra.worldgen.biome.CellBiomeSource cells)) { rep.println("Cell checks: biome source is not realterra:cells"); return; }
        var layout = cells.layout(sampler);
        var reg = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        rep.printf("%n/locate biome from 0,0 (radius 6400, step 32):%n");
        double worst = 0, total = 0;
        int missing = 0;
        for (var e : cfg.biomes) {
            var key = ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, net.minecraft.resources.ResourceLocation.parse(e.id));
            var holder = reg.getHolderOrThrow(key);
            long t0 = System.nanoTime();
            var found = src.findClosestBiome3d(new net.minecraft.core.BlockPos(0, 64, 0), 6400, 32, 64, b -> b.is(key), sampler, level);
            double ms = (System.nanoTime() - t0) / 1e6;
            worst = Math.max(worst, ms); total += ms;
            if (found == null) missing++;
            rep.printf("  %-44s %s  %.0f ms%n", e.id, found == null ? "NOT FOUND" : String.format("%6d blocks (at %d,%d)", (int) Math.sqrt(found.getFirst().distSqr(new net.minecraft.core.BlockPos(0, found.getFirst().getY(), 0))), found.getFirst().getX(), found.getFirst().getZ()), ms);
            if (found != null) LOCATED.put(e.id, new int[]{found.getFirst().getX(), found.getFirst().getZ()});
        }
        rep.printf("  not found: %d; slowest %.0f ms, mean %.0f ms%n", missing, worst, total / cfg.biomes.size());
        // same-biome neighbours: neighbouring sample points in different cells of one grid with the same biome
        long pairs = 0, same = 0;
        int half = 10000, step = 16;
        for (int g = 0; g < 2; g++) for (int x = -half; x < half; x += step) {
            long[] prev = null;
            for (int z = -half; z < half; z += step) {
                long[] c = layout.cellAt(g, x, z);
                long[] r = layout.cellAt(g, x + step, z);
                if (prev != null && (prev[0] != c[0] || prev[1] != c[1])) { pairs++; if (prev[2] == c[2] && same++ < 5) sameAt(rep, layout, g, prev, c, x, z); }
                if (r[0] != c[0] || r[1] != c[1]) { pairs++; if (r[2] == c[2] && same++ < 5) sameAt(rep, layout, g, r, c, x, z); }
                prev = c;
            }
        }
        rep.printf("Cell borders sampled over 20000x20000 (land and ocean grids): %d, between two cells of one biome: %d%n", pairs, same);
        // Round 2 (Part B 1.1, A9): 25,000-block transects at many origins and angles over 60k x 60k, ocean and
        // polar included: how many climate bands each crosses
        var rnd = new java.util.Random(level.getSeed());
        int transects = 2000, three = 0;
        int[] hist = new int[6];
        for (int w = 0; w < transects; w++) {
            double x0 = rnd.nextInt(60000) - 30000, z0 = rnd.nextInt(60000) - 30000, a = rnd.nextDouble() * Math.PI * 2;
            int seen = 0;
            for (int d = 0; d <= 25000; d += 200) {
                double x = x0 + d * Math.cos(a), z = z0 + d * Math.sin(a);
                double h = layout.height.compute(new DensityFunction.SinglePointContext((int) x, 0, (int) z));
                seen |= 1 << layout.bandAtPoint(x, z, h);
            }
            int n = Integer.bitCount(seen);
            hist[n]++;
            if (n >= 3) three++;
        }
        rep.printf("25000-block transects (%d, random start in 60000x60000, random angle): crossing 3+ climate bands %.1f%%; bands crossed 1:%d 2:%d 3:%d 4:%d 5:%d%n",
                transects, 100.0 * three / transects, hist[1], hist[2], hist[3], hist[4], hist[5]);
        islandCheck(layout, level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("realterra-selftest"), rep);
        // band map and continent sizes (60k x 60k, 96 blocks per pixel)
        try {
            int size = 60000, bstep = 96, px = size / bstep;
            var img = new java.awt.image.BufferedImage(px, px, java.awt.image.BufferedImage.TYPE_INT_RGB);
            int[] colors = {0xE8F4FF, 0x5C8FA8, 0x5FA85C, 0xD9A55B, 0x2E7D32};
            String[][] land = new String[px][px];
            long[] bandCount = new long[5];
            for (int i = 0; i < px; i++) for (int j = 0; j < px; j++) {
                int x = -size / 2 + i * bstep, z = -size / 2 + j * bstep;
                double h = layout.height.compute(new DensityFunction.SinglePointContext(x, 0, z));
                int band = layout.bandAtPoint(x, z, h);
                boolean isLand = h >= 63;
                if (isLand) bandCount[band]++;
                int c = colors[band];
                if (!isLand) c = ((c >> 16 & 255) / 3 << 16) | ((c >> 8 & 255) / 3 << 8) | ((c & 255) / 2 + 60);
                img.setRGB(i, j, c);
                land[i][j] = isLand ? "land" : "sea";
            }
            javax.imageio.ImageIO.write(img, "png", level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                    .resolve("realterra-selftest").resolve("bands_60000.png").toFile());
            long tot = java.util.Arrays.stream(bandCount).sum();
            rep.printf("Land by climate band over 60000x60000: polar %.0f%%, cold %.0f%%, temperate %.0f%%, arid %.0f%%, tropical %.0f%% -> bands_60000.png%n",
                    100.0 * bandCount[0] / tot, 100.0 * bandCount[1] / tot, 100.0 * bandCount[2] / tot, 100.0 * bandCount[3] / tot, 100.0 * bandCount[4] / tot);
            var regions = WorldMaps.regionSizes(land, bstep);
            for (String k : new String[]{"land", "sea"}) {
                var l = regions.getOrDefault(k, new ArrayList<>());
                l.sort(java.util.Comparator.comparingDouble(v -> v[0]));
                // the biggest few (continents / oceans), as equivalent diameters
                StringBuilder sb = new StringBuilder();
                for (int q = Math.max(0, l.size() - 8); q < l.size(); q++) sb.append(String.format(" %.0f", l.get(q)[0]));
                long big = l.stream().filter(v -> v[0] >= 2000).count();
                rep.printf("  %s regions not touching the map edge: %d (%d of 2000+ blocks across); largest (equal-area diameter):%s%n", k, l.size(), big, sb);
            }
        } catch (java.io.IOException ex) {
            rep.println("band map failed: " + ex);
        }
    }

    /** Glowing blocks (light emission above 0, this mod's): block light at them and 3 blocks away (F3 "block light"). */
    /**
     * Round 2 islands (Part B 1.10): per 20000x20000 block of the 60k map, its ocean share and the islands in it by type
     * (atolls: the maldivian_atolls ocean cells, each one atoll group of 1-4 rings). Target: 3-6+ islands of some type
     * in every large ocean area.
     */
    private static void islandCheck(com.realterra.worldgen.biome.CellLayout layout, java.nio.file.Path OUT, PrintWriter rep) {
        var f = com.realterra.worldgen.island.IslandField.get(layout.seed);
        if (f == null) { rep.println("Islands: island field not active (RT_NOISLANDS or no islands function)"); return; }
        int atoll = com.realterra.worldgen.biome.CellLayout.index("realterra:maldivian_atolls");
        double sea = com.realterra.worldgen.TerrainConstants.SEA_LEVEL;
        rep.printf("Islands per 20000x20000 block of the 60k map (ocean share from the base height):%n");
        int[] total = new int[5];
        int bigOcean = 0, bigOceanOk = 0;
        for (int bx = -30000; bx < 30000; bx += 20000) for (int bz = -30000; bz < 30000; bz += 20000) {
            int ocean = 0, n = 0;
            java.util.Set<Long> atollCells = new java.util.HashSet<>();
            for (int x = bx + 200; x < bx + 20000; x += 400) for (int z = bz + 200; z < bz + 20000; z += 400) {
                n++;
                double h = layout.height.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 0, z));
                if (h < sea) {
                    ocean++;
                    long[] c = layout.cellAt(1, x, z);
                    if (c[2] == atoll) atollCells.add(c[0] * 0x1F1F1F1FL ^ c[1]);
                }
            }
            int[] cnt = new int[5];
            for (var s : f.within(bx + 10000, bz + 10000, 14200, true)) {
                if (s.x() < bx || s.x() >= bx + 20000 || s.z() < bz || s.z() >= bz + 20000) continue;
                cnt[s.type()]++;
            }
            cnt[4] = atollCells.size();
            for (int k = 0; k < 5; k++) total[k] += cnt[k];
            double share = (double) ocean / n;
            int islands = cnt[0] + cnt[1] + cnt[2] + cnt[4];
            if (share > 0.6) { bigOcean++; if (islands >= 3) bigOceanOk++; }
            rep.printf("  block %6d,%6d: ocean %3.0f%%; socotra %d, azores %d, aeolian %d, atoll groups %d (larger islands %d); rocky islets %d%n",
                    bx, bz, 100 * share, cnt[0], cnt[1], cnt[2], cnt[4], islands, cnt[3]);
        }
        rep.printf("  total: socotra %d, azores %d, aeolian %d, atoll groups %d, rocky islets %d; blocks over 60%% ocean with 3+ larger islands: %d of %d%n",
                total[0], total[1], total[2], total[4], total[3], bigOceanOk, bigOcean);
        // one whole island of each type, top down: base height shaded (sea by depth, land by height)
        for (int type = 0; type < 3; type++) {
            com.realterra.worldgen.island.IslandField.Island best = null;
            for (var s : f.within(0, 0, 30000, false)) if (s.type() == type && (best == null || Math.hypot(s.x(), s.z()) < Math.hypot(best.x(), best.z()))) best = s;
            if (best == null) continue;
            int half = (int) (best.r() * 1.8 + 200), bpp = Math.max(2, half / 300);
            int px = 2 * half / bpp;
            var img = new java.awt.image.BufferedImage(px, px, java.awt.image.BufferedImage.TYPE_INT_RGB);
            for (int i = 0; i < px; i++) for (int j = 0; j < px; j++) {
                int x = (int) best.x() - half + i * bpp, z = (int) best.z() - half + j * bpp;
                double h = layout.height.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 0, z));
                int c;
                if (h < sea) { int d = (int) Math.min(200, sea - h); c = (20 << 16) | ((60 + 100 - d / 2) << 8) | (230 - d / 2); }
                else { int e = (int) Math.min(255, (h - sea) * 1.2); c = ((60 + e * 3 / 4) << 16) | ((150 - e / 3 + e / 4) << 8) | (50 + e / 2); }
                img.setRGB(i, j, c);
            }
            try {
                java.nio.file.Path p = OUT.resolve("island_" + com.realterra.worldgen.island.IslandField.NAMES[type] + "_" + (int) best.x() + "_" + (int) best.z() + ".png");
                javax.imageio.ImageIO.write(img, "png", p.toFile());
                rep.printf("  island map %s: radius %.0f, height %.0f, %d blocks per pixel%n", p.getFileName(), best.r(), best.height(), bpp);
            } catch (java.io.IOException ex) { rep.println("  island map failed: " + ex); }
        }
    }

    /** Spec Part B 1.9: brine pool blocks (mussel bed, tuff of the ring and basin floor) with water or air under them. */
    /**
     * Spec Part B 1.11 carry-over checks in a test area: sargassum mats lie flat on the water surface (water under,
     * air over, at sea level); Maranhao dune relief (sand surface highest minus lowest above sea level); water features
     * by biome (water above sea level in hot spring, geyser, travertine and lagoon biomes).
     */
    private static void carryOverCheck(ServerLevel level, List<ChunkPos> chunks, PrintWriter rep) {
        Block sarg = com.realterra.block.RealTerraBlocks.get("sargassum");
        int mats = 0, flat = 0, duneCols = 0, duneLo = Integer.MAX_VALUE, duneHi = Integer.MIN_VALUE;
        java.util.Map<String, Integer> featureWater = new java.util.TreeMap<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int sea = TerrainConstants.SEA_LEVEL;
        for (ChunkPos cp : chunks) for (int x = cp.getMinBlockX(); x <= cp.getMaxBlockX(); x++) for (int z = cp.getMinBlockZ(); z <= cp.getMaxBlockZ(); z++) {
            int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            BlockState st = level.getBlockState(p.set(x, top, z));
            if (st.is(sarg)) {
                mats++;
                // water fills up to sea level - 1; a flat mat lies in the first air layer above it, like a lily pad
                if (top == sea && level.getBlockState(p.set(x, top - 1, z)).is(Blocks.WATER)) flat++;
            }
            String b = level.getBiome(p.set(x, top, z)).unwrapKey().map(k -> k.location().getPath()).orElse("");
            if (b.equals("maranhao_dunes") && top > sea && (st.is(Blocks.SAND) || st.getBlock() == com.realterra.block.RealTerraBlocks.get("white_sand"))) {
                duneCols++; duneLo = Math.min(duneLo, top); duneHi = Math.max(duneHi, top);
            }
            if (top >= sea && st.is(Blocks.WATER) && (b.contains("hot_spring") || b.contains("geyser") || b.contains("travertine") || b.contains("lagoon") || b.contains("maranhao")))
                featureWater.merge(b, 1, Integer::sum);
        }
        if (mats > 0) rep.printf("  sargassum: %d mats on top, %d flat on the sea surface (water under, at sea level)%n", mats, flat);
        if (duneCols > 0) rep.printf("  maranhao dunes: %d sand columns above sea level, surface %d..%d (relief %d; spec 10-40)%n", duneCols, duneLo, duneHi, duneHi - duneLo);
        if (!featureWater.isEmpty()) rep.printf("  water-feature biomes, water columns at sea level or above: %s%n", featureWater);
    }

    /**
     * Spec Part B 6 (B5): trees, rocks and logs in a test area. Trunk bases are upright wood with no wood under it;
     * a floating base has air, water or leaves under it. Rock blocks: palette blocks standing above the ground
     * heightmap is not measurable afterwards, so rocks are counted by the marker-free check (no wool) only.
     */
    private static void vegetationCheck(ServerLevel level, List<ChunkPos> chunks, PrintWriter rep) {
        // Wood is gathered per column from the surface down through air, leaves, plants, water and wood to the first
        // other block (the ground). Wood blocks joined in 26 directions form one tree or log; it is grounded when any
        // of its wood stands on the ground (or is buried in it). A tree cut by the test area border counts as is.
        int leaves = 0, wool = 0;
        java.util.Set<Long> wood = new java.util.HashSet<>(), grounded = new java.util.HashSet<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (ChunkPos cp : chunks) for (int x = cp.getMinBlockX(); x <= cp.getMaxBlockX(); x++) for (int z = cp.getMinBlockZ(); z <= cp.getMaxBlockZ(); z++) {
            int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
            for (int y = top; y > level.getMinBuildHeight(); y--) {
                BlockState st = level.getBlockState(p.set(x, y, z));
                if (st.is(Blocks.WHITE_WOOL) || st.is(Blocks.LIGHT_GRAY_WOOL) || st.is(Blocks.GRAY_WOOL) || st.is(Blocks.GREEN_WOOL) || st.is(Blocks.STRIPPED_OAK_WOOD)
                        || st.is(Blocks.CUT_RED_SANDSTONE_SLAB) || st.is(Blocks.SMOOTH_STONE_SLAB)) wool++;
                if (st.is(net.minecraft.tags.BlockTags.LEAVES)) { leaves++; continue; }
                if (st.is(net.minecraft.tags.BlockTags.LOGS)) { wood.add(BlockPos.asLong(x, y, z)); continue; }
                if (st.isAir() || !st.getFluidState().isEmpty() || !st.blocksMotion()) continue;
                // the ground: wood right above it (or buried just in it) grounds its tree
                if (wood.contains(BlockPos.asLong(x, y + 1, z))) grounded.add(BlockPos.asLong(x, y + 1, z));
                for (int d = 1; d <= 3; d++) {   // buried ground_offset layers
                    BlockState in = level.getBlockState(p.set(x, y - d, z));
                    if (in.is(net.minecraft.tags.BlockTags.LOGS)) grounded.add(BlockPos.asLong(x, y + 1, z)); else break;
                }
                break;
            }
        }
        int trees = 0, floating = 0, floatEdge = 0, biggest = 0; String first = null;
        List<String> examples = new ArrayList<>();
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (ChunkPos cp : chunks) {
            minX = Math.min(minX, cp.getMinBlockX()); minZ = Math.min(minZ, cp.getMinBlockZ());
            maxX = Math.max(maxX, cp.getMaxBlockX()); maxZ = Math.max(maxZ, cp.getMaxBlockZ());
        }
        java.util.Set<Long> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<Long> q = new java.util.ArrayDeque<>();
        for (long start : wood) {
            if (!seen.add(start)) continue;
            boolean ok = false; int n = 0; q.add(start); long low = start;
            while (!q.isEmpty()) {
                long c = q.poll(); n++;
                if (BlockPos.getY(c) < BlockPos.getY(low)) low = c;
                if (grounded.contains(c)) ok = true;
                int cx = BlockPos.getX(c), cy = BlockPos.getY(c), cz = BlockPos.getZ(c);
                for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                    long nb = BlockPos.asLong(cx + dx, cy + dy, cz + dz);
                    if (wood.contains(nb) && seen.add(nb)) q.add(nb);
                }
            }
            trees++; biggest = Math.max(biggest, n);
            if (!ok) {
                floating++;
                int lx = BlockPos.getX(low), ly = BlockPos.getY(low), lz = BlockPos.getZ(low);
                boolean edge = lx - minX < 6 || maxX - lx < 6 || lz - minZ < 6 || maxZ - lz < 6;
                if (edge) floatEdge++;
                else if (examples.size() < 6) examples.add(lx + "," + ly + "," + lz + " " + n + " wood "
                        + BuiltInRegistries.BLOCK.getKey(level.getBlockState(new BlockPos(lx, ly, lz)).getBlock()).getPath() + " on "
                        + BuiltInRegistries.BLOCK.getKey(level.getBlockState(new BlockPos(lx, ly - 1, lz)).getBlock()).getPath());
            }
        }
        rep.printf("  trees and logs: %d wood groups (largest %d blocks), %d floating (no wood on the ground; %d of them within 6 blocks of the area edge, cut by it), %d leaf blocks, %d unswapped marker blocks%n",
                trees, biggest, floating, floatEdge, leaves, wool);
        if (!examples.isEmpty()) rep.println("    floating inside the area: " + String.join("; ", examples));
    }

    /**
     * Spec A9 automatic checks for A4.6-A4.9 (B6) in a test area:
     * gradient step-skips (exposed rock next to exposed rock of the same gradient more than one step apart),
     * isolated accents (an exposed rock block whose 4 neighbours in the face all differ from it), snow on faces
     * steeper than 50 degrees, contour terraces (areas of consecutive 1-block levels on soil, ratio within 0.5-2),
     * and the slope spread on soil-covered ground (standard deviation of the 1-block slope in 16 x 16 windows).
     */
    private static void geologyCheck(ServerLevel level, List<ChunkPos> chunks, PrintWriter rep) {
        // each biome's own cliff gradient (generated with the surface rules: data/realterra/config/rock_gradients.json)
        java.util.Map<String, java.util.List<Block>> byBiome = new java.util.HashMap<>();
        try (var r = level.getServer().getResourceManager().openAsReader(net.minecraft.resources.ResourceLocation.parse("realterra:config/rock_gradients.json"))) {
            var o = com.google.gson.JsonParser.parseReader(r).getAsJsonObject().getAsJsonObject("biomes");
            for (var e : o.entrySet()) {
                java.util.List<Block> l = new java.util.ArrayList<>();
                for (var b : e.getValue().getAsJsonArray()) l.add(BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse(b.getAsString())));
                byBiome.put(e.getKey(), l);
            }
        } catch (Exception e) { rep.println("  geology: no rock_gradients.json (" + e + ")"); }
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (ChunkPos cp : chunks) {
            minX = Math.min(minX, cp.getMinBlockX()); minZ = Math.min(minZ, cp.getMinBlockZ());
            maxX = Math.max(maxX, cp.getMaxBlockX()); maxZ = Math.max(maxZ, cp.getMaxBlockZ());
        }
        int w = maxX - minX + 1, d = maxZ - minZ + 1;
        int[][] top = new int[w][d];
        BlockState[][] topState = new BlockState[w][d];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(), q = new BlockPos.MutableBlockPos();
        for (int i = 0; i < w; i++) for (int j = 0; j < d; j++) {
            top[i][j] = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, minX + i, minZ + j) - 1;
            topState[i][j] = level.getBlockState(p.set(minX + i, top[i][j], minZ + j));
        }
        long pairs = 0, skips = 0, faceBlocks = 0, isolated = 0, snowCols = 0, snowSteep = 0, strataFace = 0;
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int i = 1; i < w - 1; i++) for (int j = 1; j < d - 1; j++) {
            int x = minX + i, z = minZ + j, t = top[i][j];
            // slope at this column from its 4 neighbours (degrees)
            double gx = (top[i + 1][j] - top[i - 1][j]) / 2.0, gz = (top[i][j + 1] - top[i][j - 1]) / 2.0;
            double deg = Math.toDegrees(Math.atan(Math.sqrt(gx * gx + gz * gz)));
            BlockState ts = topState[i][j];
            if (ts.is(Blocks.SNOW) || ts.is(Blocks.SNOW_BLOCK) || ts.is(Blocks.POWDER_SNOW)) { snowCols++; if (deg > 50) snowSteep++; }
            // exposed side faces of this column: blocks from the lowest neighbour top + 1 to this top
            int low = t;
            for (int[] o : dirs) low = Math.min(low, top[i + o[0]][j + o[1]]);
            if (deg < 40 && t - low < 3) continue;   // the gradient paints cliff faces
            String bid = level.getBiome(p.set(x, t, z)).unwrapKey().map(k -> k.location().toString()).orElse("");
            var gl = byBiome.get(bid);
            if (gl == null) { strataFace++; continue; }
            for (int y = Math.max(low + 1, t - 48); y <= t; y++) {
                BlockState st = level.getBlockState(p.set(x, y, z));
                int si = gl.indexOf(st.getBlock());
                if (si < 0) continue;
                faceBlocks++;
                int same = 0, seen = 0;
                for (int[] o : new int[][]{{0, 1, 0}, {0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}}) {
                    BlockState nb = level.getBlockState(q.set(x + o[0], y + o[1], z + o[2]));
                    if (nb.isAir() || !nb.getFluidState().isEmpty()) continue;
                    int ni = gl.indexOf(nb.getBlock());
                    if (ni < 0) continue;
                    seen++;
                    pairs++;
                    if (ni == si) { same++; continue; }
                    if (Math.abs(ni - si) > 1) skips++;
                }
                if (seen >= 3 && same == 0) isolated++;
            }
        }
        // talus size sorting (A4.3): mean distance from the nearest rise of 8+ blocks (steeper than 1.2) for fine
        // (gravel, tuff), cobble (cobblestone, andesite) and toe (mossy cobblestone) fan blocks
        double[] tSum = new double[3]; long[] tN = new long[3]; long[][] bins = new long[3][4];
        int[][] dir8 = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}};
        for (int i = 0; i < w; i++) for (int j = 0; j < d; j++) {
            BlockState ts = topState[i][j];
            int cat = ts.is(Blocks.GRAVEL) || ts.is(Blocks.TUFF) ? 0 : ts.is(Blocks.COBBLESTONE) || ts.is(Blocks.ANDESITE) ? 1 : ts.is(Blocks.MOSSY_COBBLESTONE) ? 2 : -1;
            if (cat < 0) continue;
            double best = Double.MAX_VALUE;
            for (int[] o : dir8) {
                double unit = (o[0] != 0 && o[1] != 0) ? 1.414 : 1.0;
                for (int s2 = 1; s2 <= 40; s2++) {
                    int a = i + o[0] * s2, b = j + o[1] * s2;
                    if (a < 0 || b < 0 || a >= w || b >= d) break;
                    // the foot: the first block that climbs steeper than 1.5 per block, 8+ blocks within 8 blocks out
                    if ((top[a][b] - top[a - o[0]][b - o[1]]) / unit >= 1.5) {
                        int hi2 = top[a][b];
                        for (int t2 = s2 + 1; t2 <= s2 + 8; t2++) {
                            int a2 = i + o[0] * t2, b2 = j + o[1] * t2;
                            if (a2 < 0 || b2 < 0 || a2 >= w || b2 >= d) break;
                            hi2 = Math.max(hi2, top[a2][b2]);
                        }
                        if (hi2 - top[i][j] >= 8) best = Math.min(best, (s2 - 1) * unit);
                        break;
                    }
                }
            }
            if (best == Double.MAX_VALUE) continue;
            tSum[cat] += best; tN[cat]++;
            bins[cat][best < 4 ? 0 : best < 12 ? 1 : best < 24 ? 2 : 3]++;
        }
        rep.printf("  talus sorting (A4.3): mean distance from the cliff foot: fine %.1f (%d cols), cobble %.1f (%d), toe %.1f (%d)%n",
                tN[0] == 0 ? 0 : tSum[0] / tN[0], tN[0], tN[1] == 0 ? 0 : tSum[1] / tN[1], tN[1], tN[2] == 0 ? 0 : tSum[2] / tN[2], tN[2]);
        var tc = com.realterra.worldgen.surface.TalusRule.COUNT; var td = com.realterra.worldgen.surface.TalusRule.DIST;
        rep.printf("    talus rule so far (world): apex %d columns at mean %.1f blocks from the foot, mid %d at %.1f, toe %d at %.1f%n",
                tc.get(0), tc.get(0) == 0 ? 0 : td.get(0) / (double) tc.get(0), tc.get(1), tc.get(1) == 0 ? 0 : td.get(1) / (double) tc.get(1),
                tc.get(2), tc.get(2) == 0 ? 0 : td.get(2) / (double) tc.get(2));
        rep.printf("    by distance 0-4 / 4-12 / 12-24 / 24-40: fine %s, cobble %s, toe %s%n", java.util.Arrays.toString(bins[0]), java.util.Arrays.toString(bins[1]), java.util.Arrays.toString(bins[2]));
        // single-block bumps and pits left on soil (A4.9)
        long soilCols = 0, bumpsLeft = 0;
        for (int i = 1; i < w - 1; i++) for (int j = 1; j < d - 1; j++) {
            BlockState ts = topState[i][j];
            if (!(ts.is(net.minecraft.tags.BlockTags.DIRT) || ts.is(net.minecraft.tags.BlockTags.SAND) || ts.is(Blocks.GRAVEL)) || top[i][j] <= TerrainConstants.SEA_LEVEL) continue;
            soilCols++;
            int t = top[i][j], lo = Math.min(Math.min(top[i - 1][j], top[i + 1][j]), Math.min(top[i][j - 1], top[i][j + 1]));
            int hi = Math.max(Math.max(top[i - 1][j], top[i + 1][j]), Math.max(top[i][j - 1], top[i][j + 1]));
            if (t > hi || t < lo) bumpsLeft++;
        }
        // contours and soil slope on soil-covered ground
        long ratioOk = 0, ratioAll = 0; java.util.List<Double> sds = new java.util.ArrayList<>();
        for (int ci = 0; ci + 16 <= w; ci += 16) for (int cj = 0; cj + 16 <= d; cj += 16) {
            java.util.Map<Integer, Integer> levels = new java.util.TreeMap<>();
            double s1 = 0, s2 = 0; int n = 0;
            for (int i = ci; i < ci + 16; i++) for (int j = cj; j < cj + 16; j++) {
                BlockState ts = topState[i][j];
                boolean soil = ts.is(Blocks.GRASS_BLOCK) || ts.is(Blocks.DIRT) || ts.is(Blocks.PODZOL) || ts.is(Blocks.COARSE_DIRT) || ts.is(Blocks.ROOTED_DIRT)
                        || ts.is(Blocks.MYCELIUM) || ts.is(net.minecraft.tags.BlockTags.DIRT);
                if (!soil || top[i][j] <= TerrainConstants.SEA_LEVEL) continue;
                levels.merge(top[i][j], 1, Integer::sum);
                if (i > 0 && j > 0 && i < w - 1 && j < d - 1) {
                    double gx = (top[i + 1][j] - top[i - 1][j]) / 2.0, gz = (top[i][j + 1] - top[i][j - 1]) / 2.0, sl = Math.sqrt(gx * gx + gz * gz);
                    s1 += sl; s2 += sl * sl; n++;
                }
            }
            if (n >= 128) sds.add(Math.sqrt(Math.max(0, s2 / n - (s1 / n) * (s1 / n))));
            Integer prev = null;
            for (var e : levels.entrySet()) {
                if (prev != null && e.getValue() >= 4 && prev >= 4) {
                    double r = e.getValue() / (double) prev;
                    ratioAll++; if (r >= 0.5 && r <= 2.0) ratioOk++;
                }
                prev = e.getValue();
            }
        }
        java.util.Collections.sort(sds);
        rep.printf("  geology (A4.6-A4.9): %d exposed gradient blocks on faces (40+ deg; %d strata-biome face columns not counted), %d neighbour pairs, %d skip a step (%.2f%%); isolated accents %.2f%%;"
                        + " snow on faces > 50 deg %d of %d snow columns; terrace area ratio within 0.5-2: %d of %d level pairs (%.0f%%); soil slope sd per 16x16 median %.2f (p90 %.2f, %d windows); single-block bumps/pits on soil %d of %d columns (%d removed so far)%n",
                faceBlocks, strataFace, pairs, skips, pairs == 0 ? 0 : 100.0 * skips / pairs, faceBlocks == 0 ? 0 : 100.0 * isolated / faceBlocks, snowSteep, snowCols,
                ratioOk, ratioAll, ratioAll == 0 ? 0 : 100.0 * ratioOk / ratioAll,
                sds.isEmpty() ? 0 : sds.get(sds.size() / 2), sds.isEmpty() ? 0 : sds.get(sds.size() * 9 / 10), sds.size(),
                bumpsLeft, soilCols, com.realterra.worldgen.feature.SlabSmoothingFeature.BUMPS.get());
    }

    /** Spec Part B 6.2 / 6.7 (B5): template problems, counts, and the tree / rock / log galleries rendered from above. */
    private static void templateCheck(ServerLevel level, Path out, PrintWriter rep) {
        var lib = com.realterra.worldgen.template.TemplateLibrary.get(level.getServer().getResourceManager());
        int trees = 0;
        for (var m : lib.trees.values()) for (var l : m.values()) trees += l.size();
        rep.printf("%nTemplates (Part B 6): %d trees in %d folders, %d logs, %d rocks; %d tree variants, %d rock palettes, %d rock biomes; problems: %s%n",
                trees, lib.trees.size(), lib.logs.values().stream().mapToInt(List::size).sum(), lib.rocks.values().stream().mapToInt(List::size).sum(),
                lib.variants.names().size(), lib.rockTypes.palettes.size(), lib.rockTypes.biomes.size(), lib.problems().isEmpty() ? "none" : lib.problems());
        if (!Boolean.parseBoolean(System.getProperty("realterra.selftest.gallery", "false"))) return;
        int gx = 0, gz = 0, y = 330;
        for (String what : new String[]{"trees", "rocks", "logs"}) {
            long t0 = System.nanoTime();
            BlockPos origin = new BlockPos(gx, y, gz);
            var g = TemplateCommands.gallery(level, what, origin);
            int tile = 160, n = 0;
            for (int tz = 0; tz < g.sizeZ(); tz += tile) for (int tx = 0; tx < g.sizeX(); tx += tile) {
                try {
                    IsoRender.render(level, gx + tx + tile / 2, gz + tz + tile / 2, tile, out.resolve("gallery_" + what + "_" + (tz / tile) + "_" + (tx / tile) + ".png"));
                    n++;
                } catch (Exception e) { rep.println("  gallery render failed: " + e); }
            }
            rep.printf("Gallery %s: %d templates, %d x %d blocks at %d,%d,%d, %d tiles (%.1fs) -> gallery_%s_*.png%n", what, g.count(), g.sizeX(), g.sizeZ(),
                    gx, y, gz, n, (System.nanoTime() - t0) / 1e9, what);
            gz += g.sizeZ() + 40;
        }
    }

    private static void brineCheck(ServerLevel level, List<ChunkPos> chunks, PrintWriter rep) {
        Block mussel = com.realterra.block.RealTerraBlocks.get("mussel_bed");
        int blocks = 0, floating = 0, lips = 0;
        String first = null;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (ChunkPos cp : chunks) for (int x = cp.getMinBlockX(); x <= cp.getMaxBlockX(); x++) for (int z = cp.getMinBlockZ(); z <= cp.getMaxBlockZ(); z++) {
            int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, x, z);
            for (int y = top + 4; y >= top - 12; y--) {
                if (!level.getBlockState(p.set(x, y, z)).is(mussel)) continue;
                blocks++;
                BlockState under = level.getBlockState(p.set(x, y - 1, z));
                if (!under.isAir() && !under.is(Blocks.WATER)) continue;
                // a lip overhanging its basin (by design, cave-like rims) has the basin floor within 10 blocks below
                boolean floor = false;
                for (int k = 2; k <= 10 && !floor; k++) { BlockState b = level.getBlockState(p.set(x, y - k, z)); floor = !b.isAir() && !b.is(Blocks.WATER); }
                if (floor) { lips++; continue; }
                floating++; if (first == null) first = x + "," + y + "," + z;
            }
        }
        if (blocks > 0) rep.printf("  brine pools: %d mussel bed blocks, %d overhanging their basin (designed lip), %d floating (nothing within 10 below)%s%n",
                blocks, lips, floating, first == null ? "" : " (first at " + first + ")");
    }

    private static void glowCheck(ServerLevel level, List<ChunkPos> chunks, PrintWriter rep) {
        java.util.Map<String, long[]> stats = new java.util.TreeMap<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (ChunkPos cp : chunks) {
            var ch = level.getChunk(cp.x, cp.z);
            for (int si = 0; si < ch.getSections().length; si++) {
                var sec = ch.getSections()[si];
                if (sec.hasOnlyAir() || !sec.maybeHas(st -> st.getLightEmission() > 0)) continue;
                int by = level.getSectionYFromSectionIndex(si) << 4;
                for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                    var st = sec.getBlockState(x, y, z);
                    if (st.getLightEmission() <= 0) continue;
                    var key = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock());
                    if (!key.getNamespace().equals("realterra")) continue;
                    p.set(cp.getMinBlockX() + x, by + y, cp.getMinBlockZ() + z);
                    long[] a = stats.computeIfAbsent(key.toString(), k -> new long[4]);
                    a[0]++;
                    a[1] += level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, p);
                    a[2] += level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, p.offset(3, 0, 0));
                    a[3] = st.getLightEmission();
                }
            }
        }
        for (var e : stats.entrySet())
            rep.printf("  glow %-40s %6d blocks, emits %d, mean block light at it %.1f, 3 blocks away %.1f%n", e.getKey(),
                    e.getValue()[0], e.getValue()[3], e.getValue()[1] / (double) e.getValue()[0], e.getValue()[2] / (double) e.getValue()[0]);
    }

    /**
     * Round 1, item 3: streams in an area. Counts columns whose top is water above sea level (sea water fills Y <= 62),
     * those of them that Streams Reflowing marked as a stream or river biome, and the connected stream channels
     * (4-connected, at least 24 columns), scaled to 1000x1000 blocks.
     */
    /**
     * Round 2 river network gates (spec A5, A9, Part B 1.4). Network (2000 x 2000 blocks around the area centre):
     * rivers (sources: river nodes with no river flowing in), river nodes, lakes, and every river node traced
     * downstream: it must reach the sea or a lake ("dead ends" otherwise) without its water level ever rising
     * ("uphill links"). Blocks (the generated area): water blocks with air beside or under them ("open water faces",
     * would leak), and flowing water.
     */
    /**
     * River network map, 16,000 blocks square around (cx, cz) at 16 blocks per pixel: node heights (sea blue, land
     * green to brown to white by height), river edges in blue with width by flow, lakes as dark-blue discs, dead-end
     * pits (no lake, no outlet) in red.
     */
    private static void riverMap(ServerLevel level, int cx, int cz, java.nio.file.Path out, PrintWriter rep) throws Exception {
        var rnet = com.realterra.worldgen.placement.WiredMasks.rivers(level.getChunkSource().randomState());
        if (rnet == null) return;
        final int size = 16000, px = 1000, G = com.realterra.worldgen.water.RiverNetwork.G;
        double scale = (double) size / px;
        int x0 = cx - size / 2, z0 = cz - size / 2;
        BufferedImage img = new BufferedImage(px, px, BufferedImage.TYPE_INT_RGB);
        var g = img.createGraphics();
        long i0 = Math.floorDiv(x0, G) - 1, i1 = Math.floorDiv(x0 + size, G) + 1, j0 = Math.floorDiv(z0, G) - 1, j1 = Math.floorDiv(z0 + size, G) + 1;
        double thr = com.realterra.worldgen.water.RiverNetwork.CONFIG.threshold;
        for (long i = i0; i <= i1; i++) for (long j = j0; j <= j1; j++) {
            var n = rnet.node(i, j);
            int c;
            if (n.h() < 63) c = n.h() < 40 ? 0x1B3E78 : 0x2F63B0;
            else {
                double t = Math.min(1, (n.h() - 63) / 400.0);
                int r = (int) (90 + 120 * t), gg = (int) (150 - 30 * t), b = (int) (70 + 60 * t);
                if (n.h() > 360) { r = gg = b = 235; }
                c = (r << 16) | (gg << 8) | b;
            }
            g.setColor(new java.awt.Color(c));
            int sx = (int) ((n.x() - x0) / scale), sz = (int) ((n.z() - z0) / scale);
            int w = (int) Math.ceil(G / scale) + 3;
            g.fillRect(sx - w / 2, sz - w / 2, w, w);
        }
        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        int rivers = 0, lakes = 0, dead = 0;
        for (long i = i0; i <= i1; i++) for (long j = j0; j <= j1; j++) {
            var n = rnet.node(i, j);
            int sx = (int) ((n.x() - x0) / scale), sz = (int) ((n.z() - z0) / scale);
            if (!Double.isNaN(n.lake())) {
                lakes++;
                int r = (int) Math.max(2, Math.min(105, 26 + 5.5 * Math.sqrt(n.acc())) / scale);
                g.setColor(new java.awt.Color(0x0A2A8A));
                g.fillOval(sx - r, sz - r, 2 * r, 2 * r);
            } else if (n.down() == -2 && n.acc() >= thr) {
                dead++;
                g.setColor(java.awt.Color.RED);
                g.fillOval(sx - 3, sz - 3, 6, 6);
            }
            if (n.down() < 0 || n.acc() < thr) continue;
            rivers++;
            var d = rnet.node(n.di(), n.dj());
            float wpx = (float) Math.max(1, com.realterra.worldgen.water.RiverNetwork.width(n.acc()) / scale * 2.5);
            g.setStroke(new java.awt.BasicStroke(wpx, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
            g.setColor(new java.awt.Color(0x1060FF));
            g.drawLine(sx, sz, (int) ((d.x() - x0) / scale), (int) ((d.z() - z0) / scale));
        }
        g.dispose();
        String name = "rivers_" + cx + "_" + cz + ".png";
        ImageIO.write(img, "png", out.resolve(name).toFile());
        rep.printf("  river map %s: 16000 blocks square, %d river edges, %d lakes, %d dead-end pits (red)%n", name, rivers, lakes, dead);
    }

    private static void riverCheck(ServerLevel level, int ax, int az, List<ChunkPos> chunks, PrintWriter rep) {
        var rnet = com.realterra.worldgen.placement.WiredMasks.rivers(level.getChunkSource().randomState());
        if (rnet == null) { rep.println("  rivers: no river network in this world"); return; }
        int G = com.realterra.worldgen.water.RiverNetwork.G;
        double thr = com.realterra.worldgen.water.RiverNetwork.CONFIG.threshold;
        long i0 = Math.floorDiv(ax - 1000, G), i1 = Math.floorDiv(ax + 1000, G), j0 = Math.floorDiv(az - 1000, G), j1 = Math.floorDiv(az + 1000, G);
        int nodes = 0, sources = 0, lakes = 0, deadEnds = 0, uphill = 0, toSea = 0, toLake = 0;
        double length = 0;
        for (long i = i0; i <= i1; i++) for (long j = j0; j <= j1; j++) {
            var n = rnet.node(i, j);
            if (!Double.isNaN(n.lake())) lakes++;
            if (n.down() < 0 || n.acc() < thr) continue;
            nodes++;
            var d = rnet.node(n.di(), n.dj());
            length += Math.hypot(d.x() - n.x(), d.z() - n.z());
            boolean fed = false;
            for (long a = i - 1; a <= i + 1 && !fed; a++) for (long b = j - 1; b <= j + 1; b++) {
                if (a == i && b == j) continue;
                var m = rnet.node(a, b);
                if (m.down() >= 0 && m.di() == i && m.dj() == j && m.acc() >= thr) { fed = true; break; }
            }
            if (!fed) sources++;
            // downstream trace
            var cur = n;
            double lv = n.level();
            boolean ok = false;
            for (int step = 0; step < 4000; step++) {
                if (!Double.isNaN(cur.lake())) { ok = true; toLake++; break; }
                if (cur.down() == com.realterra.worldgen.water.RiverNetwork.OUTLET_MARK) {
                    if (cur.h() < 63) { ok = true; toSea++; }
                    break;
                }
                if (cur.down() < 0) break;   // pit without a lake
                cur = rnet.node(cur.di(), cur.dj());
                if (cur.h() < 63) { ok = true; toSea++; break; }
                if (!Double.isNaN(cur.level()) && cur.level() > lv + 1e-3) uphill++;
                if (!Double.isNaN(cur.level())) lv = Math.min(lv, cur.level());
            }
            if (!ok) deadEnds++;
        }
        // blocks
        long open = 0, flowing = 0, water = 0, steps = 0;
        List<String> leaks = new ArrayList<>(), detail = new ArrayList<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(), q = new BlockPos.MutableBlockPos();
        int sea = level.getSeaLevel();
        for (ChunkPos cp : chunks) for (int x = cp.getMinBlockX(); x <= cp.getMaxBlockX(); x++) for (int z = cp.getMinBlockZ(); z <= cp.getMaxBlockZ(); z++) {
            int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            int floor = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, x, z);
            for (int y = floor; y <= top; y++) {
                p.set(x, y, z);
                var fs = level.getFluidState(p);
                if (!fs.is(net.minecraft.tags.FluidTags.WATER)) continue;
                water++;
                if (!fs.isSource()) flowing++;
                if (y < sea) continue;   // the sea surface (Y 62) and below: the aquifer's sea-level water, not the river network's
                boolean leak = level.getBlockState(q.set(x, y - 1, z)).isAir();
                boolean step = false;
                for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    if (!level.getBlockState(q.set(x + o[0], y, z + o[1])).isAir()) continue;
                    // a step down to a lower reach of the river: water 1-3 blocks below in that column
                    boolean lower = false;
                    for (int dy = 1; dy <= 3 && !lower; dy++) lower = level.getFluidState(q.set(x + o[0], y - dy, z + o[1])).is(net.minecraft.tags.FluidTags.WATER);
                    if (lower) step = true; else leak = true;
                }
                if (step && !leak) { steps++; continue; }
                if (leak) {
                    open++;
                    if (leaks.size() < 3 && rnet != null) {
                        StringBuilder sb = new StringBuilder("    leak " + x + "," + y + "," + z + ":");
                        for (int[] o : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                            var hh = rnet.query(x + o[0], z + o[1]);
                            int ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, x + o[0], z + o[1]);
                            sb.append(String.format(" [%+d,%+d] ground %d dist %.1f half %.1f level %.2f lakeR %.2f lakeLv %.1f kind %d;", o[0], o[1], ground,
                                    hh.dist, hh.half, hh.level, hh.lakeR, hh.lakeLevel, hh.kind));
                        }
                        detail.add(sb.toString());
                    }
                    if (leaks.size() < 3) {
                        StringBuilder nb = new StringBuilder("    neighbours of " + x + "," + y + "," + z + ":");
                        for (int[] o : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, -1, 0}, {0, 1, 0}})
                            nb.append(String.format(" [%+d,%+d,%+d] %s", o[0], o[1], o[2], BuiltInRegistries.BLOCK.getKey(level.getBlockState(q.set(x + o[0], y + o[1], z + o[2])).getBlock()).getPath()));
                        detail.add(nb.toString());
                    }
                    if (leaks.size() < 12) leaks.add(x + "," + y + "," + z + (y - 1 >= floor && level.getBlockState(q.set(x, y - 1, z)).isAir() ? " (air under)" : " (air beside)")
                            + " " + level.getBiome(p).unwrapKey().map(k -> k.location().getPath()).orElse("?"));
                }
            }
        }
        rep.printf("  rivers (network, 2000x2000 around the area): %d rivers (sources), %d river nodes, %.0f blocks of river, %d lakes;"
                + " downstream ends: %d sea, %d lake, %d dead ends; uphill links %d%n", sources, nodes, length, lakes, toSea, toLake, deadEnds, uphill);
        rep.printf("  river water (blocks, this area): %d water blocks, %d flowing, %d leaks (air beside or under water at Y %d or above, not a step), %d steps"
                + " (water beside air over a lower reach: a 1-block rapid)%n", water, flowing, open, sea, steps);
        if (!leaks.isEmpty()) rep.println("    first open water faces: " + String.join("; ", leaks));
        for (String d : detail) rep.println(d);
    }

    private static void streamCheck(ServerLevel level, List<ChunkPos> chunks, PrintWriter rep) {
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (ChunkPos cp : chunks) { minX = Math.min(minX, cp.getMinBlockX()); minZ = Math.min(minZ, cp.getMinBlockZ()); maxX = Math.max(maxX, cp.getMaxBlockX()); maxZ = Math.max(maxZ, cp.getMaxBlockZ()); }
        int w = maxX - minX + 1, d = maxZ - minZ + 1;
        boolean[] stream = new boolean[w * d];
        long high = 0, marked = 0, land = 0;
        int sea = level.getSeaLevel();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) {
            int bx = minX + x, bz = minZ + z;
            int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, bx, bz) - 1;
            int floor = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, bx, bz) - 1;
            if (floor >= sea - 1) land++;
            if (top < sea - 1 || top == floor) continue;
            p.set(bx, top, bz);
            if (!level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) continue;
            var b = level.getBiome(p);
            boolean river = b.is(net.minecraft.tags.BiomeTags.IS_RIVER) || b.unwrapKey().map(k -> k.location().getNamespace().equals("streamsreflowing")).orElse(false);
            if (!river && (b.is(net.minecraft.tags.BiomeTags.IS_OCEAN) || floor < sea - 2 && top <= sea - 1)) continue;   // the sea
            if (top >= sea) high++;
            if (river) {
                marked++;
                stream[x * d + z] = true;
            }
        }
        int comps = 0;
        int[] queue = new int[w * d];
        for (int i = 0; i < stream.length; i++) {
            if (!stream[i]) continue;
            int n = 0, head = 0;
            queue[n++] = i; stream[i] = false;
            while (head < n) {
                int c = queue[head++], cx = c / d, cz = c % d;
                int[][] nb = {{cx + 1, cz}, {cx - 1, cz}, {cx, cz + 1}, {cx, cz - 1}};
                for (int[] q : nb) {
                    if (q[0] < 0 || q[1] < 0 || q[0] >= w || q[1] >= d) continue;
                    int k = q[0] * d + q[1];
                    if (stream[k]) { stream[k] = false; queue[n++] = k; }
                }
            }
            if (n >= 24) comps++;
        }
        double scale = 1e6 / ((double) w * d);
        rep.printf("  streams: %d of %d columns land; inland water above sea level %d columns; %d columns marked stream/river (any height); %d channels"
                        + " -> per 1000x1000: %.0f channels, %.0f stream columns%n",
                land, (long) w * d, high, marked, comps, comps * scale, marked * scale);
    }

    /** Round 1, item 10: villagers buried in blocks (features in village bounding boxes, terrain adaptation). */
    private static void villagerCheck(ServerLevel level, List<ChunkPos> chunks, PrintWriter rep) {
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (ChunkPos cp : chunks) { minX = Math.min(minX, cp.getMinBlockX()); minZ = Math.min(minZ, cp.getMinBlockZ()); maxX = Math.max(maxX, cp.getMaxBlockX()); maxZ = Math.max(maxZ, cp.getMaxBlockZ()); }
        var box = new net.minecraft.world.phys.AABB(minX, level.getMinBuildHeight(), minZ, maxX + 1, level.getMaxBuildHeight(), maxZ + 1);
        var list = level.getEntities(net.minecraft.world.entity.EntityType.VILLAGER, box, e -> true);
        List<String> stuck = new ArrayList<>();
        for (var v : list) if (v.isInWall()) stuck.add(v.blockPosition().toShortString() + " in " + level.getBlockState(BlockPos.containing(v.getEyePosition())).getBlock());
        if (!list.isEmpty()) rep.printf("  villagers: %d, inside blocks %d %s%n", list.size(), stuck.size(), stuck.size() > 6 ? stuck.subList(0, 6) : stuck);
    }

    private static void sameAt(PrintWriter rep, com.realterra.worldgen.biome.CellLayout l, int g, long[] a, long[] b, int x, int z) {
        rep.printf("  same biome across a border at %d,%d grid %d: cells %d,%d and %d,%d (%s), adjacent by test: %s%n", x, z, g, a[0], a[1], b[0], b[1],
                com.realterra.worldgen.biome.CellLayout.entry((int) a[2]).id, l.adjacent(g, a[0], a[1], b[0], b[1]));
    }

    /**
     * Runtime snow on slabs: in the first cold test area, put a bottom grass slab and a bottom andesite slab on the
     * surface, let it snow on them through vanilla's precipitation tick, check they became snow slabs that remember
     * the slab, then melt them back.
     */
    /**
     * Spec Part B 1.7 (B4): every bottom slab used in terrain supports what a full block supports, and what sits on it
     * is drawn and collides half a block lower. Built in the air at Y 400 over 0,0 (restored after): for each slab,
     * each sitter is placed with updates, then the slab gets a neighbour update; it must survive, report an offset of
     * -0.5 and (where it has a shape) a shape starting 0.5 under its block.
     */
    private static void slabSeatCheck(ServerLevel level, PrintWriter rep) {
        java.util.function.Function<String, Block> rt = id -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(com.realterra.RealTerra.id(id));
        String[] soil = {"grass_slab", "dirt_slab", "coarse_dirt_slab", "podzol_slab", "moss_slab", "mud_slab", "rooted_dirt_slab"};
        String[] sand = {"sand_slab", "red_sand_slab", "black_sand_slab", "white_sand_slab"};
        String[] rock = {"calcite_slab", "basalt_slab", "terracotta_slab", "deepslate_slab"};
        Block fallen = com.realterra.block.RealTerraBlocks.FALLEN_LEAVES.isEmpty() ? Blocks.MOSS_CARPET : com.realterra.block.RealTerraBlocks.FALLEN_LEAVES.get(0);
        Block[] onSoil = {Blocks.POPPY, Blocks.OAK_SAPLING, Blocks.SHORT_GRASS, Blocks.FERN, Blocks.TALL_GRASS, fallen, Blocks.MOSS_CARPET, Blocks.WHITE_CARPET, Blocks.SNOW};
        Block[] onSand = {Blocks.DEAD_BUSH, fallen, Blocks.SNOW, Blocks.WHITE_CARPET};
        Block[] onRock = {fallen, Blocks.SNOW, Blocks.WHITE_CARPET};
        int pass = 0, fail = 0;
        List<String> fails = new ArrayList<>();
        BlockPos base = new BlockPos(0, 400, 0);
        level.getChunk(0, 0);
        for (String[] group : new String[][]{soil, sand, rock}) for (String id : group) {
            Block slab = rt.apply(id);
            if (slab == Blocks.AIR) { fails.add(id + " missing"); fail++; continue; }
            Block[] sitters = group == soil ? onSoil : group == sand ? onSand : onRock;
            for (Block sit : sitters) {
                BlockPos at = base, up = at.above();
                level.setBlock(at, slab.defaultBlockState(), 3);
                BlockState st = sit.defaultBlockState();
                String why = null;
                if (!st.canSurvive(level, up)) why = "cannot be placed";
                else {
                    if (sit instanceof net.minecraft.world.level.block.DoublePlantBlock) net.minecraft.world.level.block.DoublePlantBlock.placeAt(level, st, up, 3);
                    else level.setBlock(up, st, 3);
                    level.updateNeighborsAt(at, slab);
                    level.getBlockState(up).updateShape(net.minecraft.core.Direction.DOWN, level.getBlockState(at), level, up, at);
                    BlockState now = level.getBlockState(up);
                    if (!now.is(sit)) why = "did not stay";
                    else if (now.getOffset(level, up).y > -0.5 + 1e-6 || now.getOffset(level, up).y < -0.7 - 1e-6) why = "offset " + now.getOffset(level, up).y;   // vanilla XYZ plants add 0..-0.2
                    else {
                        var shape = now.getShape(level, up);
                        if (!shape.isEmpty() && (shape.min(net.minecraft.core.Direction.Axis.Y) > -0.5 + 1e-6 || shape.min(net.minecraft.core.Direction.Axis.Y) < -0.7 - 1e-6)) why = "shape starts at " + shape.min(net.minecraft.core.Direction.Axis.Y);
                        var col = now.getCollisionShape(level, up, net.minecraft.world.phys.shapes.CollisionContext.empty());
                        if (why == null && !col.isEmpty() && (col.min(net.minecraft.core.Direction.Axis.Y) > -0.5 + 1e-6 || col.min(net.minecraft.core.Direction.Axis.Y) < -0.7 - 1e-6)) why = "collision starts at " + col.min(net.minecraft.core.Direction.Axis.Y);
                        if (why == null && sit instanceof net.minecraft.world.level.block.DoublePlantBlock) {
                            BlockState top = level.getBlockState(up.above());
                            if (top.getOffset(level, up.above()).y > -0.5 + 1e-6) why = "upper half offset " + top.getOffset(level, up.above()).y;
                        }
                    }
                }
                if (why == null) pass++; else { fail++; if (fails.size() < 20) fails.add(BuiltInRegistries.BLOCK.getKey(sit).getPath() + " on " + id + ": " + why); }
                level.setBlock(up.above(), Blocks.AIR.defaultBlockState(), 18);
                level.setBlock(up, Blocks.AIR.defaultBlockState(), 18);
            }
            level.setBlock(base, Blocks.AIR.defaultBlockState(), 18);
        }
        // the same sitter on a full block is not lowered
        level.setBlock(base, Blocks.GRASS_BLOCK.defaultBlockState(), 3);
        level.setBlock(base.above(), Blocks.OAK_SAPLING.defaultBlockState(), 3);
        boolean fullOk = level.getBlockState(base.above()).getOffset(level, base.above()).y == 0;
        level.setBlock(base.above(), Blocks.AIR.defaultBlockState(), 18);
        level.setBlock(base, Blocks.AIR.defaultBlockState(), 18);
        rep.printf("%nSlab support (Part B 1.7): %d pass, %d fail%s; on a full block not lowered: %s%n", pass, fail,
                fails.isEmpty() ? "" : " -> " + String.join("; ", fails), fullOk ? "pass" : "FAIL");
        rep.println("  drawing (model offset) is client-side: UNVERIFIED in the headless test; persistence: nothing is stored (read from the block below)");
    }

    private static void snowSlabCheck(ServerLevel level, List<int[]> centers, PrintWriter rep) {
        var snow = com.realterra.block.RealTerraBlocks.SNOW_SLAB;
        for (int[] c : centers) {
            level.getChunk(c[0] >> 4, c[1] >> 4);                          // load it: an unloaded chunk reads as the world bottom
            BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, new BlockPos(c[0], 0, c[1]));
            if (top.getY() <= TerrainConstants.SEA_LEVEL) continue;
            if (level.getBiome(top).value().warmEnoughToRain(top) || !level.getFluidState(top.below()).isEmpty()) continue;
            level.setWeatherParameters(0, 6000, true, false);
            level.setRainLevel(1.0f);
            String result = "pass";
            BlockState[] slabs = {com.realterra.block.RealTerraBlocks.GRASS_SLAB.defaultBlockState(), Blocks.ANDESITE_SLAB.defaultBlockState()};
            for (int i = 0; i < slabs.length; i++) {
                // the same cold column for each slab in turn; it is restored after each one
                BlockPos at = top;
                BlockState before = level.getBlockState(at);
                level.setBlockAndUpdate(at, slabs[i]);
                level.tickPrecipitation(at);
                BlockState now = level.getBlockState(at);
                // since B4 a snow layer may rest on a bottom slab (spec 1.7, SnowLayerSlabMixin): vanilla snow then lands
                // on the slab as a layer and the slab stays; either outcome is snow on the slab
                if (!now.is(snow) && now.is(slabs[i].getBlock()) && level.getBlockState(at.above()).is(Blocks.SNOW)) {
                    level.setBlockAndUpdate(at.above(), Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(at, before);
                    continue;
                }
                if (!now.is(snow)) { result = "FAIL: " + slabs[i].getBlock() + " stayed " + now + ", nothing above"; }
                else if (!snow.melted(now).is(slabs[i].getBlock())) { result = "FAIL: melts to " + snow.melted(now); }
                else {
                    level.setBlockAndUpdate(at, snow.melted(now));
                    if (!level.getBlockState(at).is(slabs[i].getBlock())) result = "FAIL: did not turn back";
                }
                level.setBlockAndUpdate(at, before);
            }
            level.setWeatherParameters(6000, 0, false, false);
            level.setRainLevel(0f);
            rep.printf("%nSnow slab check at %d,%d,%d: %s%n", top.getX(), top.getY(), top.getZ(), result);
            return;
        }
        rep.printf("%nSnow slab check: no cold test area, not run%n");
    }

    /** One-block steps on grass, sand and snow: how many are left without a slab or snow layer. */
    private static void stepCheck(ServerLevel level, int minX, int minZ, int w, int d, PrintWriter rep) {
        int[][] g = new int[w][d];
        BlockState[][] top = new BlockState[w][d];
        BlockState[][] above = new BlockState[w][d];
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) {
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, minX + x, minZ + z) - 1;
            g[x][z] = Integer.MIN_VALUE;
            for (int k = 0; k < 40; k++, y--) {
                BlockState s = level.getBlockState(mp.set(minX + x, y, minZ + z));
                if (s.isAir() || !s.getFluidState().isEmpty() || s.is(net.minecraft.tags.BlockTags.LEAVES) || s.is(net.minecraft.tags.BlockTags.LOGS)
                        || !s.isCollisionShapeFullBlock(level, mp)) continue;
                g[x][z] = y; top[x][z] = s; above[x][z] = level.getBlockState(mp.set(minX + x, y + 1, minZ + z));
                break;
            }
        }
        int steps = 0, smoothed = 0;
        for (int x = 1; x < w - 1; x++) for (int z = 1; z < d - 1; z++) {
            if (g[x][z] == Integer.MIN_VALUE) continue;
            BlockState t = top[x][z];
            boolean soft = t.is(Blocks.GRASS_BLOCK) || t.is(net.minecraft.tags.BlockTags.SAND) || t.is(Blocks.SNOW_BLOCK);
            if (!soft) continue;
            BlockState a = above[x][z];
            if (!(a.isAir() || a.is(Blocks.SNOW) || a.is(net.minecraft.tags.BlockTags.SLABS))) continue;
            int y = g[x][z];
            if (g[x - 1][z] == y + 1 || g[x + 1][z] == y + 1 || g[x][z - 1] == y + 1 || g[x][z + 1] == y + 1) {
                steps++;
                if (a.is(Blocks.SNOW) || a.is(net.minecraft.tags.BlockTags.SLABS)) smoothed++;
            }
        }
        rep.printf("  one-block steps on grass/sand/snow: %d, smoothed %d (%.1f%%)%n", steps, smoothed, steps == 0 ? 100.0 : 100.0 * smoothed / steps);
    }

    /** Nearest point (spiral search, 96-block grid) whose biome and all 8 neighbours 96 blocks away are the given biome. */
    /** Spread of the router's climate values over a 262 km grid (256 x 256 points, 1024 blocks apart). */
    private static void climateStats(ServerLevel level, PrintWriter rep) {
        var r = level.getChunkSource().randomState().router();
        DensityFunction[] f = {r.temperature(), r.vegetation(), r.continents(), r.erosion(), r.ridges()};
        String[] names = {"temperature", "humidity", "continentalness", "erosion", "weirdness"};
        double[][] v = new double[5][256 * 256];
        int n = 0;
        for (int i = 0; i < 256; i++) for (int j = 0; j < 256; j++, n++) {
            var ctx = new DensityFunction.SinglePointContext((i - 128) * 1024 + 7, 0, (j - 128) * 1024 + 7);
            for (int k = 0; k < 5; k++) v[k][n] = f[k].compute(ctx);
        }
        rep.printf("Climate spread over 262 km (percentiles 5 / 25 / 50 / 75 / 95; std dev):%n");
        for (int k = 0; k < 5; k++) {
            double[] a = v[k];
            java.util.Arrays.sort(a);
            double mean = java.util.Arrays.stream(a).average().orElse(0), sd = Math.sqrt(java.util.Arrays.stream(a).map(x -> (x - mean) * (x - mean)).average().orElse(0));
            rep.printf("  %-16s %6.2f %6.2f %6.2f %6.2f %6.2f   sd %.3f%n", names[k], a[a.length * 5 / 100], a[a.length / 4], a[a.length / 2], a[a.length * 3 / 4], a[a.length * 95 / 100], sd);
        }
    }

    /** Within 8 km of the archetype's mask core, the point where it changes the height most (a cone summit, a tower). */
    private static int[] findLandformPeak(ServerLevel level, String name) {
        int[] core = findMask(level, name);
        if (core == null) return null;
        com.realterra.worldgen.density.CellMask want = wiredMask(level, name);
        com.realterra.worldgen.density.archetype.Landform[] lf = new com.realterra.worldgen.density.archetype.Landform[1];
        level.getChunkSource().randomState().router().finalDensity().mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> {
            // several archetypes can share a biome's mask: match the kind named after the index too
            if (f instanceof com.realterra.worldgen.density.archetype.Landform l && lf[0] == null && name.substring(3).startsWith(l.kind().id + "_")) {
                l.mask().mapAll((com.realterra.worldgen.density.ColumnCache.Walk) g -> { if (g instanceof com.realterra.worldgen.density.CellMask cm && cm.key().equals(want.key())) lf[0] = l; return g; });
            }
            return f;
        });
        if (lf[0] == null) return null;
        int best = 0, bx = core[0], bz = core[1];
        for (int x = core[0] - 8000; x <= core[0] + 8000; x += 48) for (int z = core[1] - 8000; z <= core[1] + 8000; z += 48) {
            var ctx = new DensityFunction.SinglePointContext(x, 0, z);
            if (want.compute(ctx) < 0.05) continue;
            int d = (int) Math.abs(lf[0].compute(ctx) - lf[0].input().compute(ctx));
            if (d > best) { best = d; bx = x; bz = z; }
        }
        return new int[]{bx, bz, best};
    }

    private static com.realterra.worldgen.density.CellMask wiredMask(ServerLevel level, String name) {
        var reg = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DENSITY_FUNCTION);
        var raw = reg.get(net.minecraft.resources.ResourceLocation.parse("realterra:overworld/landform/" + name + "_mask"));
        return com.realterra.worldgen.placement.WiredMasks.wired(level.getChunkSource().randomState(), raw);
    }

    /** Core of a landform archetype's cell mask: mask >= 0.9 there and >= 0.6 at 8 neighbours 48 blocks out. */
    private static int[] findMask(ServerLevel level, String name) {
        var reg = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DENSITY_FUNCTION);
        var raw = reg.get(net.minecraft.resources.ResourceLocation.parse("realterra:overworld/landform/" + name + "_mask"));
        if (raw == null) throw new IllegalArgumentException("no density function realterra:overworld/landform/" + name + "_mask");
        com.realterra.worldgen.density.CellMask[] want = new com.realterra.worldgen.density.CellMask[1], wired = new com.realterra.worldgen.density.CellMask[1];
        raw.mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> { if (f instanceof com.realterra.worldgen.density.CellMask m) want[0] = m; return f; });
        // the router holds the seed-wired copy; same slot list
        level.getChunkSource().randomState().router().finalDensity().mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> {
            if (f instanceof com.realterra.worldgen.density.CellMask m && want[0] != null && m.key().equals(want[0].key())) wired[0] = m;
            return f;
        });
        if (wired[0] == null) throw new IllegalStateException("mask " + name + " not wired into the noise router");
        var mask = wired[0];
        java.util.function.BiPredicate<Integer, Integer> at = (x, z) -> mask.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 0, z)) >= 0.6;
        // prefer a core on dry land (coastal archetypes reach out over the sea), else take the first one
        var h = WorldMaps.findHeight(level.getChunkSource().randomState().router());
        int step = 96;
        int[] first = null;
        for (int r = 0; r <= 40000 / step; r++) {
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                int x = dx * step, z = dz * step;
                if (mask.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 0, z)) < 0.9) continue;
                boolean inner = true;
                for (int a = -1; a <= 1 && inner; a++) for (int b = -1; b <= 1 && inner; b++) inner = at.test(x + a * step / 2, z + b * step / 2);
                if (!inner) continue;
                if (h.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 0, z)) > TerrainConstants.SEA_LEVEL + 3) return new int[]{x, z};
                if (first == null) first = new int[]{x, z};
            }
        }
        return first;
    }

    private static int[] findBiome(ServerLevel level, String id) {
        var router = level.getChunkSource().randomState().router();
        var h = WorldMaps.findHeight(router);
        var src = level.getChunkSource().getGenerator().getBiomeSource();
        var sampler = level.getChunkSource().randomState().sampler();
        java.util.function.BiPredicate<Integer, Integer> is = (x, z) -> {
            int y = Math.max(TerrainConstants.SEA_LEVEL - 40, (int) h.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 0, z)));
            return src.getNoiseBiome(x >> 2, y >> 2, z >> 2, sampler).unwrapKey().map(k -> k.location().toString().equals(id)).orElse(false);
        };
        // land biomes: the centre must also be dry ground, so the renders show the biome rather than its coastal water
        boolean ocean = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME)
                .getHolder(ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, net.minecraft.resources.ResourceLocation.parse(id)))
                .map(b -> b.is(net.minecraft.tags.BiomeTags.IS_OCEAN)).orElse(false);
        java.util.function.BiPredicate<Integer, Integer> dry = (x, z) -> ocean
                || h.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 0, z)) > TerrainConstants.SEA_LEVEL + 3;
        int step = 96;
        for (int r = 0; r <= 24000 / step; r++) {
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                int x = dx * step, z = dz * step;
                if (!is.test(x, z) || !dry.test(x, z)) continue;
                boolean inner = true;
                for (int a = -1; a <= 1 && inner; a++) for (int b = -1; b <= 1 && inner; b++) inner = is.test(x + a * step, z + b * step);
                if (inner) return new int[]{x, z};
            }
        }
        return null;
    }

    static String shoreProfile = "";
    static final java.util.Map<String, int[]> SHORE_DIRS = new java.util.HashMap<>();

    /** A shore of a land biome: biome here, terrain 1-4 blocks above sea level, open sea within 32 blocks. */
    private static int[] findShore(ServerLevel level, String id) {
        var h = WorldMaps.findHeight(level.getChunkSource().randomState().router());
        var src = level.getChunkSource().getGenerator().getBiomeSource();
        var sampler = level.getChunkSource().randomState().sampler();
        var cells = src instanceof com.realterra.worldgen.biome.SubBiomeSource sb && sb.parent() instanceof com.realterra.worldgen.biome.CellBiomeSource cb ? cb.layout(sampler) : null;
        var base = cells != null ? cells.height : h;
        int sea = TerrainConstants.SEA_LEVEL;
        java.util.function.BiFunction<Integer, Integer, Double> ht = (x, z) -> h.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 0, z));
        int step = 48;
        for (int r = 0; r <= 24000 / step; r++) {
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                int x = dx * step, z = dz * step;
                double b = base.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 0, z));
                if (b < sea || b > sea + 10) continue;
                double y = ht.apply(x, z);
                if (y < sea + 1 || y > sea + 4) continue;
                if (!src.getNoiseBiome(x >> 2, sea >> 2, z >> 2, sampler).unwrapKey().map(k -> k.location().toString().equals(id)).orElse(false)) continue;
                for (int[] d : new int[][]{{32, 0}, {-32, 0}, {0, 32}, {0, -32}})
                    if (ht.apply(x + d[0], z + d[1]) < sea - 3) {
                        // profile towards the sea: base height / final 2D height every 3 blocks
                        StringBuilder sb = new StringBuilder("  profile to the sea (base/final):");
                        for (int k = -24; k <= 36; k += 3) {
                            int px = x + d[0] * k / 32, pz = z + d[1] * k / 32;
                            sb.append(String.format(" %d/%d", (int) base.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(px, 0, pz)), (int) (double) ht.apply(px, pz)));
                        }
                        shoreProfile = sb.toString();
                        SHORE_DIRS.put(x + "," + z, new int[]{d[0] / 32, d[1] / 32});
                        return new int[]{x, z};
                    }
            }
        }
        return null;
    }

    /** Generates the same chunks in the Overworld and in a plain vanilla generator (realterra:vanilla_benchmark),
     * area by area on a GRIDxGRID grid spaced SPACING blocks apart, each area (2R+1)^2 chunks; reports both times. */
    private static void benchmark(net.minecraft.server.MinecraftServer server, String spec, PrintWriter rep) {
        String[] p = spec.split(":");
        int grid = Integer.parseInt(p[0]), r = Integer.parseInt(p[1]), spacing = Integer.parseInt(p[2]);
        ServerLevel ours = server.overworld(), van = server.getLevel(com.realterra.RealTerra.VANILLA_BENCHMARK);
        if (van == null) { rep.println("Benchmark: vanilla dimension missing"); return; }
        rep.printf("%nBenchmark: %dx%d areas of %d chunks, %d blocks apart (RealTerra Overworld vs vanilla 1.21.1 generator, same machine)%n",
                grid, grid, (2 * r + 1) * (2 * r + 1), spacing);
        long tOurs = 0, tVan = 0; int n = 0;
        double[] caveOurs = new double[3], caveVan = new double[3];
        for (int i = 0; i < grid; i++) for (int j = 0; j < grid; j++) {
            int bx = (i - grid / 2) * spacing + 20000, bz = (j - grid / 2) * spacing + 20000;   // away from the areas tested above
            long a = genArea(ours, bx >> 4, bz >> 4, r), b = genArea(van, bx >> 4, bz >> 4, r);
            int cnt = (2 * r + 1) * (2 * r + 1);
            tOurs += a; tVan += b; n += cnt;
            rep.printf("  %6d,%6d: RealTerra %.1f ms/chunk, vanilla %.1f ms/chunk, ratio %.2f%n", bx, bz, a / 1e6 / cnt, b / 1e6 / cnt, (double) a / b);
            java.util.Map<String, Integer> where = new java.util.TreeMap<>();
            double[] co = caveOpenings(ours, bx >> 4, bz >> 4, r, where), cv = caveOpenings(van, bx >> 4, bz >> 4, r, null);
            for (int q = 0; q < 3; q++) { caveOurs[q] += co[q]; caveVan[q] += cv[q]; }
            if (co[0] > 0 || cv[0] > 0)
                rep.printf("    cave openings per km^2: RealTerra %.0f voxels %.0f columns, vanilla %.0f voxels %.0f columns; RealTerra open columns by biome (@) and a first position per biome %s%n", co[0], co[1], cv[0], cv[1], where);
        }
        rep.printf("  total %d chunks each: RealTerra %.1f ms/chunk, vanilla %.1f ms/chunk, ratio %.2f (budget 3.0)%n",
                n, tOurs / 1e6 / n, tVan / 1e6 / n, (double) tOurs / tVan);
        int areas = grid * grid;
        rep.printf("  cave openings (sky-lit air 8+ below the surface within 4 blocks), mean per km^2: RealTerra %.0f voxels, %.0f columns, %.1f entrances; vanilla %.0f voxels, %.0f columns, %.1f entrances%n",
                caveOurs[0] / areas, caveOurs[1] / areas, caveOurs[2] / areas, caveVan[0] / areas, caveVan[1] / areas, caveVan[2] / areas);
    }

    /**
     * Cave openings (Part B 1.3): sky-lit air under the local ground surface (2+ blocks below the lowest surface of
     * the 5x5 columns around), which is where a cave or shaft opens to the sky. Returns {sky-lit cave voxels, columns
     * with any} per km^2. The same measure runs on the vanilla areas of the benchmark.
     */
    /**
     * Cave openings: air with sky light at least 8 blocks below the lowest surface within 4 blocks sideways (so
     * overhangs and cliff faces do not count), down 64 blocks. Returns per km^2: {voxels, columns, entrances}, where
     * an entrance is a 4-connected patch of such columns.
     */
    static double[] caveOpenings(ServerLevel level, int cx, int cz, int radius) { return caveOpenings(level, cx, cz, radius, null); }

    /**
     * As above; {@code where} (optional) counts open columns by biome and by what is above the opening: "sky" (open
     * straight up: a shaft or pit), "roof" (rock above: lit from the side, an overhang, arch or cave mouth).
     */
    static double[] caveOpenings(ServerLevel level, int cx, int cz, int radius, java.util.Map<String, Integer> where) {
        final int R = 4, D = 8;
        int x0 = (cx - radius) << 4, z0 = (cz - radius) << 4, w = (2 * radius + 1) << 4;
        int[][] top = new int[w][w];
        for (int i = 0; i < w; i++) for (int j = 0; j < w; j++)
            // ground without leaves: under a closed canopy the crown would be the surface and the shade under it a cave (B5)
            top[i][j] = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0 + i, z0 + j);
        long voxels = 0, cols = 0;
        boolean[][] open = new boolean[w][w];
        var pos = new BlockPos.MutableBlockPos();
        for (int i = R; i < w - R; i++) for (int j = R; j < w - R; j++) {
            int low = Integer.MAX_VALUE;
            for (int a = -R; a <= R; a++) for (int b = -R; b <= R; b++) low = Math.min(low, top[i + a][j + b]);
            boolean any = false;
            for (int y = low - D; y > low - 64 && y > level.getMinBuildHeight(); y--) {
                pos.set(x0 + i, y, z0 + j);
                var st = level.getBlockState(pos);
                if (!st.isAir()) continue;
                if (level.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos) > 0) { voxels++; any = true; }
            }
            if (any) {
                cols++; open[i][j] = true;
                if (where != null) {
                    int y0 = low - D;
                    pos.set(x0 + i, y0, z0 + j);
                    String b = level.getBiome(pos).unwrapKey().map(k -> k.location().getPath()).orElse("?");
                    if (where.merge("@" + b, 1, Integer::sum) == 1) where.put("at " + (x0 + i) + "," + y0 + "," + (z0 + j) + " " + b, 0);
                }
            }
        }
        long patches = 0;
        int[] stack = new int[w * w];
        for (int i = 0; i < w; i++) for (int j = 0; j < w; j++) {
            if (!open[i][j]) continue;
            patches++;
            int sp = 0; stack[sp++] = i * w + j; open[i][j] = false;
            while (sp > 0) {
                int c = stack[--sp], ci = c / w, cj = c % w;
                int[][] nb = {{ci + 1, cj}, {ci - 1, cj}, {ci, cj + 1}, {ci, cj - 1}};
                for (int[] n : nb) if (n[0] >= 0 && n[0] < w && n[1] >= 0 && n[1] < w && open[n[0]][n[1]]) { open[n[0]][n[1]] = false; stack[sp++] = n[0] * w + n[1]; }
            }
        }
        double km2 = (w - 2 * R) * (double) (w - 2 * R) / 1e6;
        return new double[]{voxels / km2, cols / km2, patches / km2};
    }

    private static long genArea(ServerLevel level, int cx, int cz, int radius) {
        ServerChunkCache cache = level.getChunkSource();
        long t0 = System.nanoTime();
        List<CompletableFuture<?>> futures = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++)
            futures.add(cache.getChunkFuture(cx + dx, cz + dz, ChunkStatus.FULL, true));
        CompletableFuture<Void> all = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
        while (!all.isDone()) if (!cache.pollTask()) LockSupport.parkNanos(200_000);
        long t = System.nanoTime() - t0;
        cache.tick(() -> true, true);
        return t;
    }

    /** Giant cavern layer: open fraction by height over a 4 km square, and a map of the open space at Y -275. */
    private static void cavernStats(ServerLevel level, java.nio.file.Path out, PrintWriter rep) throws Exception {
        com.realterra.worldgen.density.GiantCaverns[] gc = new com.realterra.worldgen.density.GiantCaverns[1];
        level.getChunkSource().randomState().router().finalDensity().mapAll((com.realterra.worldgen.density.ColumnCache.Walk) f -> {
            if (f instanceof com.realterra.worldgen.density.GiantCaverns g && gc[0] == null) gc[0] = g;
            return f;
        });
        if (gc[0] == null) { rep.println("Giant cavern layer: not in the noise router"); return; }
        rep.print("Giant cavern layer, open fraction over 4096x4096 blocks:");
        for (int y : new int[]{-380, -350, -300, -275, -250, -200, -170}) {
            int open = 0, n = 0;
            for (int x = -2048; x < 2048; x += 16) for (int z = -2048; z < 2048; z += 16, n++)
                if (gc[0].compute(new DensityFunction.SinglePointContext(x, y, z)) < 0) open++;
            rep.printf(" Y%d %.0f%%", y, 100.0 * open / n);
        }
        rep.println();
        BufferedImage img = new BufferedImage(1024, 1024, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < 1024; i++) for (int j = 0; j < 1024; j++)
            img.setRGB(i, j, gc[0].compute(new DensityFunction.SinglePointContext(-2048 + i * 4, -275, -2048 + j * 4)) < 0 ? 0x101418 : 0x8A8A8A);
        ImageIO.write(img, "png", out.resolve("caverns_y-275_4096.png").toFile());
        BufferedImage sec = new BufferedImage(1024, 260, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < 1024; i++) for (int k = 0; k < 260; k++)
            sec.setRGB(i, 259 - k, gc[0].compute(new DensityFunction.SinglePointContext(-2048 + i * 4, -410 + k, 0)) < 0 ? 0x101418 : 0x8A8A8A);
        ImageIO.write(sec, "png", out.resolve("caverns_section_z0_4096.png").toFile());
    }

    /** Nearest pool of a sub-biome pool set (hot_springs, brine_pools) whose centre has the given biome. */
    static int poolsSeen, poolsSited;
    static final java.util.Map<String, int[]> LOCATED = new java.util.HashMap<>();

    private static int[] findPool(ServerLevel level, String set, String biome) {
        var src = level.getChunkSource().getGenerator().getBiomeSource();
        var sampler = level.getChunkSource().randomState().sampler();
        var h = WorldMaps.findHeight(level.getChunkSource().randomState().router());
        var pools = com.realterra.worldgen.biome.HotSprings.byName(set);
        int n = 30000 / pools.cell;
        for (int r = 0; r <= n; r++)
            for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) {
                if (Math.max(Math.abs(a), Math.abs(b)) != r) continue;
                var s = pools.poolInCell(a, b);
                if (s == null) continue;
                int y = (int) h.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(s.x(), 0, s.z())) + 2;
                boolean in = src.getNoiseBiome(s.x() >> 2, y >> 2, s.z() >> 2, sampler).unwrapKey()
                        .map(k -> k.location().toString().equals(biome)).orElse(false);
                if (!in) continue;
                if (set.equals("hot_springs")) {
                    // count the springs of the biome and how many pass the feature's site check (flat, own biome all round)
                    poolsSeen++;
                    var spring = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(ResourceKey.create(Registries.BIOME, net.minecraft.resources.ResourceLocation.parse(biome)));
                    if (com.realterra.worldgen.feature.HotSpringFeature.sitedLevel(level, com.realterra.worldgen.placement.WiredMasks.height(level.getChunkSource().randomState()), s, spring) == Integer.MIN_VALUE) continue;
                    poolsSited++;
                    if (poolsSited < 2) continue;  // the second built spring (the first is often at a basin edge)
                }
                return new int[]{s.x(), s.z(), s.radius()};
            }
        return null;
    }

    /** Nearest Great Blue Hole shaft: a hole cell whose centre lies in the Great Blue Hole biome. */
    private static int[] findBlueHole(ServerLevel level) {
        var src = level.getChunkSource().getGenerator().getBiomeSource();
        var sampler = level.getChunkSource().randomState().sampler();
        int C = com.realterra.worldgen.density.archetype.BlueHoles.CELL, n = 30000 / C;
        for (int r = 0; r <= n; r++)
            for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) {
                if (Math.max(Math.abs(a), Math.abs(b)) != r) continue;
                var hole = com.realterra.worldgen.density.archetype.BlueHoles.inCell(a, b);
                if (hole == null) continue;
                boolean in = src.getNoiseBiome(hole.x() >> 2, TerrainConstants.SEA_LEVEL >> 2, hole.z() >> 2, sampler).unwrapKey()
                        .map(k -> k.location().toString().equals("realterra:great_blue_hole")).orElse(false);
                if (in) return new int[]{hole.x(), hole.z(), hole.radius()};
            }
        return null;
    }

    private static int[] findPeak(ServerLevel level) {
        var h = WorldMaps.findHeight(level.getChunkSource().randomState().router());
        int[] best = {0, 0, Integer.MIN_VALUE};
        for (int x = -6000; x <= 6000; x += 24) for (int z = -6000; z <= 6000; z += 24) {
            int y = (int) h.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 0, z));
            if (y > best[2]) best = new int[]{x, z, y};
        }
        return best;
    }

    private static void scan(ServerLevel level, List<ChunkPos> chunks, PrintWriter rep, Path out, String name, Set<ResourceKey<Block>> notWhitelisted) throws Exception {
        Map<Block, Long> counts = new HashMap<>();
        Map<Block, List<BlockPos>> where = new HashMap<>();
        Map<Block, Long> structureCounts = new HashMap<>();
        List<net.minecraft.world.level.levelgen.structure.BoundingBox> boxes = new ArrayList<>();
        Set<Long> seenStarts = new HashSet<>();
        // B15: also the ring of chunks around the area, so a structure just outside (a ruined portal spreading its
        // netherrack up to 14 blocks) is still known
        java.util.LinkedHashSet<ChunkPos> refChunks = new java.util.LinkedHashSet<>();
        for (ChunkPos p : chunks) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) refChunks.add(new ChunkPos(p.x + dx, p.z + dz));
        for (ChunkPos p : refChunks) {
            for (var ref : level.getChunk(p.x, p.z, ChunkStatus.STRUCTURE_REFERENCES).getAllReferences().entrySet()) {
                for (long startChunk : ref.getValue()) {
                    if (!seenStarts.add(startChunk ^ ((long) ref.getKey().hashCode() << 1))) continue;
                    ChunkPos sp = new ChunkPos(startChunk);
                    var start = level.getChunk(sp.x, sp.z, ChunkStatus.STRUCTURE_STARTS).getStartForStructure(ref.getKey());
                    if (start != null && start.isValid()) for (var piece : start.getPieces()) {
                        // pieces spill outside their boxes: supports, hay and terrain fitting a few blocks down (villages
                        // on slopes), mineshaft chains hanging up to the cave or rock ceiling above a corridor
                        var b = piece.getBoundingBox();
                        boolean shaft = ref.getKey().type() == net.minecraft.world.level.levelgen.structure.StructureType.MINESHAFT;
                        if (ref.getKey().type() == net.minecraft.world.level.levelgen.structure.StructureType.RUINED_PORTAL) {
                            // ruined portals spread netherrack up to 14 blocks from their centre (±3 in height) and
                            // drip it up to 9 blocks below the portal
                            var c = b.getCenter();
                            boxes.add(new net.minecraft.world.level.levelgen.structure.BoundingBox(c.getX() - 14, b.minY() - 12, c.getZ() - 14,
                                    c.getX() + 14, b.maxY() + 4, c.getZ() + 14));
                        } else if (ref.getKey().type() == net.minecraft.world.level.levelgen.structure.StructureType.OCEAN_MONUMENT) {
                            // an ocean monument fills prismarine-brick foundations from its base down to the sea floor,
                            // below its box wherever the floor is deeper than the monument's base (G4 ocean floors)
                            boxes.add(new net.minecraft.world.level.levelgen.structure.BoundingBox(b.minX() - 2, level.getMinBuildHeight(), b.minZ() - 2,
                                    b.maxX() + 2, b.maxY() + 2, b.maxZ() + 2));
                        } else if (piece instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece pe
                                && pe.getElement().getProjection() == net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool.Projection.TERRAIN_MATCHING) {
                            // terrain-matching jigsaw pieces (village paths) follow each column's ground, far outside the
                            // box on this world's steeper slopes: exempt the footprint's full column
                            boxes.add(new net.minecraft.world.level.levelgen.structure.BoundingBox(b.minX() - 2, level.getMinBuildHeight(), b.minZ() - 2,
                                    b.maxX() + 2, level.getMaxBuildHeight(), b.maxZ() + 2));
                        } else
                        boxes.add(new net.minecraft.world.level.levelgen.structure.BoundingBox(b.minX() - 2, b.minY() - 8, b.minZ() - 2,
                                b.maxX() + 2, b.maxY() + (shaft ? 16 : 2), b.maxZ() + 2));
                    }
                }
            }
        }
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (ChunkPos p : chunks) {
            minX = Math.min(minX, p.getMinBlockX()); minZ = Math.min(minZ, p.getMinBlockZ());
            maxX = Math.max(maxX, p.getMaxBlockX()); maxZ = Math.max(maxZ, p.getMaxBlockZ());
        }
        int w = maxX - minX + 1, d = maxZ - minZ + 1;
        int[][] surf = new int[w][d];
        BufferedImage top = new BufferedImage(w, d, BufferedImage.TYPE_INT_RGB);
        int minS = Integer.MAX_VALUE, maxS = Integer.MIN_VALUE, bedrockOk = 0, bedrockBad = 0;
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (ChunkPos p : chunks) {
            ChunkAccess ch = level.getChunk(p.x, p.z);
            LevelChunkSection[] secs = ch.getSections();
            for (int si = 0; si < secs.length; si++) {
                LevelChunkSection s = secs[si];
                if (s.hasOnlyAir()) continue;
                int sy = level.getSectionYFromSectionIndex(si) << 4;
                var secBox = new net.minecraft.world.level.levelgen.structure.BoundingBox(p.getMinBlockX(), sy, p.getMinBlockZ(), p.getMaxBlockX(), sy + 15, p.getMaxBlockZ());
                List<net.minecraft.world.level.levelgen.structure.BoundingBox> here = boxes.stream().filter(b -> b.intersects(secBox)).toList();
                for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                    BlockState st = s.getBlockState(x, y, z);
                    if (st.isAir()) continue;
                    // vanilla dungeons are kept (owner's decision): their chest and spawner count as structure blocks
                    // and mineshafts hang chains from their beams up to the roof, past their pieces' boxes
                    boolean inStructure = st.is(net.minecraft.world.level.block.Blocks.CHEST) || st.is(net.minecraft.world.level.block.Blocks.SPAWNER)
                            || st.is(net.minecraft.world.level.block.Blocks.CHAIN);
                    if (!inStructure && !here.isEmpty()) {
                        int bx = p.getMinBlockX() + x, by = sy + y, bz = p.getMinBlockZ() + z;
                        for (var b : here) if (b.isInside(bx, by, bz)) { inStructure = true; break; }
                    }
                    (inStructure ? structureCounts : counts).merge(st.getBlock(), 1L, Long::sum);
                    if (!inStructure && !st.is(GENERATION_WHITELIST)) {
                        var l = where.computeIfAbsent(st.getBlock(), k -> new ArrayList<>());
                        if (l.size() < 4) l.add(new BlockPos(p.getMinBlockX() + x, sy + y, p.getMinBlockZ() + z));
                    }
                }
            }
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                int y = ch.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                int gx = p.getMinBlockX() + x - minX, gz = p.getMinBlockZ() + z - minZ;
                surf[gx][gz] = y;
                minS = Math.min(minS, y); maxS = Math.max(maxS, y);
                mp.set(p.getMinBlockX() + x, y, p.getMinBlockZ() + z);
                BlockState st = ch.getBlockState(mp);
                MapColor mc = st.getMapColor(level, mp);
                top.setRGB(gx, gz, mc == MapColor.NONE ? 0 : mc.col);
                if (ch.getBlockState(mp.setY(level.getMinBuildHeight())).is(Blocks.BEDROCK)) bedrockOk++; else bedrockBad++;
            }
        }
        // hill shading
        for (int x = 1; x < w; x++) for (int z = 1; z < d; z++) {
            int rgb = top.getRGB(x, z);
            double sh = Math.max(0.5, Math.min(1.35, 1.0 + (surf[x][z] - surf[x - 1][z - 1]) * 0.08));
            int r = (int) Math.min(255, ((rgb >> 16) & 255) * sh), g = (int) Math.min(255, ((rgb >> 8) & 255) * sh), b = (int) Math.min(255, (rgb & 255) * sh);
            top.setRGB(x, z, (r << 16) | (g << 8) | b);
        }
        ImageIO.write(top, "png", out.resolve(name + "_top.png").toFile());
        int icx = (minX + maxX) / 2, icz = (minZ + maxZ) / 2, isz = Math.min(w, 160) - 2;
        IsoRender.render(level, icx, icz, isz, out.resolve(name + "_iso.png"));
        if (IsoRender.waterFraction(level, icx, icz, isz) > 0.3) IsoRender.render(level, icx, icz, isz, out.resolve(name + "_iso_seabed.png"), true);
        // vertical section through the middle row (x across, y up)
        int midZ = (minZ + maxZ) / 2;
        int y0 = level.getMinBuildHeight(), y1 = Math.min(level.getMaxBuildHeight() - 1, maxS + 24);
        int h = y1 - y0 + 1;
        BufferedImage sec = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < w; x++) {
            for (int yy = 0; yy < h; yy++) {
                int y = y0 + yy;
                mp.set(minX + x, y, midZ);
                BlockState st = level.getBlockState(mp);
                int col;
                if (st.isAir()) col = y > TerrainConstants.SEA_LEVEL ? 0xBFD8F0 : 0x202020;
                else { MapColor mc = st.getMapColor(level, mp); col = mc == MapColor.NONE ? 0xFF00FF : mc.col; }
                sec.setRGB(x, h - 1 - yy, col);
            }
        }
        ImageIO.write(sec, "png", out.resolve(name + "_section_z" + midZ + "_y" + y0 + "-" + y1 + ".png").toFile());
        // horizontal slice through the giant cavern layer: open space dark (water blue), rock by map colour
        int sy = -275;
        BufferedImage slice = new BufferedImage(w, d, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) {
            BlockState st = level.getBlockState(mp.set(minX + x, sy, minZ + z));
            int col = st.isAir() ? 0x101418 : st.is(net.minecraft.world.level.block.Blocks.WATER) ? 0x2040A0
                    : st.is(net.minecraft.world.level.block.Blocks.LAVA) ? 0xE05010 : st.getMapColor(level, mp).col;
            slice.setRGB(x, z, col);
        }
        ImageIO.write(slice, "png", out.resolve(name + "_slice_y" + sy + ".png").toFile());

        rep.printf("  surface Y range %d..%d; bedrock at floor in %d/%d columns%n", minS, maxS, bedrockOk, bedrockOk + bedrockBad);
        stepCheck(level, minX, minZ, w, d, rep);
        if (!structureCounts.isEmpty()) {
            rep.printf("  blocks inside structure pieces (not terrain, not checked): %d kinds, %d blocks%n", structureCounts.size(),
                    structureCounts.values().stream().mapToLong(Long::longValue).sum());
        }
        var whitelist = BuiltInRegistries.BLOCK.getTag(GENERATION_WHITELIST);
        List<Map.Entry<Block, Long>> sorted = new ArrayList<>(counts.entrySet());
        sorted.sort(Map.Entry.<Block, Long>comparingByValue().reversed());
        for (var e : sorted) {
            boolean ok = whitelist.isEmpty() || e.getKey().builtInRegistryHolder().is(GENERATION_WHITELIST);
            if (!ok) notWhitelisted.add(e.getKey().builtInRegistryHolder().key());
            rep.printf("    %-44s %12d%s%n", BuiltInRegistries.BLOCK.getKey(e.getKey()), e.getValue(), ok && !where.containsKey(e.getKey()) ? "" : (ok ? "   at " : "   <-- NOT WHITELISTED at ")
                    + where.getOrDefault(e.getKey(), List.of()).stream().map(q -> q.getX() + "," + q.getY() + "," + q.getZ()).toList());
        }
        rep.flush();
    }
}
