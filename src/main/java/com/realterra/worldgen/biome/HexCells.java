package com.realterra.worldgen.biome;

/**
 * Domain-warped hexagonal cells with a 3-colouring (cells of one colour never share an edge). Pure function of
 * position: no seed, like {@link HotSprings}, so a world's layout stays fixed by its climate.
 */
public final class HexCells {
    private HexCells() {}

    private static final double SQRT3 = Math.sqrt(3.0);
    /** Warp amplitude as a fraction of the cell size: borders wander instead of running straight. */
    private static final double WARP = 0.32;

    /** Colour 0, 1 or 2 of the cell at block (x, z); cell = distance between neighbouring cell centres. */
    public static int colour(int x, int z, int cell) {
        double wx = x + WARP * cell * warp(x, z, cell * 0.7, 0x51ED27L) + 0.15 * cell * warp(x, z, cell * 0.23, 0x2A3B4CL);
        double wz = z + WARP * cell * warp(x, z, cell * 0.7, 0x1B873593L) + 0.15 * cell * warp(x, z, cell * 0.23, 0x7FEB352DL);
        // pointy-top hex lattice, axial coordinates (q, r), cube rounding
        double size = cell / SQRT3;
        double q = (SQRT3 / 3 * wx - 1.0 / 3 * wz) / size, r = (2.0 / 3 * wz) / size;
        double cx = q, cz = r, cy = -q - r;
        long rx = Math.round(cx), ry = Math.round(cy), rz = Math.round(cz);
        double dx = Math.abs(rx - cx), dy = Math.abs(ry - cy), dz = Math.abs(rz - cz);
        if (dx > dy && dx > dz) rx = -ry - rz; else if (dy <= dz) rz = -rx - ry;
        return (int) Math.floorMod(rx - rz, 3L);
    }

    /** Smooth value noise in [-1, 1] at the given wavelength. */
    private static double warp(double x, double z, double wavelength, long salt) {
        double fx = x / wavelength, fz = z / wavelength;
        long ix = (long) Math.floor(fx), iz = (long) Math.floor(fz);
        double tx = fx - ix, tz = fz - iz;
        tx = tx * tx * (3 - 2 * tx); tz = tz * tz * (3 - 2 * tz);
        double a = rnd(ix, iz, salt), b = rnd(ix + 1, iz, salt), c = rnd(ix, iz + 1, salt), d = rnd(ix + 1, iz + 1, salt);
        return a + (b - a) * tx + (c - a) * tz + (a - b - c + d) * tx * tz;
    }

    private static double rnd(long x, long z, long salt) {
        long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ salt;
        h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 27; h *= 0x94D049BB133111EBL; h ^= h >>> 31;
        return (h >>> 11) * 0x1.0p-53 * 2 - 1;
    }
}
