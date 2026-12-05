package com.realterra.debug;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Path;

public final class RealTerraCommands {
    private RealTerraCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("realterra").requires(s -> s.hasPermission(2))
                .then(Commands.literal("map")
                        .then(Commands.argument("size", IntegerArgumentType.integer(64, 200000))
                                .then(Commands.argument("step", IntegerArgumentType.integer(1, 512))
                                        .executes(c -> map(c.getSource(), IntegerArgumentType.getInteger(c, "size"), IntegerArgumentType.getInteger(c, "step"))))))
                .then(Commands.literal("tree")
                        .then(Commands.argument("species", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .then(Commands.argument("seed", com.mojang.brigadier.arguments.LongArgumentType.longArg())
                                        .executes(c -> tree(c.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(c, "species"),
                                                com.mojang.brigadier.arguments.LongArgumentType.getLong(c, "seed"))))))
                .then(Commands.literal("treefactory")
                        .then(Commands.argument("species", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 1000))
                                        .executes(c -> factory(c.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(c, "species"),
                                                IntegerArgumentType.getInteger(c, "count")))))));
    }

    /** Places a tree of the species 8 blocks in front of the player (tuning preview). */
    private static int tree(CommandSourceStack src, String species, long seed) {
        try {
            var sp = TreeFactory.species(src.getServer(), species);
            var look = src.getRotation();
            double yaw = Math.toRadians(look.y);
            int x = (int) Math.floor(src.getPosition().x - Math.sin(yaw) * 8), z = (int) Math.floor(src.getPosition().z + Math.cos(yaw) * 8);
            ServerLevel level = src.getLevel();
            var base = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, new net.minecraft.core.BlockPos(x, 0, z));
            var shape = com.realterra.worldgen.tree.TreeBuilder.build(sp, seed);
            for (var e : shape.blocks().entrySet()) {
                var p = base.offset(e.getKey());
                if (e.getKey().getY() >= 0 || e.getValue().is(net.minecraft.tags.BlockTags.LOGS)) level.setBlock(p, e.getValue(), 2 | 16);
            }
            src.sendSuccess(() -> Component.literal("Placed " + species + " seed " + seed + " at " + base.toShortString() + ", height " + shape.height()), false);
            return 1;
        } catch (Exception e) {
            src.sendFailure(Component.literal("Tree failed: " + e.getMessage()));
            return 0;
        }
    }

    private static int factory(CommandSourceStack src, String species, int count) {
        Path dir = src.getServer().getWorldPath(LevelResource.ROOT).resolve("realterra-trees");
        try {
            var list = TreeFactory.run(src.getServer(), species, count, System.nanoTime(), dir);
            src.sendSuccess(() -> Component.literal("Wrote " + list.size() + " " + species + " candidates and a contact sheet to " + dir), false);
            return 1;
        } catch (Exception e) {
            src.sendFailure(Component.literal("Tree factory failed: " + e));
            return 0;
        }
    }

    private static int map(CommandSourceStack src, int size, int step) {
        ServerLevel level = src.getLevel();
        int x = (int) src.getPosition().x, z = (int) src.getPosition().z;
        Path dir = src.getServer().getWorldPath(LevelResource.ROOT).resolve("realterra-maps");
        try {
            var r = WorldMaps.render(level, x, z, size, step, dir, "map_" + x + "_" + z + "_" + size);
            src.sendSuccess(() -> Component.literal("Wrote " + r.heightPng() + " and " + r.biomePng()), false);
            return 1;
        } catch (Exception e) {
            src.sendFailure(Component.literal("Map failed: " + e));
            return 0;
        }
    }
}
