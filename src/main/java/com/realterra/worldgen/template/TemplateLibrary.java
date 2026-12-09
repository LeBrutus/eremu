package com.realterra.worldgen.template;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.realterra.RealTerra;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.Property;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * The owner's template ZIP (spec Part B 6, Part C): trees, fallen logs / stumps / broken trunks and rocks as vanilla
 * structure files under {@code data/realterra/structure/}, listed in {@code data/realterra/templates_manifest.json}.
 * Loaded once per resource reload (lazily, on first use). Block ids are resolved strictly: an id the registry does not
 * know is remapped through {@link #REMAP} or reported (log error and {@link #problems()}), never loaded as air.
 */
public final class TemplateLibrary {
    /** Old or proposed block ids the templates may use, mapped to the registered ones (none needed for v8). */
    static final Map<String, String> REMAP = Map.of();

    /** One template: blocks relative to its origin; dy 0 is the first layer above ground (buried layers are dy < 0). */
    public record Template(String path, String category, String species, String size, int footprint, int height,
                           int[] dx, int[] dy, int[] dz, BlockState[] states) {
        public int blocks() { return states.length; }
        /** Half the footprint: how far a block may stand from the origin column. */
        public int radius() { return footprint / 2; }
    }

    private static volatile TemplateLibrary current;
    private static volatile ResourceManager loadedFrom;

    public final Map<String, Map<String, List<Template>>> trees = new TreeMap<>();   // species folder -> size -> templates
    public final Map<String, List<Template>> logs = new TreeMap<>();                // fallen / stump / broken_trunk
    public final Map<String, List<Template>> rocks = new TreeMap<>();               // rock type
    public final List<Template> all = new ArrayList<>();
    private final List<String> problems = new ArrayList<>();
    public final TreeVariants variants;
    public final RockTypes rockTypes;

    /** The library for this server's resources (reloaded when the resource manager changes). */
    public static TemplateLibrary get(ResourceManager rm) {
        TemplateLibrary l = current;
        if (l != null && loadedFrom == rm) return l;
        synchronized (TemplateLibrary.class) {
            if (current == null || loadedFrom != rm) {
                current = new TemplateLibrary(rm);
                loadedFrom = rm;
            }
            return current;
        }
    }

    /** The last loaded library (null before any server loaded one). */
    public static TemplateLibrary last() { return current; }

    public List<String> problems() { return Collections.unmodifiableList(problems); }

    private TemplateLibrary(ResourceManager rm) {
        JsonObject manifest = json(rm, "templates_manifest.json");
        variants = new TreeVariants(json(rm, "config/tree_variants.json"), problems);
        rockTypes = new RockTypes(json(rm, "config/realterra_rock_types.json"), problems);
        if (manifest == null) {
            problems.add("templates_manifest.json missing");
        } else {
            for (var e : manifest.getAsJsonArray("templates")) {
                JsonObject o = e.getAsJsonObject();
                String path = o.get("path").getAsString();
                ResourceLocation file = RealTerra.id("structure/" + path + ".nbt");
                var res = rm.getResource(file);
                if (res.isEmpty()) { problems.add("manifest lists a missing file: " + path); continue; }
                try (var in = res.get().open()) {
                    CompoundTag tag = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
                    var origin = o.getAsJsonArray("origin");
                    var fp = o.getAsJsonArray("footprint");
                    Template t = read(tag, path, o.get("category").getAsString(), o.get("species").getAsString(),
                            o.has("size") && !o.get("size").isJsonNull() ? o.get("size").getAsString() : "",
                            Math.max(fp.get(0).getAsInt(), fp.get(1).getAsInt()), o.get("height").getAsInt(),
                            origin.get(0).getAsInt(), origin.get(1).getAsInt(), origin.get(2).getAsInt(),
                            o.has("ground_offset") ? o.get("ground_offset").getAsInt() : 0);
                    if (t == null) continue;
                    all.add(t);
                    switch (t.category()) {
                        case "tree" -> trees.computeIfAbsent(folder(path, 1), k -> new TreeMap<>()).computeIfAbsent(t.size(), k -> new ArrayList<>()).add(t);
                        case "log" -> logs.computeIfAbsent(folder(path, 1), k -> new ArrayList<>()).add(t);
                        case "rock" -> rocks.computeIfAbsent(folder(path, 1), k -> new ArrayList<>()).add(t);
                        default -> problems.add("unknown category " + t.category() + " for " + path);
                    }
                } catch (Exception ex) {
                    problems.add("cannot read " + path + ": " + ex);
                }
            }
        }
        for (String f : variants.folders()) if (!trees.containsKey(f)) problems.add("tree_variants.json names a missing tree folder: trees/" + f);
        if (problems.isEmpty()) RealTerra.LOGGER.info("RealTerra templates: {} trees, {} logs, {} rocks", count(trees), logs.values().stream().mapToInt(List::size).sum(), rocks.values().stream().mapToInt(List::size).sum());
        else RealTerra.LOGGER.error("RealTerra templates: {} problems: {}", problems.size(), problems.size() > 20 ? problems.subList(0, 20) + " ..." : problems);
    }

    private static int count(Map<String, Map<String, List<Template>>> m) {
        int n = 0;
        for (var v : m.values()) for (var l : v.values()) n += l.size();
        return n;
    }

    /** Path segment k: trees/spruce/medium/x -> 1 is "spruce". */
    private static String folder(String path, int k) {
        String[] p = path.split("/");
        return p.length > k ? p[k] : "";
    }

    static JsonObject json(ResourceManager rm, String path) {
        var res = rm.getResource(RealTerra.id(path));
        if (res.isEmpty()) return null;
        try (var r = new InputStreamReader(res.get().open(), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(r).getAsJsonObject();
        } catch (Exception e) {
            RealTerra.LOGGER.error("RealTerra: cannot read {}: {}", path, e.toString());
            return null;
        }
    }

    private Template read(CompoundTag tag, String path, String category, String species, String size, int footprint, int height,
                          int ox, int oy, int oz, int groundOffset) {
        ListTag pal = tag.getList("palette", 10);
        BlockState[] states = new BlockState[pal.size()];
        boolean bad = false;
        for (int i = 0; i < pal.size(); i++) {
            states[i] = state(pal.getCompound(i), path);
            if (states[i] == null) bad = true;
        }
        if (bad) return null;
        ListTag list = tag.getList("blocks", 10);
        int n = list.size();
        int[] dx = new int[n], dy = new int[n], dz = new int[n];
        BlockState[] st = new BlockState[n];
        int k = 0;
        for (int i = 0; i < n; i++) {
            CompoundTag c = list.getCompound(i);
            BlockState s = states[c.getInt("state")];
            if (s.isAir()) continue;   // never write air (Part C 1)
            ListTag p = c.getList("pos", 3);
            dx[k] = p.getInt(0) - ox; dy[k] = p.getInt(1) - oy - groundOffset; dz[k] = p.getInt(2) - oz; st[k] = s;
            k++;
        }
        return new Template(path, category, species, size, footprint, height, Arrays.copyOf(dx, k), Arrays.copyOf(dy, k), Arrays.copyOf(dz, k), Arrays.copyOf(st, k));
    }

    /** A palette entry as a block state; null (and a problem) for an id the registry does not know. */
    private BlockState state(CompoundTag e, String path) {
        String name = e.getString("Name");
        name = REMAP.getOrDefault(name, name);
        ResourceLocation id = ResourceLocation.tryParse(name);
        if (id == null || !BuiltInRegistries.BLOCK.containsKey(id)) {
            problems.add("unknown block " + e.getString("Name") + " in " + path);
            return null;
        }
        Block b = BuiltInRegistries.BLOCK.get(id);
        BlockState s = b.defaultBlockState();
        CompoundTag props = e.getCompound("Properties");
        StateDefinition<Block, BlockState> def = b.getStateDefinition();
        for (String key : props.getAllKeys()) {
            Property<?> p = def.getProperty(key);
            if (p == null) { problems.add("block " + name + " has no property " + key + " (" + path + ")"); continue; }
            s = set(s, p, props.getString(key), path);
        }
        return s;
    }

    private <T extends Comparable<T>> BlockState set(BlockState s, Property<T> p, String v, String path) {
        var val = p.getValue(v);
        if (val.isEmpty()) { problems.add("bad value " + p.getName() + "=" + v + " (" + path + ")"); return s; }
        return s.setValue(p, val.get());
    }

    /** Templates of a tree folder with the given sizes (empty: every size but landmark). */
    public List<Template> trees(String folder, Collection<String> sizes) {
        var m = trees.get(folder);
        if (m == null) return List.of();
        List<Template> out = new ArrayList<>();
        for (var e : m.entrySet())
            if (sizes.isEmpty() ? !e.getKey().equals("landmark") : sizes.contains(e.getKey())) out.addAll(e.getValue());
        return out;
    }

    static boolean isAir(BlockState s) { return s.isAir() || s.is(Blocks.STRUCTURE_VOID); }
}
