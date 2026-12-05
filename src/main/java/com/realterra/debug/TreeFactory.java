package com.realterra.debug;

import com.realterra.RealTerra;
import com.realterra.worldgen.tree.TemplateTreeFeature;
import com.realterra.worldgen.tree.TreeBuilder;
import com.realterra.worldgen.tree.TreeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.List;

/**
 * Tree factory (offline tool, spec "Signature species"): builds many candidates of a species with the same rules
 * the generator uses, saves each as a structure file sorted into small / medium / large by height, and draws a
 * contact sheet (front and side view of each) to pick the keepers from. Kept files go to
 * src/main/resources/data/realterra/structure/trees/&lt;species&gt;/.
 */
public final class TreeFactory {
    private TreeFactory() {}

    public static TreeSpecies species(MinecraftServer server, String name) {
        var reg = server.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        var cf = reg.get(RealTerra.id("tree/" + name));
        if (cf == null || !(cf.config() instanceof TreeSpecies sp)) throw new IllegalArgumentException("no tree species realterra:tree/" + name);
        return sp;
    }

    public record Candidate(long seed, int height, String sizeClass, Path file) {}

    public static List<Candidate> run(MinecraftServer server, String name, int count, long seed0, Path dir) throws Exception {
        TreeSpecies sp = species(server, name);
        double lo = sp.p("height_min", 8), hi = Math.max(lo + 1, sp.p("height_max", 14));
        List<Candidate> out = new ArrayList<>();
        List<TreeBuilder.Shape> shapes = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            long seed = seed0 + i * 7919L;
            TreeBuilder.Shape s = TreeBuilder.build(sp, seed);
            double f = (s.height() - lo) / (hi - lo);
            String cls = f < 0.33 ? "small" : f < 0.66 ? "medium" : "large";
            Path file = dir.resolve(name).resolve(cls).resolve(name + "_" + seed + ".nbt");
            Files.createDirectories(file.getParent());
            NbtIo.writeCompressed(TemplateTreeFeature.write(s, seed, name), file);
            out.add(new Candidate(seed, s.height(), cls, file));
            shapes.add(s);
        }
        sheet(shapes, out, dir.resolve(name + "_sheet.png"), name);
        return out;
    }

    // ---------------------------------------------------------------- contact sheet

    private static final Map<BlockState, Integer> COLOURS = new HashMap<>();

    static int colour(BlockState s) {
        return COLOURS.computeIfAbsent(s, TreeFactory::computeColour);
    }

    private static int computeColour(BlockState s) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(s.getBlock());
        String path = id.getPath();
        if (path.endsWith("_bark_slab")) path = path.replace("_bark_slab", "_log");
        else if (path.endsWith("_wood")) path = path.replace("_wood", "_log");
        try (var in = TreeFactory.class.getResourceAsStream("/assets/" + id.getNamespace() + "/textures/block/" + path + ".png")) {
            if (in != null) {
                BufferedImage img = ImageIO.read(in);
                long r = 0, g = 0, b = 0, n = 0;
                for (int x = 0; x < img.getWidth(); x++) for (int y = 0; y < Math.min(16, img.getHeight()); y++) {
                    int c = img.getRGB(x, y);
                    if ((c >>> 24) < 128) continue;
                    r += c >> 16 & 255; g += c >> 8 & 255; b += c & 255; n++;
                }
                if (n > 0) {
                    int c = (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
                    if (id.getNamespace().equals("minecraft") && s.getBlock() instanceof LeavesBlock && !path.contains("cherry") && !path.contains("azalea"))
                        c = tint(c, path.startsWith("spruce") ? 0x619961 : path.startsWith("birch") ? 0x80A755 : 0x48B518);
                    return c;
                }
            }
        } catch (Exception ignored) {}
        return s.getBlock().defaultMapColor().col;
    }

    private static int tint(int c, int t) {
        return ((c >> 16 & 255) * (t >> 16 & 255) / 255) << 16 | ((c >> 8 & 255) * (t >> 8 & 255) / 255) << 8 | (c & 255) * (t & 255) / 255;
    }

    /** Front (looking north) and side (looking west) view of each tree, 3 pixels per block. */
    static void sheet(List<TreeBuilder.Shape> shapes, List<Candidate> cands, Path file, String name) throws Exception {
        int px = 3, maxH = 0, maxR = 0;
        for (var s : shapes) { maxH = Math.max(maxH, s.height() + 3); maxR = Math.max(maxR, s.reach() + 1); }
        int cellW = (2 * maxR + 1) * px * 2 + 12, cellH = (maxH + 3) * px + 16;
        int cols = Math.min(shapes.size(), Math.max(1, 1600 / cellW));
        int rows = (shapes.size() + cols - 1) / cols;
        BufferedImage img = new BufferedImage(cols * cellW, rows * cellH + 18, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0xBCD4EC));
        g.fillRect(0, 0, img.getWidth(), img.getHeight());
        g.setColor(Color.BLACK);
        g.drawString(name + ": " + shapes.size() + " candidates (front and side view)", 4, 13);
        for (int i = 0; i < shapes.size(); i++) {
            int ox = (i % cols) * cellW, oy = (i / cols) * cellH + 18;
            for (int view = 0; view < 2; view++) draw(img, shapes.get(i), ox + view * ((2 * maxR + 1) * px + 6), oy, maxR, maxH, px, view);
            g.setColor(Color.BLACK);
            g.drawString("#" + i + " h" + cands.get(i).height() + " " + cands.get(i).sizeClass(), ox + 2, oy + cellH - 4);
        }
        g.dispose();
        ImageIO.write(img, "png", file.toFile());
    }

    private static void draw(BufferedImage img, TreeBuilder.Shape s, int ox, int oy, int maxR, int maxH, int px, int view) {
        int w = 2 * maxR + 1;
        int[][] depth = new int[w][maxH + 4];
        BlockState[][] st = new BlockState[w][maxH + 4];
        for (int[] d : depth) Arrays.fill(d, Integer.MAX_VALUE);
        for (var e : s.blocks().entrySet()) {
            BlockPos p = e.getKey();
            int u = (view == 0 ? p.getX() : p.getZ()) + maxR, dpt = view == 0 ? p.getZ() : -p.getX();
            int v = p.getY() + 2;
            if (u < 0 || u >= w || v < 0 || v >= maxH + 4) continue;
            if (dpt < depth[u][v]) { depth[u][v] = dpt; st[u][v] = e.getValue(); }
        }
        for (int u = 0; u < w; u++) for (int v = 0; v < maxH + 4; v++) {
            if (st[u][v] == null) continue;
            int c = colour(st[u][v]);
            double shade = Math.max(0.55, 1.0 - (depth[u][v] + maxR) / (double) (4 * maxR + 2) * 0.6);
            c = (int) ((c >> 16 & 255) * shade) << 16 | (int) ((c >> 8 & 255) * shade) << 8 | (int) ((c & 255) * shade);
            boolean half = st[u][v].getBlock() instanceof SlabBlock;
            boolean top = half && st[u][v].getValue(SlabBlock.TYPE) == SlabType.TOP;
            for (int a = 0; a < px; a++) for (int b = 0; b < px; b++) {
                if (half && (top ? b >= px / 2 + 1 : b < px / 2)) continue;
                img.setRGB(ox + u * px + a, oy + (maxH + 3 - v) * px + b, c);
            }
        }
    }
}
