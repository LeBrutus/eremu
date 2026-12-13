package com.realterra.snapshot;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Gallery camera. Reads a view list (-Dsnapshot.views=file), one view per line, tab-separated:
 * <pre>
 *   id  orbit  tx  tz  distance  elevationDeg  facingDeg   camera looks at the ground at (tx,tz) from `distance` blocks
 *                                                          away, `elevationDeg` above the horizon, facing `facingDeg`
 *                                                          (0 = north, 90 = east, 180 = south, 270 = west)
 *   id  eye    tx  tz  height    pitchDeg      facingDeg   camera stands `height` blocks above the ground at (tx,tz)
 *   seaorbit / seaeye: the same, measured from the sea floor, with night vision (underwater views)
 * </pre>
 * For each view it teleports the (spectator) player on the integrated server, waits until every chunk section in
 * render distance is built, saves out/&lt;id&gt;.png and appends the camera and the biome at the target to out/views.tsv.
 * The game quits after the last view. Lines starting with # are ignored; views whose png exists are skipped.
 */
public final class SnapshotCamera implements ClientModInitializer {
    private record View(String id, String mode, double tx, double tz, double a, double b, double facing) {}

    private final List<View> views = new ArrayList<>();
    private Path out;
    private int idx = -1;
    private long phaseStart, stableSince, lastLog;
    private int lastSections = -1, lastChunks = -1;
    private boolean setup;
    private CompletableFuture<String> placed;
    private String placedInfo;

