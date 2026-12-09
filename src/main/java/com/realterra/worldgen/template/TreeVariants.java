package com.realterra.worldgen.template;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code data/realterra/config/tree_variants.json} (spec Part B 6.3): each species name used by the biomes maps to a
 * template folder, an optional size filter and swaps. Swaps are applied at placement and cached per variant:
 * a leaf swap keeps {@code distance}, {@code persistent} and {@code waterlogged}; a wood swap keeps {@code axis};
 * bark slabs follow the wood swap and keep {@code type}; removing leaves drops every leaf block.
 */
public final class TreeVariants {
    public record Variant(String name, String folder, List<String> sizes, List<Block> leaves, Block leavesAlt, double altShare,
                          String wood, boolean removeLeaves, String landmarkFolder) {}

    private final Map<String, Variant> byName = new TreeMap<>();

    TreeVariants(JsonObject root, List<String> problems) {
        if (root == null) { problems.add("config/tree_variants.json missing"); return; }
        for (var e : root.getAsJsonObject("variants").entrySet()) {
            JsonObject o = e.getValue().getAsJsonObject();
            List<String> sizes = new ArrayList<>();
            if (o.has("sizes")) for (JsonElement s : o.getAsJsonArray("sizes")) sizes.add(s.getAsString());
            List<Block> leaves = new ArrayList<>();
            if (o.has("leaves")) {
                JsonElement l = o.get("leaves");
                if (l.isJsonArray()) for (JsonElement s : l.getAsJsonArray()) leaves.add(block(s.getAsString(), e.getKey(), problems));
                else leaves.add(block(l.getAsString(), e.getKey(), problems));
                leaves.removeIf(Objects::isNull);
            }
            Block alt = o.has("leaves_alt") ? block(o.get("leaves_alt").getAsString(), e.getKey(), problems) : null;
            String wood = o.has("wood") ? o.get("wood").getAsString() : null;
            if (wood != null && block(wood + "_wood", e.getKey(), problems) == null) wood = null;
            byName.put(e.getKey(), new Variant(e.getKey(), o.get("folder").getAsString(), sizes, leaves, alt,
                    o.has("leaves_alt_share") ? o.get("leaves_alt_share").getAsDouble() : 0,
                    wood, o.has("remove_leaves") && o.get("remove_leaves").getAsBoolean(),
                    o.has("landmark_folder") ? o.get("landmark_folder").getAsString() : null));
        }
    }

    private static Block block(String id, String variant, List<String> problems) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null || !BuiltInRegistries.BLOCK.containsKey(rl)) {
            problems.add("tree_variants.json: " + variant + " names unknown block " + id);
            return null;
        }
        return BuiltInRegistries.BLOCK.get(rl);
    }

    public Variant get(String name) { return byName.get(name); }
    public Set<String> names() { return byName.keySet(); }

    Set<String> folders() {
        Set<String> s = new TreeSet<>();
        for (Variant v : byName.values()) { s.add(v.folder()); if (v.landmarkFolder() != null) s.add(v.landmarkFolder()); }
        return s;
    }

    // ------------------------------------------------------------------------------------------- swaps
    /** Swap key: variant, leaf pick (index into leaves, or -1 for leaves_alt). */
    private static final Map<String, Map<BlockState, BlockState>> CACHE = new ConcurrentHashMap<>();
    private static final BlockState REMOVE = Blocks.AIR.defaultBlockState();

    /** Which leaf swap one tree gets: index into the leaves list, -1 for the alternative. */
    public static int leafPick(Variant v, double r1, double r2) {
        if (v == null) return 0;
        if (v.leavesAlt() != null && r1 < v.altShare()) return -1;
        return v.leaves().isEmpty() ? 0 : (int) (r2 * v.leaves().size()) % v.leaves().size();
    }

    /** The block a template block becomes for this variant and leaf pick; air means "do not place". */
    public static BlockState swap(Variant v, int pick, BlockState s) {
        if (v == null || v.leaves().isEmpty() && v.leavesAlt() == null && v.wood() == null && !v.removeLeaves()) return s;
        var m = CACHE.computeIfAbsent(v.name() + "#" + pick, k -> new ConcurrentHashMap<>());
        BlockState out = m.get(s);
        if (out == null) { out = compute(v, pick, s); m.put(s, out); }
        return out;
    }

    private static BlockState compute(Variant v, int pick, BlockState s) {
        if (s.is(BlockTags.LEAVES)) {
            if (v.removeLeaves()) return REMOVE;
            Block to = pick < 0 ? v.leavesAlt() : v.leaves().isEmpty() ? null : v.leaves().get(pick);
            if (to == null) return s;
            BlockState t = to.defaultBlockState();
            if (s.getBlock() instanceof LeavesBlock && to instanceof LeavesBlock)
                t = t.setValue(LeavesBlock.DISTANCE, s.getValue(LeavesBlock.DISTANCE)).setValue(LeavesBlock.PERSISTENT, s.getValue(LeavesBlock.PERSISTENT))
                        .setValue(LeavesBlock.WATERLOGGED, s.getValue(LeavesBlock.WATERLOGGED));
            return t;
        }
        if (v.wood() == null) return s;
        String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        if (s.getBlock() instanceof RotatedPillarBlock && (id.endsWith("_wood") || id.endsWith("_log"))) {
            Block to = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(v.wood() + (id.endsWith("_log") ? "_log" : "_wood")));
            if (to == Blocks.AIR) return s;
            return to.defaultBlockState().setValue(RotatedPillarBlock.AXIS, s.getValue(RotatedPillarBlock.AXIS));
        }
        if (s.getBlock() instanceof SlabBlock && id.endsWith("_bark_slab")) {
            String w = ResourceLocation.parse(v.wood()).getPath();
            Block to = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("realterra", w + "_bark_slab"));
            if (to == Blocks.AIR) return s;
            return to.defaultBlockState().setValue(SlabBlock.TYPE, s.getValue(SlabBlock.TYPE)).setValue(SlabBlock.WATERLOGGED, s.getValue(SlabBlock.WATERLOGGED));
        }
        return s;
    }
}
