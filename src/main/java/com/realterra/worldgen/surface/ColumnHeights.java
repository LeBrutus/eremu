package com.realterra.worldgen.surface;

import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.SurfaceRules;

/** Surface heights inside the chunk being built (no cross-chunk reads: neighbours outside the chunk are clamped to its edge). */
final class ColumnHeights {
    private ColumnHeights() {}

    /** First free Y above the solid surface (ignores water), as the OCEAN_FLOOR_WG heightmap. */
    static int height(ChunkAccess chunk, int x, int z) {
        int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
        int lx = Math.max(0, Math.min(15, x - minX)), lz = Math.max(0, Math.min(15, z - minZ));
        return chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, lx, lz) + 1;
    }

    static int clampX(ChunkAccess chunk, int x) {
        int minX = chunk.getPos().getMinBlockX();
        return Math.max(minX, Math.min(minX + 15, x));
    }

    static int clampZ(ChunkAccess chunk, int z) {
        int minZ = chunk.getPos().getMinBlockZ();
        return Math.max(minZ, Math.min(minZ + 15, z));
    }

    /** Slope in degrees from neighbours `step` blocks away on both axes; one-sided at the chunk edge. */
    static double slopeDegrees(SurfaceRules.Context ctx, int step) {
        ChunkAccess ch = ctx.chunk;
        int x = ctx.blockX, z = ctx.blockZ;
        int x0 = clampX(ch, x - step), x1 = clampX(ch, x + step), z0 = clampZ(ch, z - step), z1 = clampZ(ch, z + step);
        double dx = x1 == x0 ? 0 : (height(ch, x1, z) - height(ch, x0, z)) / (double) (x1 - x0);
        double dz = z1 == z0 ? 0 : (height(ch, x, z1) - height(ch, x, z0)) / (double) (z1 - z0);
        return Math.toDegrees(Math.atan(Math.sqrt(dx * dx + dz * dz)));
    }
}
