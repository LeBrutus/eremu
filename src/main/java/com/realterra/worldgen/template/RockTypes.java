package com.realterra.worldgen.template;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

/**
 * {@code data/realterra/config/realterra_rock_types.json} (spec Part B 6.4): rock palettes (weighted blocks plus a
 * slab, or bands bottom to top), and per biome the palette, relative densities per rock type and modifiers. The marker
 * swap is here; shapes come from the templates (or the mod's own small rock types).
 */
public final class RockTypes {
    public static final class Palette {
        public final String name;
        final Block[] blocks; final double[] cum;
        final Block[] bands; final int bandMin, bandMax;
        final Block slab;
        Palette(String name, Block[] blocks, double[] cum, Block[] bands, int bandMin, int bandMax, Block slab) {
            this.name = name; this.blocks = blocks; this.cum = cum; this.bands = bands; this.bandMin = bandMin; this.bandMax = bandMax; this.slab = slab;
        }
        public boolean banded() { return bands.length > 0; }
        /** Blocks by weight, most common first (main, accent, third). */
        public Block rank(int k) { return blocks.length == 0 ? bands[Math.min(k, bands.length - 1)] : blocks[Math.min(k, blocks.length - 1)]; }
        public Block slab() { return slab; }
    }

    public record BiomeRocks(String palette, Map<String, Double> types, Set<String> modifiers) {}

    public final Map<String, Palette> palettes = new TreeMap<>();
    public final Map<String, BiomeRocks> biomes = new TreeMap<>();

    RockTypes(JsonObject root, List<String> problems) {
        if (root == null) { problems.add("config/realterra_rock_types.json missing"); return; }
        for (var e : root.getAsJsonObject("palettes").entrySet()) {
            JsonObject o = e.getValue().getAsJsonObject();
            List<Map.Entry<Block, Double>> bl = new ArrayList<>();
            if (o.has("blocks")) for (var b : o.getAsJsonObject("blocks").entrySet()) {
                Block blk = block(b.getKey(), e.getKey(), problems);
                if (blk != null) bl.add(Map.entry(blk, b.getValue().getAsDouble()));
            }
            bl.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
            Block[] blocks = new Block[bl.size()];
            double[] cum = new double[bl.size()];
            double t = 0;
            for (int i = 0; i < bl.size(); i++) { blocks[i] = bl.get(i).getKey(); t += bl.get(i).getValue(); cum[i] = t; }
            for (int i = 0; i < cum.length; i++) cum[i] /= t;
            List<Block> bands = new ArrayList<>();
            if (o.has("bands_bottom_to_top")) for (JsonElement b : o.getAsJsonArray("bands_bottom_to_top")) { Block x = block(b.getAsString(), e.getKey(), problems); if (x != null) bands.add(x); }
            int bmin = 2, bmax = 4;
            if (o.has("band_thickness")) { bmin = o.getAsJsonArray("band_thickness").get(0).getAsInt(); bmax = o.getAsJsonArray("band_thickness").get(1).getAsInt(); }
            Block slab = o.has("slab") ? block(o.get("slab").getAsString(), e.getKey(), problems) : null;
            if (blocks.length == 0 && bands.isEmpty()) { problems.add("rock palette " + e.getKey() + " has no blocks"); continue; }
            palettes.put(e.getKey(), new Palette(e.getKey(), blocks, cum, bands.toArray(new Block[0]), bmin, bmax, slab));
        }
        for (var e : root.getAsJsonObject("biomes").entrySet()) {
            JsonObject o = e.getValue().getAsJsonObject();
            Map<String, Double> types = new LinkedHashMap<>();
            if (o.has("types")) for (var t : o.getAsJsonObject("types").entrySet()) types.put(t.getKey(), t.getValue().getAsDouble());
            Set<String> mods = new TreeSet<>();
            if (o.has("modifiers")) for (JsonElement m : o.getAsJsonArray("modifiers")) mods.add(m.getAsString());
            String pal = o.has("palette") ? o.get("palette").getAsString() : "grey_stone";
            // "oceans" names no palette on purpose: each ocean biome takes its nearest land biome's palette
            // (tools/rocks.py picks it at generation time), so its text is not a palette id
            if (!palettes.containsKey(pal) && !e.getKey().equals("oceans")) problems.add("rock biome " + e.getKey() + " uses unknown palette " + pal);
            biomes.put(e.getKey(), new BiomeRocks(pal, types, mods));
        }
    }

