package com.realterra.worldgen.density.archetype;

/**
 * Where the Great Blue Hole shafts are: one per cell at most. Pure position hash (no world seed), so the shaft
 * (archetype {@code blue_hole}) and the chamber under it (the giant cavern layer) always agree; a shaft only opens
 * where the climate puts the Great Blue Hole biome.
 */
public final class BlueHoles {
    private BlueHoles() {}

    public static final int CELL = 700, MIN_RADIUS = 30, MAX_RADIUS = 55;
    public static final double CHANCE = 0.8;

    public record Hole(int x, int z, int radius) {}

    static double unit(long i, long j, int k) {
        long h = Cells.hash(0xB10E401EL + k * 0x632BE59BD9B4E019L, i, j);
        return (h >>> 11) * 0x1.0p-53;
    }

    public static Hole inCell(long i, long j) {
        if (unit(i, j, 0) > CHANCE) return null;
        int pad = MAX_RADIUS + 60;
        int x = (int) (i * CELL + pad + unit(i, j, 1) * (CELL - 2 * pad)), z = (int) (j * CELL + pad + unit(i, j, 2) * (CELL - 2 * pad));
        return new Hole(x, z, MIN_RADIUS + (int) (unit(i, j, 3) * (MAX_RADIUS - MIN_RADIUS)));
    }

    /** The hole of the cell holding (x, z), or null. Cells are padded, so a hole never reaches past its cell. */
    public static Hole near(double x, double z) {
        return inCell(Math.floorDiv((long) Math.floor(x), CELL), Math.floorDiv((long) Math.floor(z), CELL));
    }
}
