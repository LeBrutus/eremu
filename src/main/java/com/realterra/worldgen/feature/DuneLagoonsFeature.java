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
 * each other. Ground where the dune mask is weak drains the flood like an outlet; a hollow joined to the sea spills
 * at sea level, so it gets no lagoon. Block by block,
 * water is only placed where it is held on all four sides by ground at least as high as the water or by more of the
 * same lagoon, so nothing ever flows.
 */
public class DuneLagoonsFeature extends Feature<DuneLagoonsFeature.Config> {
    /** {@code bed}: the block under and around the water (white sand for Maranhao, sand for desert oases). */
    /**
     * {@code water_table}: if set, height of the water table above sea level (G4c): a hollow holds water only up to
     * the table (rounded), and at most to its own spill height; {@code water_table_amp} is the table's slow swell in
     * blocks; {@code sea_gap} keeps lagoons that many blocks from the sea; {@code max_size} drops bodies longer than that.
     */
    public record Config(Holder<DensityFunction> mask, double minMask, int step, int minDepth, Block bed,
                         double waterTable, double waterTableAmp, int seaGap, int maxSize) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                DensityFunction.CODEC.fieldOf("mask").forGetter(Config::mask),
                Codec.doubleRange(0, 1).optionalFieldOf("min_mask", 0.3).forGetter(Config::minMask),
                Codec.intRange(2, 8).optionalFieldOf("step", 4).forGetter(Config::step),
                Codec.intRange(1, 20).optionalFieldOf("min_depth", 1).forGetter(Config::minDepth),
                net.minecraft.core.registries.BuiltInRegistries.BLOCK.byNameCodec().optionalFieldOf("bed", Blocks.SAND).forGetter(Config::bed),
                Codec.DOUBLE.optionalFieldOf("water_table", Double.NaN).forGetter(Config::waterTable),
                Codec.DOUBLE.optionalFieldOf("water_table_amp", 0.0).forGetter(Config::waterTableAmp),
                Codec.intRange(0, 128).optionalFieldOf("sea_gap", 0).forGetter(Config::seaGap),
                Codec.intRange(8, 1000).optionalFieldOf("max_size", 1000).forGetter(Config::maxSize)
        ).apply(i, Config::new));
    }

    static final int TILE = 128, MARGIN = 160, PASSES = 6;

    /** Water level per grid point of one tile window (Integer.MIN_VALUE = no lagoon). */
    record Tile(int x0, int z0, int step, int n, int[] level) {
        /** Level at a block: the highest lagoon level among the four grid points around it. */
        int levelAt(int x, int z) {
            int i = Math.floorDiv(x - x0, step), j = Math.floorDiv(z - z0, step), best = Integer.MIN_VALUE;
            for (int a = i; a <= i + 1; a++) for (int b = j; b <= j + 1; b++) {
                if (a < 0 || b < 0 || a >= n || b >= n) continue;
                best = Math.max(best, level[a * n + b]);
            }
            return best;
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
        DensityFunction height = WiredMasks.height(state), mask = WiredMasks.poolMask(state, c.mask().value());
        double[] h = new double[n * n];
        boolean[] outlet = new boolean[n * n];
        int sea = TerrainConstants.SEA_LEVEL;
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
            var at = new DensityFunction.SinglePointContext(x0 + i * s, 0, z0 + j * s);
            double y = height.compute(at);
            h[i * n + j] = y;
            // the sea needs no outlet of its own: a hollow joined to it spills at sea level and gets no lagoon
            outlet[i * n + j] = mask.compute(at) < c.minMask();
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
        // water table (G4c): one smooth field; NaN = no table (oasis pools fill to their rim)
        int[] table = new int[n * n];
        boolean wt = !Double.isNaN(c.waterTable());
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++)
            table[i * n + j] = wt ? (int) Math.floor(sea + c.waterTable() + c.waterTableAmp() * tableNoise(state, x0 + i * s, z0 + j * s)) : Integer.MAX_VALUE;
        // candidate water: below both the table and the spill height (rim minus one)
        boolean[] cand = new boolean[n * n];
        for (int k = 0; k < n * n; k++) {
            int lv = Math.min(table[k], (int) Math.floor(w[k]) - 1);
            cand[k] = !outlet[k] && lv > sea && lv - h[k] >= c.minDepth();
        }
        // distance (in grid steps) to the sea, for the sea gap
        int gap = (c.seaGap() + s - 1) / s;
        int[] dist = new int[n * n];
        java.util.Arrays.fill(dist, Integer.MAX_VALUE);
        java.util.ArrayDeque<Integer> bq = new java.util.ArrayDeque<>();
        // the sea: low ground that spills at sea level (open to it), not a closed hollow whose floor dips below it
        if (gap > 0) for (int k = 0; k < n * n; k++) if (h[k] < sea + 0.5 && w[k] < sea + 0.5) { dist[k] = 0; bq.add(k); }
        while (!bq.isEmpty()) {
            int k = bq.poll(), i = k / n, j = k % n;
            if (dist[k] >= gap) continue;
            for (int d = 0; d < 4; d++) {
                int a = i + di[d], b = j + dj[d];
                if (a < 0 || b < 0 || a >= n || b >= n || dist[a * n + b] != Integer.MAX_VALUE) continue;
                dist[a * n + b] = dist[k] + 1; bq.add(a * n + b);
            }
        }
        // one body = one connected set of candidate points: one water table level for all of it (the lowest table
        // value in it), and nowhere above a point's own spill height. A body that reaches the window edge is longer
        // than MARGIN; it is dropped, and so is every body over max_size, so every window that sees part of a body
        // gives it the same level (or none).
        int[] level = new int[n * n];
        java.util.Arrays.fill(level, Integer.MIN_VALUE);
        int[] comp = new int[n * n];
        boolean[] seen = new boolean[n * n];
        for (int k0 = 0; k0 < n * n; k0++) {
            if (!cand[k0] || seen[k0]) continue;
            int cnt = 0, lvl = Integer.MAX_VALUE, mini = n, maxi = -1, minj = n, maxj = -1;
            boolean drop = false;
            bq.add(k0); seen[k0] = true;
            while (!bq.isEmpty()) {
                int k = bq.poll(), i = k / n, j = k % n;
                comp[cnt++] = k;
                lvl = Math.min(lvl, table[k]);
                mini = Math.min(mini, i); maxi = Math.max(maxi, i); minj = Math.min(minj, j); maxj = Math.max(maxj, j);
                if (i <= 1 || j <= 1 || i >= n - 2 || j >= n - 2 || dist[k] <= gap) drop = true;
                for (int d = 0; d < 4; d++) {
                    int a = i + di[d], b = j + dj[d];
                    if (a < 0 || b < 0 || a >= n || b >= n) continue;
                    int m = a * n + b;
                    if (cand[m] && !seen[m]) { seen[m] = true; bq.add(m); }
                }
            }
            if (Math.max(maxi - mini, maxj - minj) * s > c.maxSize()) drop = true;
            if (drop) continue;
            for (int q2 = 0; q2 < cnt; q2++) {
                int k = comp[q2];
                int lv = Math.min(lvl, (int) Math.floor(w[k]) - 1);
                if (lv - h[k] >= c.minDepth()) level[k] = lv;
            }
        }
        return new Tile(x0, z0, s, n, level);
    }

    /** Smooth value noise in [-1, 1] on a 900-block lattice, from the world seed. */
    static double tableNoise(RandomState state, int x, int z) {
        var r = state.getOrCreateRandomFactory(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("realterra", "water_table"));
        double gx = x / 900.0, gz = z / 900.0;
        int ix = (int) Math.floor(gx), iz = (int) Math.floor(gz);
        double fx = gx - ix, fz = gz - iz;
        fx = fx * fx * (3 - 2 * fx); fz = fz * fz * (3 - 2 * fz);
        double v00 = r.at(ix, 0, iz).nextDouble(), v10 = r.at(ix + 1, 0, iz).nextDouble();
        double v01 = r.at(ix, 0, iz + 1).nextDouble(), v11 = r.at(ix + 1, 0, iz + 1).nextDouble();
        return 2 * (v00 + (v10 - v00) * fx + (v01 - v00) * fz + (v00 - v10 - v01 + v11) * fx * fz) - 1;
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        if (com.realterra.RealTerra.isBenchmark(ctx.level())) return false;
        WorldGenLevel level = ctx.level();
        Config c = ctx.config();
        RandomState state = level.getLevel().getChunkSource().randomState();
        int cx = ctx.origin().getX() & ~15, cz = ctx.origin().getZ() & ~15;
        // cheap gate: no dune field anywhere near this chunk
        DensityFunction mask = WiredMasks.poolMask(state, c.mask().value());
        boolean near = false;
        for (int k = 0; k < 9 && !near; k++) {
            near = mask.compute(new DensityFunction.SinglePointContext(cx + (k % 3) * 8, 0, cz + (k / 3) * 8)) >= c.minMask();
        }
        if (!near) return false;
        Tile t = tile(state, c, Math.floorDiv(cx, TILE), Math.floorDiv(cz, TILE));
        // ground top and lagoon level for the chunk plus a border of PASSES blocks. Every column's result depends
        // only on columns within PASSES of it, so neighbouring chunks agree on shared lagoons.
        final int B = PASSES + 1, N = 16 + 2 * B;
        int[][] top = new int[N][N], lv = new int[N][N];
        boolean[][] wet = new boolean[N][N];
        boolean anyWet = false;
        for (int i = 0; i < N; i++) for (int j = 0; j < N; j++) {
            int x = cx + i - B, z = cz + j - B;
            lv[i][j] = t.levelAt(x, z);
            if (lv[i][j] == Integer.MIN_VALUE) continue;
            top[i][j] = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
            wet[i][j] = top[i][j] < lv[i][j];
            anyWet |= wet[i][j] && i >= B && j >= B && i < 16 + B && j < 16 + B;
        }
        if (!anyWet) return false;
        for (int i = 0; i < N; i++) for (int j = 0; j < N; j++)
            if (lv[i][j] == Integer.MIN_VALUE) top[i][j] = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, cx + i - B, cz + j - B) - 1;
        // dry out water not held on all four sides by ground as high as the water or by the same lagoon; a fixed number
        // of passes (not "until stable"), so the result is the same whichever chunk computes it
        for (int pass = 0; pass < PASSES; pass++) {
            boolean[][] next = new boolean[N][N];
            for (int i = 1; i < N - 1; i++) for (int j = 1; j < N - 1; j++) {
                if (!wet[i][j]) continue;
                boolean held = true;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    int a2 = i + d.getStepX(), b2 = j + d.getStepZ();
                    held &= top[a2][b2] >= lv[i][j] || wet[a2][b2] && lv[a2][b2] == lv[i][j];
                }
                next[i][j] = held;
            }
            wet = next;
        }
        Block whiteSand = c.bed();
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        boolean placed = false;
        for (int i = B; i < 16 + B; i++) for (int j = B; j < 16 + B; j++) {
            if (!wet[i][j]) continue;
            int x = cx + i - B, z = cz + j - B;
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
        // containment (spec Part B 1.11, closed rim), after all of this chunk's water is in: the heightmap can stand
        // above an overhang or a gap, so any air beside or under lagoon water becomes sand (sandstone where nothing
        // holds the sand up), as river banks do (B2)
        if (placed) for (int i = B; i < 16 + B; i++) for (int j = B; j < 16 + B; j++) {
            if (!wet[i][j]) continue;
            int x = cx + i - B, z = cz + j - B;
            for (int y = top[i][j] + 1; y <= lv[i][j]; y++) {
                if (!level.getBlockState(mp.set(x, y, z)).is(Blocks.WATER)) continue;
                for (int[] o : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, -1, 0}}) {
                    // a neighbouring column (often in the next chunk, whose water is not in yet) that this grid
                    // knows holds the same lagoon at this height gets that water later: no sand wall there
                    int a2 = i + o[0], b2 = j + o[2];
                    if (o[1] == 0 && wet[a2][b2] && lv[a2][b2] == lv[i][j] && y > top[a2][b2]) continue;
                    BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos(x + o[0], y + o[1], z + o[2]);
                    if (!level.ensureCanWrite(q)) continue;
                    BlockState side = level.getBlockState(q);
                    if (!(side.isAir() || side.canBeReplaced() && side.getFluidState().isEmpty())) continue;
                    boolean held = level.getBlockState(q.below()).isSolid();
                    level.setBlock(q, held ? whiteSand.defaultBlockState() : Blocks.SANDSTONE.defaultBlockState(), 2);
                }
            }
        }
        return placed;
    }
}
