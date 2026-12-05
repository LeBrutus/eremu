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

    private static void run(MinecraftServer server, int radius) throws Exception {
        ServerLevel level = server.overworld();
        Path out = server.getWorldPath(LevelResource.ROOT).resolve("realterra-selftest");
        Files.createDirectories(out);
        PrintWriter rep = new PrintWriter(Files.newBufferedWriter(out.resolve("report.txt")));
        rep.printf("RealTerra self test, seed %d%n", level.getSeed());
        rep.printf("Dimension: minY %d height %d, sea level %d%n", level.getMinBuildHeight(), level.getHeight(), level.getSeaLevel());

        String maps = System.getProperty("realterra.selftest.maps", "32768:32,8192:8");
        for (String m : maps.split(",")) {
            if (m.isBlank()) continue;
            String[] p = m.split(":");
            long t0 = System.nanoTime();
            var res = WorldMaps.render(level, 0, 0, Integer.parseInt(p[0]), Integer.parseInt(p[1]), out, "noise_" + p[0]);
            rep.printf("Noise map %s: base height %.0f..%.0f (%.1fs) -> %s%n", m, res.minH(), res.maxH(), (System.nanoTime() - t0) / 1e9, res.heightPng().getFileName());
            for (var e : res.biomeCounts().entrySet()) rep.printf("    %-48s %d%n", e.getKey(), e.getValue());
        }

        List<int[]> centers = new ArrayList<>();
        for (String c : System.getProperty("realterra.selftest.centers", "0,0").split(";")) {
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
                while (!all.isDone()) {
                    if (!cache.pollTask()) LockSupport.parkNanos(200_000);
                }
                cache.tick(() -> true, true);
            }
            long nanos = System.nanoTime() - t0;
            totalNanos += nanos;
            totalChunks += order.size();
            rep.printf("%nArea around %d,%d: %d chunks in %.1fs (%.1f ms/chunk)%n", c[0], c[1], order.size(), nanos / 1e9, nanos / 1e6 / order.size());
            scan(level, order, rep, out, "area_" + c[0] + "_" + c[1], notWhitelisted);
        }
        rep.printf("%nTotal: %d chunks, %.1f ms/chunk%n", totalChunks, totalNanos / 1e6 / Math.max(1, totalChunks));
        rep.printf("Blocks outside #realterra:generation_whitelist: %s%n", notWhitelisted.isEmpty() ? "none" : notWhitelisted);
        rep.close();
        RealTerra.LOGGER.info("Self test written to {}", out.toAbsolutePath());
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
        Map<Block, Long> structureCounts = new HashMap<>();
        List<net.minecraft.world.level.levelgen.structure.BoundingBox> boxes = new ArrayList<>();
        Set<Long> seenStarts = new HashSet<>();
        for (ChunkPos p : chunks) {
            for (var ref : level.getChunk(p.x, p.z).getAllReferences().entrySet()) {
                for (long startChunk : ref.getValue()) {
                    if (!seenStarts.add(startChunk ^ ((long) ref.getKey().hashCode() << 1))) continue;
                    ChunkPos sp = new ChunkPos(startChunk);
                    var start = level.getChunk(sp.x, sp.z, ChunkStatus.STRUCTURE_STARTS).getStartForStructure(ref.getKey());
                    if (start != null && start.isValid()) for (var piece : start.getPieces()) boxes.add(piece.getBoundingBox());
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
                    boolean inStructure = false;
                    if (!here.isEmpty()) {
                        int bx = p.getMinBlockX() + x, by = sy + y, bz = p.getMinBlockZ() + z;
                        for (var b : here) if (b.isInside(bx, by, bz)) { inStructure = true; break; }
                    }
                    (inStructure ? structureCounts : counts).merge(st.getBlock(), 1L, Long::sum);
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
        IsoRender.render(level, (minX + maxX) / 2, (minZ + maxZ) / 2, Math.min(w, 160) - 2, out.resolve(name + "_iso.png"));
        // vertical section through the middle row (x across, y up)
        int midZ = (minZ + maxZ) / 2;
        int y0 = Math.max(level.getMinBuildHeight(), Math.min(minS, TerrainConstants.SEA_LEVEL) - 128), y1 = Math.min(level.getMaxBuildHeight() - 1, maxS + 24);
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
            rep.printf("    %-44s %12d%s%n", BuiltInRegistries.BLOCK.getKey(e.getKey()), e.getValue(), ok ? "" : "   <-- NOT WHITELISTED");
        }
        rep.flush();
    }
}
