package com.realterra.debug;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Path;

/** Isometric "screenshot" of generated blocks (map colours, shaded faces), looking from the south-east. */
public final class IsoRender {
    private IsoRender() {}

    /** Fraction of columns whose top block is water. */
    public static double waterFraction(ServerLevel level, int cx, int cz, int size) {
        int x0 = cx - size / 2, z0 = cz - size / 2, wet = 0;
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int i = 0; i < size; i++) for (int j = 0; j < size; j++) {
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x0 + i, z0 + j) - 1;
            if (level.getBlockState(mp.set(x0 + i, y, z0 + j)).is(Blocks.WATER)) wet++;
        }
        return wet / (double) (size * size);
    }

    private static boolean drained(BlockState st) {
        return st.isAir() || st.is(Blocks.WATER) || st.is(Blocks.BUBBLE_COLUMN) || st.is(Blocks.ICE);
    }

    public static void render(ServerLevel level, int cx, int cz, int size, Path file) throws Exception {
        render(level, cx, cz, size, file, false);
    }

    /** With drain, water (and sea ice) is left out so the seabed shows; blocks below sea level get a blue tint. */
    public static void render(ServerLevel level, int cx, int cz, int size, Path file, boolean drain) throws Exception {
        int x0 = cx - size / 2, z0 = cz - size / 2;
        int[][] top = new int[size][size];
        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        BlockPos.MutableBlockPos mq = new BlockPos.MutableBlockPos();
        for (int i = 0; i < size; i++) for (int j = 0; j < size; j++) {
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x0 + i, z0 + j) - 1;
            if (drain) while (y > level.getMinBuildHeight() && drained(level.getBlockState(mq.set(x0 + i, y, z0 + j)))) y--;
            top[i][j] = y;
            minY = Math.min(minY, top[i][j]); maxY = Math.max(maxY, top[i][j]);
        }
        int sea = level.getSeaLevel();
        int bottom = Math.max(level.getMinBuildHeight(), minY - 24);
        int S = 2; // pixels per half-block
        int w = size * 2 * S * 2 + 8, h = size * 2 * S + (maxY - bottom + 2) * 2 * S + 8;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int px = 0; px < w; px++) for (int py = 0; py < h; py++) img.setRGB(px, py, 0xBFD8F0);
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        // draw far to near: increasing (i + j), then increasing y
        for (int sum = 0; sum <= 2 * (size - 1); sum++) {
            for (int i = Math.max(0, sum - size + 1); i <= Math.min(size - 1, sum); i++) {
                int j = sum - i;
                int x = x0 + i, z = z0 + j;
                // visible part of the column: above the lower of its east/south neighbours (front edges cut away to the bottom)
                int te = i + 1 < size ? top[i + 1][j] : bottom - 1, ts = j + 1 < size ? top[i][j + 1] : bottom - 1;
                int from = Math.max(bottom, Math.min(te, ts) + 1 - 1);
                for (int y = from; y <= top[i][j]; y++) {
                    BlockState st = level.getBlockState(mp.set(x, y, z));
                    if (st.isAir() || drain && drained(st)) continue;
                    MapColor mc = st.getMapColor(level, mp);
                    int c = mc == MapColor.NONE ? 0x777777 : mc.col;
                    if (!st.getFluidState().isEmpty()) c = blend(c, 0x3355FF, 0.4);
                    else if (drain && y < sea) c = blend(c, 0x3355FF, Math.min(0.45, 0.12 + (sea - y) / 400.0));
                    int sx = (i - j) * 2 * S + size * 2 * S, sy = (i + j) * S - (y - bottom) * 2 * S + (maxY - bottom) * 2 * S + 4;
                    fill(img, sx, sy, 4 * S, 2 * S, shade(c, 1.0));              // top
                    fill(img, sx, sy + 2 * S, 2 * S, 2 * S, shade(c, 0.78));     // south-west face
                    fill(img, sx + 2 * S, sy + 2 * S, 2 * S, 2 * S, shade(c, 0.6)); // south-east face
                }
            }
        }
        ImageIO.write(img, "png", file.toFile());
    }

    private static void fill(BufferedImage img, int x, int y, int w, int h, int c) {
        for (int a = 0; a < w; a++) for (int b = 0; b < h; b++) {
            int px = x + a, py = y + b;
            if (px >= 0 && py >= 0 && px < img.getWidth() && py < img.getHeight()) img.setRGB(px, py, c);
        }
    }

    private static int shade(int c, double f) {
        int r = (int) Math.min(255, ((c >> 16) & 255) * f), g = (int) Math.min(255, ((c >> 8) & 255) * f), b = (int) Math.min(255, (c & 255) * f);
        return (r << 16) | (g << 8) | b;
    }

    private static int blend(int a, int b, double t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }
}
