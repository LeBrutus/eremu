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
        var root = Commands.literal("realterra").requires(s -> s.hasPermission(2));
        root
                .then(Commands.literal("map")
                        .then(Commands.argument("size", IntegerArgumentType.integer(64, 200000))
                                .then(Commands.argument("step", IntegerArgumentType.integer(1, 512))
                                        .executes(c -> map(c.getSource(), IntegerArgumentType.getInteger(c, "size"), IntegerArgumentType.getInteger(c, "step"))))))
                ;
        TemplateCommands.register(root);
        d.register(root);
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
