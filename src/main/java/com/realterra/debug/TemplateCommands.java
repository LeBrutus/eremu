package com.realterra.debug;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.realterra.RealTerra;
import com.realterra.worldgen.template.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Operator commands for the owner's templates (spec Part B 6.6): tree, rock, log, gallery, savetree, templates check.
 * Places in front of the player, without the worldgen ground checks (so any template can be looked at anywhere).
 */
public final class TemplateCommands {
    private TemplateCommands() {}

    public static void register(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("tree")
                .then(Commands.argument("species", StringArgumentType.word())
                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(lib(c.getSource()).variants.names(), b))
                        .executes(c -> tree(c.getSource(), StringArgumentType.getString(c, "species"), "", -1))
                        .then(Commands.argument("size", StringArgumentType.word())
                                .executes(c -> tree(c.getSource(), StringArgumentType.getString(c, "species"), StringArgumentType.getString(c, "size"), -1))
                                .then(Commands.argument("index", IntegerArgumentType.integer(1))
                                        .executes(c -> tree(c.getSource(), StringArgumentType.getString(c, "species"), StringArgumentType.getString(c, "size"),
                                                IntegerArgumentType.getInteger(c, "index")))))));
        root.then(Commands.literal("rock")
                .then(Commands.argument("type", StringArgumentType.word())
                        .then(Commands.argument("palette", StringArgumentType.word())
                                .executes(c -> rock(c.getSource(), StringArgumentType.getString(c, "type"), StringArgumentType.getString(c, "palette"), -1))
                                .then(Commands.argument("index", IntegerArgumentType.integer(1))
                                        .executes(c -> rock(c.getSource(), StringArgumentType.getString(c, "type"), StringArgumentType.getString(c, "palette"),
                                                IntegerArgumentType.getInteger(c, "index")))))));
        root.then(Commands.literal("log")
                .then(Commands.argument("kind", StringArgumentType.word())
                        .then(Commands.argument("wood", StringArgumentType.greedyString())
                                .executes(c -> log(c.getSource(), StringArgumentType.getString(c, "kind"), StringArgumentType.getString(c, "wood"))))));
        root.then(Commands.literal("gallery")
                .then(Commands.argument("what", StringArgumentType.word())
                        .executes(c -> {
                            var src = c.getSource();
                            BlockPos at = BlockPos.containing(src.getPosition()).offset(4, 0, 4);
                            var res = gallery(src.getLevel(), StringArgumentType.getString(c, "what"), at);
                            src.sendSuccess(() -> Component.literal("Gallery: " + res.count() + " templates in " + res.sizeX() + " x " + res.sizeZ() + " blocks from " + at.toShortString()), false);
                            return res.count();
                        })));
        root.then(Commands.literal("templates").then(Commands.literal("check").executes(c -> check(c.getSource()))));
        root.then(Commands.literal("savetree")
                .then(Commands.argument("species", StringArgumentType.word())
                        .then(Commands.argument("size", StringArgumentType.word())
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .then(Commands.argument("from", BlockPosArgument.blockPos())
                                                .then(Commands.argument("to", BlockPosArgument.blockPos())
                                                        .executes(c -> savetree(c.getSource(), StringArgumentType.getString(c, "species"),
                                                                StringArgumentType.getString(c, "size"), StringArgumentType.getString(c, "name"),
                                                                BlockPosArgument.getLoadedBlockPos(c, "from"), BlockPosArgument.getLoadedBlockPos(c, "to")))))))));
    }

    static TemplateLibrary lib(CommandSourceStack src) { return TemplateLibrary.get(src.getServer().getResourceManager()); }

    /** The ground 8 blocks in front of the player. */
    static BlockPos front(CommandSourceStack src) {
        double yaw = Math.toRadians(src.getRotation().y);
        int x = (int) Math.floor(src.getPosition().x - Math.sin(yaw) * 8), z = (int) Math.floor(src.getPosition().z + Math.cos(yaw) * 8);
        return src.getLevel().getHeightmapPos(Heightmap.Types.WORLD_SURFACE, new BlockPos(x, 0, z));
    }

    static <T> T pick(List<T> l, int index, RandomSource r) { return index >= 1 ? l.get(Math.min(index, l.size()) - 1) : l.get(r.nextInt(l.size())); }

    private static int tree(CommandSourceStack src, String species, String size, int index) {
        TemplateLibrary lib = lib(src);
        var v = lib.variants.get(species);
        if (v == null) { src.sendFailure(Component.literal("Unknown species " + species + "; known: " + lib.variants.names())); return 0; }
        List<TemplateLibrary.Template> l = size.isEmpty() ? lib.trees(v.folder(), v.sizes())
                : lib.trees(size.equals("landmark") && v.landmarkFolder() != null ? v.landmarkFolder() : v.folder(), List.of(size));
        if (l.isEmpty()) { src.sendFailure(Component.literal("No templates for " + species + " " + size)); return 0; }
        RandomSource r = src.getLevel().getRandom();
        TemplateLibrary.Template t = pick(l, index, r);
        BlockPos at = front(src);
        TreeVariantFeature.place(src.getLevel(), at, t, v, r, true, 16, 0, false);
        src.sendSuccess(() -> Component.literal("Placed " + species + " (" + t.path() + ") at " + at.toShortString()), false);
        return 1;
    }

    private static int rock(CommandSourceStack src, String type, String palette, int index) {
        TemplateLibrary lib = lib(src);
        BlockPos at = front(src);
        var biome = src.getLevel().getBiome(at).unwrapKey().map(k -> k.location().getPath()).orElse("");
        var br = lib.rockTypes.biomes.get(biome);
        List<String> mods = br == null ? List.of() : List.copyOf(br.modifiers());
        RockTypes.Palette pal = lib.rockTypes.palettes.get(palette);
        if (pal == null) { src.sendFailure(Component.literal("Unknown palette " + palette + "; known: " + lib.rockTypes.palettes.keySet())); return 0; }
        var l = lib.rocks.get(type);
        if (l != null && !l.isEmpty()) RockFeature.placeOne(src.getLevel(), at, pick(l, index, src.getLevel().getRandom()), pal, Set.copyOf(mods), src.getLevel().getRandom());
        else new RockFeature().place(new RockFeature.Config(type, palette, mods, false), src.getLevel(), src.getLevel().getChunkSource().getGenerator(), src.getLevel().getRandom(), at);
        src.sendSuccess(() -> Component.literal("Placed rock " + type + " in " + palette + " with " + mods + " at " + at.toShortString()), false);
        return 1;
    }

    private static int log(CommandSourceStack src, String kind, String wood) {
        TemplateLibrary lib = lib(src);
        var l = lib.logs.get(kind);
        if (l == null) { src.sendFailure(Component.literal("Unknown log kind " + kind + "; known: " + lib.logs.keySet())); return 0; }
        String[] w = wood.trim().split(" ");
        int index = w.length > 1 ? Integer.parseInt(w[1]) : -1;
        String id = w[0].contains(":") ? w[0] : "minecraft:" + w[0];
        BlockPos at = front(src);
        LogTemplateFeature.place(src.getLevel(), at, pick(l, index, src.getLevel().getRandom()), id, src.getLevel().getRandom());
        src.sendSuccess(() -> Component.literal("Placed " + kind + " log in " + id + " at " + at.toShortString()), false);
        return 1;
    }

    private static int check(CommandSourceStack src) {
        TemplateLibrary lib = lib(src);
        int trees = 0;
        for (var m : lib.trees.values()) for (var l : m.values()) trees += l.size();
        int t = trees;
        src.sendSuccess(() -> Component.literal("Templates: " + t + " trees, " + lib.logs.values().stream().mapToInt(List::size).sum() + " logs, "
                + lib.rocks.values().stream().mapToInt(List::size).sum() + " rocks; " + lib.variants.names().size() + " tree variants, "
                + lib.rockTypes.palettes.size() + " rock palettes"), false);
        if (lib.problems().isEmpty()) src.sendSuccess(() -> Component.literal("No problems: every block id resolves, every folder exists."), false);
        else for (String p : lib.problems()) src.sendFailure(Component.literal(p));
        return lib.problems().size();
    }

    // ------------------------------------------------------------------------------------------- gallery
    public record Gallery(int count, int sizeX, int sizeZ) {}

    /**
     * Every template of a kind in a grid on a stone floor, each with a sign: trees one row per folder and size,
     * rocks one row per palette (every rock type in it), logs one row per kind in oak, spruce and redwood.
     */
    public static Gallery gallery(ServerLevel level, String what, BlockPos origin) {
        TemplateLibrary lib = TemplateLibrary.get(level.getServer().getResourceManager());
        RandomSource r = RandomSource.create(1);
        List<List<Runnable>> rows = new ArrayList<>();
        List<Integer> rowWidth = new ArrayList<>();
        int[] count = {0};
        int z = 0, maxX = 0;
        switch (what) {
            case "trees" -> {
                for (var f : lib.trees.entrySet()) for (var s : f.getValue().entrySet()) {
                    List<TemplateLibrary.Template> l = s.getValue();
                    int w = l.stream().mapToInt(TemplateLibrary.Template::footprint).max().orElse(5) + 2, x = 0;
                    for (TemplateLibrary.Template t : l) {
                        BlockPos at = origin.offset(x + w / 2, 0, z + w / 2);
                        floor(level, at, w / 2);
                        TreeVariantFeature.place(level, at, t, null, r, true, 16, 0, false);
                        sign(level, at.offset(-w / 2, 0, -w / 2), t.path());
                        x += w; count[0]++;
                    }
                    maxX = Math.max(maxX, x); z += w;
                }
            }
            case "rocks" -> {
                for (var pal : lib.rockTypes.palettes.keySet()) {
                    int x = 0, w = 0;
                    for (var l : lib.rocks.values()) for (var t : l) w = Math.max(w, t.footprint() + 4);
                    // every rock in the default palette; each other palette on the first rock of each kind
                    boolean all = pal.equals("grey_stone");
                    for (var e : lib.rocks.entrySet()) for (TemplateLibrary.Template t : all ? e.getValue() : e.getValue().subList(0, 1)) {
                        BlockPos at = origin.offset(x + w / 2, 0, z + w / 2);
                        floor(level, at, w / 2);
                        RockFeature.placeOne(level, at, t, lib.rockTypes.palettes.get(pal), Set.of(), r);
                        sign(level, at.offset(-w / 2, 0, -w / 2), pal + " " + t.path());
                        x += w; count[0]++;
                    }
                    maxX = Math.max(maxX, x); z += w;
                }
            }
            case "logs" -> {
                for (String wood : new String[]{"minecraft:oak", "minecraft:spruce", "realterra:redwood"}) for (var e : lib.logs.entrySet()) {
                    int x = 0, w = e.getValue().stream().mapToInt(TemplateLibrary.Template::footprint).max().orElse(5) + 2;
                    for (TemplateLibrary.Template t : e.getValue()) {
                        BlockPos at = origin.offset(x + w / 2, 0, z + w / 2);
                        floor(level, at, w / 2);
                        LogTemplateFeature.place(level, at, t, wood, r);
                        sign(level, at.offset(-w / 2, 0, -w / 2), wood + " " + t.path());
                        x += w; count[0]++;
                    }
                    maxX = Math.max(maxX, x); z += w;
                }
            }
            default -> { return new Gallery(0, 0, 0); }
        }
        return new Gallery(count[0], maxX, z);
    }

    /** A grass floor (3 deep, stone under) and cleared air above, so the template stands on flat ground. */
    static void floor(ServerLevel level, BlockPos at, int half) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -half; dx <= half; dx++) for (int dz = -half; dz <= half; dz++) {
            for (int dy = -4; dy < 0; dy++) level.setBlock(p.set(at.getX() + dx, at.getY() + dy, at.getZ() + dz), dy == -1 ? Blocks.GRASS_BLOCK.defaultBlockState() : dy == -2 ? Blocks.DIRT.defaultBlockState() : Blocks.STONE.defaultBlockState(), 2 | 16);
            for (int dy = 0; dy < 48; dy++) {
                p.set(at.getX() + dx, at.getY() + dy, at.getZ() + dz);
                if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
            }
        }
    }

    static void sign(ServerLevel level, BlockPos at, String text) {
        level.setBlock(at, Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 8), 2);
        if (level.getBlockEntity(at) instanceof SignBlockEntity s) {
            String[] parts = text.split("/");
            var t = s.getFrontText();
            for (int i = 0; i < Math.min(4, parts.length); i++) t = t.setMessage(i, Component.literal(parts[Math.max(0, parts.length - 4) + i]));
            s.setText(t, true);
        }
    }

    // ------------------------------------------------------------------------------------------- savetree
    /** Saves the blocks between two corners as a template (Part C format) with the trunk base (lowest wood near the centre) as origin. */
    private static int savetree(CommandSourceStack src, String species, String size, String name, BlockPos a, BlockPos b) {
        ServerLevel level = src.getLevel();
        int x0 = Math.min(a.getX(), b.getX()), y0 = Math.min(a.getY(), b.getY()), z0 = Math.min(a.getZ(), b.getZ());
        int x1 = Math.max(a.getX(), b.getX()), y1 = Math.max(a.getY(), b.getY()), z1 = Math.max(a.getZ(), b.getZ());
        List<BlockState> palette = new ArrayList<>();
        Map<BlockState, Integer> idx = new HashMap<>();
        ListTag blocks = new ListTag();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int cx = (x0 + x1) / 2, cz = (z0 + z1) / 2, baseY = Integer.MAX_VALUE;
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) {
            BlockState s = level.getBlockState(p.set(x, y, z));
            if (s.isAir() || s.hasBlockEntity()) continue;
            if (s.is(BlockTags.LOGS) && Math.abs(x - cx) <= 1 && Math.abs(z - cz) <= 1) baseY = Math.min(baseY, y);
            int i = idx.computeIfAbsent(s, k -> { palette.add(k); return palette.size() - 1; });
            CompoundTag c = new CompoundTag();
            ListTag pos = new ListTag();
            pos.add(IntTag.valueOf(x - x0)); pos.add(IntTag.valueOf(y - y0)); pos.add(IntTag.valueOf(z - z0));
            c.put("pos", pos); c.putInt("state", i);
            blocks.add(c);
        }
        if (blocks.isEmpty()) { src.sendFailure(Component.literal("No blocks between the corners")); return 0; }
        CompoundTag tag = new CompoundTag();
        ListTag sz = new ListTag();
        sz.add(IntTag.valueOf(x1 - x0 + 1)); sz.add(IntTag.valueOf(y1 - y0 + 1)); sz.add(IntTag.valueOf(z1 - z0 + 1));
        tag.put("size", sz);
        ListTag pal = new ListTag();
        for (BlockState s : palette) pal.add(NbtUtils.writeBlockState(s));
        tag.put("palette", pal);
        tag.put("blocks", blocks);
        tag.put("entities", new ListTag());
        tag.putInt("DataVersion", net.minecraft.SharedConstants.getCurrentVersion().getDataVersion().getVersion());
        Path dir = src.getServer().getWorldPath(LevelResource.ROOT).resolve("realterra-templates/data/realterra/structure/trees/" + species + "/" + size);
        try {
            Files.createDirectories(dir);
            NbtIo.writeCompressed(tag, dir.resolve(name + ".nbt"));
        } catch (Exception e) {
            src.sendFailure(Component.literal("Save failed: " + e));
            return 0;
        }
        int gy = baseY == Integer.MAX_VALUE ? 0 : baseY - y0;
        String entry = String.format("{\"path\": \"trees/%s/%s/%s\", \"category\": \"tree\", \"species\": \"%s\", \"size\": \"%s\", \"footprint\": [%d, %d], \"height\": %d, \"origin\": [%d, 0, %d], \"ground_offset\": %d}",
                species, size, name, species, size, x1 - x0 + 1, z1 - z0 + 1, y1 - y0 + 1, cx - x0, cz - z0, gy);
        src.sendSuccess(() -> Component.literal("Saved " + dir.resolve(name + ".nbt") + "; manifest entry: " + entry), false);
        RealTerra.LOGGER.info("savetree manifest entry: {}", entry);
        return 1;
    }

}