    @Override
    public void onInitializeClient() {
        String vf = System.getProperty("snapshot.views", "");
        if (vf.isEmpty()) return;
        try {
            out = Path.of(System.getProperty("snapshot.out"));
            Files.createDirectories(out);
            for (String line : Files.readAllLines(Path.of(vf))) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] f = line.split("\t");
                View v = new View(f[0], f[1], Double.parseDouble(f[2]), Double.parseDouble(f[3]),
                        Double.parseDouble(f[4]), Double.parseDouble(f[5]), Double.parseDouble(f[6]));
                if (!Files.exists(out.resolve(v.id + ".png"))) views.add(v);
            }
        } catch (IOException e) { throw new RuntimeException(e); }
        log("views to capture: " + views.size());
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private static void log(String s) { System.out.println("[snapshot] " + s); }

    private void tick(Minecraft mc) {
        IntegratedServer srv = mc.getSingleplayerServer();
        if (mc.level == null || mc.player == null || srv == null) return;
        long now = System.currentTimeMillis();
        // no occlusion culling: right after a teleport it can hide whole 16-block sections it wrongly thinks are
        // behind others, which showed as sky-coloured squares through cliffs in the shots
        mc.smartCull = false;
        if (!setup) {
            setup = true;
            mc.options.hideGui = true;
            mc.options.renderDistance().set(16);
            mc.options.fov().set(70);
            mc.options.bobView().set(false);
            mc.options.cloudStatus().set(CloudStatus.OFF);
            mc.options.framerateLimit().set(260);
            mc.options.pauseOnLostFocus = false;
            srv.execute(() -> {
                ServerPlayer p = srv.getPlayerList().getPlayers().get(0);
                p.setGameMode(GameType.SPECTATOR);
                ServerLevel lvl = srv.overworld();
                srv.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, srv);
                srv.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, srv);
                srv.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, srv);
                lvl.setDayTime(5000);
                lvl.setWeatherParameters(1_000_000, 0, false, false);
            });
            next(now);
            return;
        }
        if (idx >= views.size()) return;
        if (placed != null) {
            if (!placed.isDone()) return;
            placedInfo = placed.join();
            placed = null;
            phaseStart = now; stableSince = now; lastSections = -1;
            return;
        }
        // wait for the chunks and their meshes: queue empty and the counts unchanged for 3 s (at least 5 s, at most 240 s)
        int sections = mc.levelRenderer.countRenderedSections();
        int chunks = mc.level.getChunkSource().getLoadedChunksCount();
        boolean idle = mc.levelRenderer.getSectionRenderDispatcher().isQueueEmpty() && mc.levelRenderer.hasRenderedAllSections();
        if (sections != lastSections || chunks != lastChunks || !idle) { stableSince = now; lastSections = sections; lastChunks = chunks; }
        if (now - lastLog > 15000) { lastLog = now; log("  waiting: " + sections + " sections, " + chunks + " chunks, idle " + idle); }
        // most of the render-distance square loaded (33 x 33 = 1089 chunks at 16), or nothing changing for 20 s
        boolean enough = chunks >= 1000 || now - stableSince > 20000;
        long minWait = mc.player.isUnderWater() ? 34000 : 8000;   // underwater: let water vision clear (600 ticks)
        boolean ready = now - phaseStart > minWait && sections > 50 && enough && now - stableSince > 6000;
        if (!ready && now - phaseStart < 300_000) return;
        View v = views.get(idx);
        NativeImage img = Screenshot.takeScreenshot(mc.getMainRenderTarget());
        try {
            img.writeToFile(out.resolve(v.id + ".png"));
            String row = String.join("\t", v.id, placedInfo, String.valueOf(sections), String.valueOf(chunks),
                    String.format(Locale.ROOT, "%.1f", (now - phaseStart) / 1000.0), ready ? "ready" : "timeout") + "\n";
            Files.writeString(out.resolve("views.tsv"), row, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            log("saved " + v.id + " (" + (ready ? "ready" : "TIMEOUT") + ", " + sections + " sections)");
        } catch (IOException e) {
            log("write failed " + e);
        } finally { img.close(); }
        next(now);
    }

    private void next(long now) {
        Minecraft mc = Minecraft.getInstance();
        idx++;
        if (idx >= views.size()) { log("all views done"); mc.stop(); return; }
        View v = views.get(idx);
        IntegratedServer srv = mc.getSingleplayerServer();
        placed = new CompletableFuture<>();
        srv.execute(() -> {
            try {
                ServerLevel lvl = srv.overworld();
                ServerPlayer p = srv.getPlayerList().getPlayers().get(0);
                // seaeye / seaorbit: measured from the sea floor instead of the water surface, with night vision so the
                // depths are lit (deep-sea biomes showed nothing but water from above)
                boolean sea = v.mode.startsWith("sea");
                int ground = sea ? seabed(lvl, v.tx, v.tz) : ground(lvl, v.tx, v.tz);
                if (sea) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, -1, 0, false, false));
                else p.removeEffect(MobEffects.NIGHT_VISION);
                double cx, cy, cz, yaw, pitch;
                double fx = Math.sin(Math.toRadians(v.facing)), fz = -Math.cos(Math.toRadians(v.facing));
                if (v.mode.endsWith("eye")) {
                    cx = v.tx + 0.5; cz = v.tz + 0.5; cy = ground + v.a;
                    pitch = v.b;
                    yaw = Math.toDegrees(Math.atan2(-fx, fz));
                } else {
                    double el = Math.toRadians(v.b);
                    cx = v.tx + 0.5 - fx * v.a * Math.cos(el);
                    cz = v.tz + 0.5 - fz * v.a * Math.cos(el);
                    cy = ground + v.a * Math.sin(el);
                    cy = Math.max(cy, (sea ? seabed(lvl, cx, cz) : ground(lvl, cx, cz)) + 4);
                    double dx = v.tx + 0.5 - cx, dz = v.tz + 0.5 - cz, dy = ground - cy;
                    yaw = Math.toDegrees(Math.atan2(-dx, dz));
                    pitch = -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
                }
                p.teleportTo(lvl, cx, cy, cz, (float) yaw, (float) pitch);
                String biome = lvl.getBiome(BlockPos.containing(v.tx, ground, v.tz)).unwrapKey()
                        .map(k -> k.location().toString()).orElse("?");
                placed.complete(String.format(Locale.ROOT, "%s\t%.1f\t%.1f\t%.1f\t%.1f\t%.1f\t%d\t%s",
                        v.mode, cx, cy, cz, yaw, pitch, ground, biome));
            } catch (Throwable t) { placed.completeExceptionally(t); }
        });
        log("view " + (idx + 1) + "/" + views.size() + ": " + v.id);
    }

    private static int seabed(ServerLevel lvl, double x, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        lvl.getChunk(bx >> 4, bz >> 4);
        return lvl.getHeight(Heightmap.Types.OCEAN_FLOOR, bx, bz);
    }

    private static int ground(ServerLevel lvl, double x, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        lvl.getChunk(bx >> 4, bz >> 4); // load (from disk: the world is pregenerated)
        return lvl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
    }
}