    private static Block block(String id, String where, List<String> problems) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null || !BuiltInRegistries.BLOCK.containsKey(rl)) { problems.add("rock palette " + where + ": unknown block " + id); return null; }
        return BuiltInRegistries.BLOCK.get(rl);
    }

    // ------------------------------------------------------------------------------------------- marker swap
    /** Smooth value noise 0..1 at a block (cell size 3): neighbouring blocks get the same palette pick, so they cluster. */
    static double cluster(long seed, int x, int y, int z) {
        double fx = x / 3.0, fy = y / 3.0, fz = z / 3.0;
        int ix = (int) Math.floor(fx), iy = (int) Math.floor(fy), iz = (int) Math.floor(fz);
        double tx = fx - ix, ty = fy - iy, tz = fz - iz;
        tx = tx * tx * (3 - 2 * tx); ty = ty * ty * (3 - 2 * ty); tz = tz * tz * (3 - 2 * tz);
        double v = 0;
        for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) for (int c = 0; c < 2; c++)
            v += hash(seed, ix + a, iy + b, iz + c) * (a == 0 ? 1 - tx : tx) * (b == 0 ? 1 - ty : ty) * (c == 0 ? 1 - tz : tz);
        return v;
    }

    static double hash(long seed, int x, int y, int z) {
        long h = seed ^ x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L;
        h = (h ^ (h >>> 31)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return ((h ^ (h >>> 31)) >>> 11) * 0x1.0p-53;
    }

    /** Band block for world height y (bands bottom to top, repeating, thickness varying by seed). */
    static Block band(Palette p, long seed, int y) {
        int span = 0;
        int[] th = new int[p.bands.length];
        for (int i = 0; i < th.length; i++) { th[i] = p.bandMin + (int) (hash(seed, i, 0, 7) * (p.bandMax - p.bandMin + 1)); span += th[i]; }
        int k = Math.floorMod(y, span);
        for (int i = 0; i < th.length; i++) { if (k < th[i]) return p.bands[i]; k -= th[i]; }
        return p.bands[0];
    }

    /**
     * The block a rock marker becomes at a world position. Non-marker blocks are returned unchanged.
     * moss: whether the biome has a moss modifier (green wool becomes moss, else the main block).
     */
    public static BlockState swap(Palette p, BlockState s, int x, int y, int z, long seed, boolean moss) {
        Block b = s.getBlock();
        int rank;
        if (b == Blocks.WHITE_WOOL) rank = -1;
        else if (b == Blocks.LIGHT_GRAY_WOOL) rank = 1;
        else if (b == Blocks.GRAY_WOOL) rank = 2;
        else if (b == Blocks.GREEN_WOOL) { if (moss) return Blocks.MOSS_BLOCK.defaultBlockState(); rank = -1; }
        else if (b == Blocks.SMOOTH_STONE_SLAB) {
            Block slab = p.slab != null ? p.slab : Blocks.STONE_SLAB;
            return slab.defaultBlockState().setValue(SlabBlock.TYPE, s.getValue(SlabBlock.TYPE));
        } else return s;
        if (p.banded()) return band(p, seed, y).defaultBlockState();
        if (rank >= 0) return p.rank(rank).defaultBlockState();
        // trilinear value noise bunches near 0.5: stretch it back towards the weights' 0..1 spread
        double v = Math.max(0, Math.min(1, 0.5 + (cluster(seed, x, y, z) - 0.5) * 2.2));
        for (int i = 0; i < p.cum.length; i++) if (v <= p.cum[i]) return p.blocks[i].defaultBlockState();
        return p.blocks[0].defaultBlockState();
    }
}
