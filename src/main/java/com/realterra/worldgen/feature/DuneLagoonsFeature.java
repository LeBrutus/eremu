package com.realterra.worldgen.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.block.RealTerraBlocks;
import com.realterra.worldgen.TerrainConstants;
import com.realterra.worldgen.placement.WiredMasks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Interdune lagoons (Maranhao Dunes). Runs after terrain and never changes its shape: it only places water and
 * white sand. Each hollow between dunes fills to its own level, the lowest point of its rim minus one, so every lagoon
 * is a separate pool at its own height, above sea level and never joined to the sea.
 * <p>
 * Hollows are found on the terrain height function (sampled every {@code step} blocks) with a priority flood over a
 * fixed tile plus a wide margin, so a chunk and its neighbours see the same lagoon at the same level without loading
 * each other. Ground below the sea, or where the dune mask is weak, drains the flood like an outlet. Block by block,
 * water is only placed where it is held on all four sides by ground at least as high as the water or by more of the
 * same lagoon, so nothing ever flows.
 */
public class DuneLagoonsFeature extends Feature<DuneLagoonsFeature.Config> {
    public record Config(Holder<DensityFunction> mask, double minMask, int step, int minDepth) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                DensityFunction.CODEC.fieldOf("mask").forGetter(Config::mask),
                Codec.doubleRange(0, 1).optionalFieldOf("min_mask", 0.3).forGetter(Config::minMask),
                Codec.intRange(2, 8).optionalFieldOf("step", 4).forGetter(Config::step),
                Codec.intRange(1, 20).optionalFieldOf("min_depth", 1).forGetter(Config::minDepth)
        ).apply(i, Config::new));
    }

    static final int TILE = 128, MARGIN = 112;

    /** Water level per grid point of one tile window (Integer.MIN_VALUE = no lagoon). */
    record Tile(int x0, int z0, int step, int n, int[] level) {
        int levelAt(int x, int z) {
            int i = Math.round((x - x0) / (float) step), j = Math.round((z - z0) / (float) step);
            if (i < 0 || j < 0 || i >= n || j >= n) return Integer.MIN_VALUE;
            return level[i * n + j];
        }
    }

    private static final Map<Object, Tile> TILES = new LinkedHashMap<>(64, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Object, Tile> e) { return size() > 48; }
    };

    public DuneLagoonsFeature() { super(Config.CODEC); }

    static Tile tile(RandomState state, Config c, int tx, int tz) {
        record Key(RandomState s, Config c, int tx, int tz) {}
        Key key = new Key(state, c, tx, tz);
        synchronized (TILES) {
            Tile t = TILES.get(key);
            if (t != null) return t;
        }
        Tile t = build(state, c, tx, tz);
        synchronized (TILES) { TILES.put(key, t); }
        return t;
    }

    private static Tile build(RandomState state, Config c, int tx, int tz) {
        int s = c.step();
        int x0 = tx * TILE - MARGIN, z0 = tz * TILE - MARGIN, n = (TILE + 2 * MARGIN) / s + 1;
        DensityFunction height = WiredMasks.height(state), mask = WiredMasks.wired(state, c.mask().value());
        double[] h = new double[n * n];
        boolean[] outlet = new boolean[n * n];
        int sea = TerrainConstants.SEA_LEVEL;
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
            var at = new DensityFunction.SinglePointContext(x0 + i * s, 0, z0 + j * s);
            double y = height.compute(at);
            h[i * n + j] = y;
            outlet[i * n + j] = y < sea + 1 || mask.compute(at) < c.minMask();
        }
        // priority flood: spill height of every point = lowest possible "highest point" on a path to an outlet
        double[] w = new double[n * n];
        java.util.Arrays.fill(w, Double.NaN);
        PriorityQueue<long[]> q = new PriorityQueue<>((a, b) -> Double.compare(Double.longBitsToDouble(a[0]), Double.longBitsToDouble(b[0])));
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
            int k = i * n + j;
            if (outlet[k] || i == 0 || j == 0 || i == n - 1 || j == n - 1) {
                w[k] = h[k];
                q.add(new long[]{Double.doubleToLongBits(h[k]), k});
            }
        }
        int[] di = {1, -1, 0, 0}, dj = {0, 0, 1, -1};
        while (!q.isEmpty()) {
            long[] e = q.poll();
            int k = (int) e[1], i = k / n, j = k % n;
            double wk = Double.longBitsToDouble(e[0]);
            for (int d = 0; d < 4; d++) {
                int a = i + di[d], b = j + dj[d];
                if (a < 0 || b < 0 || a >= n || b >= n) continue;
                int m = a * n + b;
                if (!Double.isNaN(w[m])) continue;
                w[m] = Math.max(h[m], wk);
                q.add(new long[]{Double.doubleToLongBits(w[m]), m});
            }
        }
        int[] level = new int[n * n];
        for (int k = 0; k < n * n; k++) {
            int lv = (int) Math.floor(w[k]) - 1;                      // rim minus one
            level[k] = !outlet[k] && lv > sea && lv - h[k] >= c.minDepth() ? lv : Integer.MIN_VALUE;
        }
        return new Tile(x0, z0, s, n, level);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        WorldGenLevel level = ctx.level();
        Config c = ctx.config();
        RandomState state = level.getLevel().getChunkSource().randomState();
        int cx = ctx.origin().getX() & ~15, cz = ctx.origin().getZ() & ~15;
        // cheap gate: no dune field anywhere near this chunk
        DensityFunction mask = WiredMasks.wired(state, c.mask().value());
        boolean near = false;
        for (int k = 0; k < 9 && !near; k++) {
            near = mask.compute(new DensityFunction.SinglePointContext(cx + (k % 3) * 8, 0, cz + (k / 3) * 8)) >= c.minMask();
        }
        if (!near) return false;
        Tile t = tile(state, c, Math.floorDiv(cx, TILE), Math.floorDiv(cz, TILE));
        // ground top and lagoon level for the chunk plus a 1-block border
        int[][] top = new int[18][18], lv = new int[18][18];
        boolean[][] wet = new boolean[18][18];
        boolean anyWet = false;
        for (int i = 0; i < 18; i++) for (int j = 0; j < 18; j++) {
            int x = cx + i - 1, z = cz + j - 1;
            top[i][j] = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
            lv[i][j] = t.levelAt(x, z);
            wet[i][j] = lv[i][j] != Integer.MIN_VALUE && top[i][j] < lv[i][j];
            anyWet |= wet[i][j] && i > 0 && j > 0 && i < 17 && j < 17;
        }
        if (!anyWet) return false;
        // dry out anything not held on all four sides, until stable (border columns are judged once, not iterated)
        for (boolean changed = true; changed; ) {
            changed = false;
            for (int i = 0; i < 18; i++) for (int j = 0; j < 18; j++) {
                if (!wet[i][j]) continue;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    int a = i + d.getStepX(), b = j + d.getStepZ();
                    boolean held;
                    if (a < 0 || b < 0 || a > 17 || b > 17) {
                        int x = cx + a - 1, z = cz + b - 1;
                        int nt = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
                        held = nt >= lv[i][j] || t.levelAt(x, z) == lv[i][j];
                    } else {
                        held = top[a][b] >= lv[i][j] || wet[a][b] && lv[a][b] == lv[i][j];
                    }
                    if (!held) { wet[i][j] = false; changed = true; break; }
                }
            }
        }
        Block whiteSand = RealTerraBlocks.BLOCKS.get(com.realterra.RealTerra.id("white_sand"));
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        boolean placed = false;
        for (int i = 1; i < 17; i++) for (int j = 1; j < 17; j++) {
            if (!wet[i][j]) continue;
            int x = cx + i - 1, z = cz + j - 1;
            for (int y = top[i][j] + 1; y <= lv[i][j]; y++) {
                BlockState here = level.getBlockState(mp.set(x, y, z));
                if (here.isAir() || here.canBeReplaced()) level.setBlock(mp, Blocks.WATER.defaultBlockState(), 2);
            }
            for (int y = top[i][j]; y >= top[i][j] - 1; y--) {          // white sand bed, two blocks deep
                BlockState here = level.getBlockState(mp.set(x, y, z));
                if (here.isSolid() && !here.is(Blocks.WATER)) level.setBlock(mp, whiteSand.defaultBlockState(), 2);
            }
            placed = true;
        }
        return placed;
    }
}
