package com.realterra.worldgen.surface;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

import java.util.List;

/**
 * {@code realterra:talus} (spec A4.3): the sediment fan at a cliff foot, sorted the way real scree is: fine debris near
 * the apex under the face, cobble-sized blocks mid-fan, the largest blocks at the toe. The fan's length follows the
 * rise of the cliff above it (0.6 x rise, 8 to {@code max_length} blocks). Cliffs are found on a 4-block lattice of the
 * terrain height around the chunk (up to {@code max_length} blocks out, so fans cross chunk borders); a rise counts as a
 * cliff when it is at least {@code min_rise} and steeper than 1.2 blocks per block. Toward the toe the cover thins
 * into tongues and gaps (patch noise), so the fan tapers into the ground and never forms a uniform ring.
 * Returns nothing outside a fan, so the ground rules apply there.
 */
public record TalusRule(List<BlockState> apex, List<BlockState> mid, List<BlockState> toe, int maxLength, int minRise,
                        ResourceKey<NormalNoise.NoiseParameters> noise) implements SurfaceRules.RuleSource {

    public static final MapCodec<TalusRule> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BlockState.CODEC.listOf().fieldOf("apex").forGetter(TalusRule::apex),
            BlockState.CODEC.listOf().fieldOf("mid").forGetter(TalusRule::mid),
            BlockState.CODEC.listOf().fieldOf("toe").forGetter(TalusRule::toe),
            Codec.intRange(8, 64).optionalFieldOf("max_length", 40).forGetter(TalusRule::maxLength),
            Codec.intRange(3, 64).optionalFieldOf("min_rise", 8).forGetter(TalusRule::minRise),
            ResourceKey.codec(Registries.NOISE).fieldOf("noise").forGetter(TalusRule::noise)
    ).apply(i, TalusRule::new));

    @Override public KeyDispatchDataCodec<? extends SurfaceRules.RuleSource> codec() { return KeyDispatchDataCodec.of(CODEC); }

    private static final int STEP = 4;
    /** Columns given a fan block, per band (apex, mid, toe), and their summed distance from the foot (self test). */
    public static final java.util.concurrent.atomic.AtomicLongArray COUNT = new java.util.concurrent.atomic.AtomicLongArray(3);
    public static final java.util.concurrent.atomic.AtomicLongArray DIST = new java.util.concurrent.atomic.AtomicLongArray(3);
    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}};

    @Override
    public SurfaceRules.SurfaceRule apply(SurfaceRules.Context ctx) {
        DensityFunction height = com.realterra.worldgen.placement.WiredMasks.height(ctx.randomState);
        NormalNoise n = ctx.randomState.getOrCreateNoise(noise);
        int cx = ctx.chunk.getPos().getMinBlockX(), cz = ctx.chunk.getPos().getMinBlockZ();
        int reach = (maxLength + STEP - 1) / STEP;
        int size = 16 / STEP + 1 + 2 * reach;
        // lattice of terrain heights around the chunk, filled on first use
        double[][] lat = new double[size][size];
        boolean[] built = {false};
        // per column result: block index (0 none) cached by column
        BlockState[] colBlock = new BlockState[256];
        boolean[] colKnown = new boolean[256];
        BlockState[][] lists = {apex.toArray(new BlockState[0]), mid.toArray(new BlockState[0]), toe.toArray(new BlockState[0])};
        return (x, y, z) -> {
            int lx = x - cx, lz = z - cz;
            if (lx < 0 || lx > 15 || lz < 0 || lz > 15) return null;
            int k = lz * 16 + lx;
            if (colKnown[k]) return colBlock[k];
            colKnown[k] = true;
            if (!built[0]) {
                for (int i = 0; i < size; i++) for (int j = 0; j < size; j++)
                    lat[i][j] = height.compute(new DensityFunction.SinglePointContext(cx + (i - reach) * STEP, 0, cz + (j - reach) * STEP));
                built[0] = true;
            }
            double h = ColumnHeights.height(ctx.chunk, x, z) - 1;
            // the nearest cliff: walk the lattice outward in 8 directions from this column's lattice cell
            int li = Math.floorDiv(lx, STEP) + reach, lj = Math.floorDiv(lz, STEP) + reach;
            double bestD = Double.MAX_VALUE, bestRise = 0;
            for (int[] d : DIRS) {
                double unit = (d[0] != 0 && d[1] != 0) ? 1.414 : 1.0;
                double prev = lat[li][lj];
                for (int st = 1; st <= reach; st++) {
                    int i = li + d[0] * st, j = lj + d[1] * st;
                    if (i < 0 || j < 0 || i >= size || j >= size) break;
                    double cur = lat[i][j];
                    // the foot: the first lattice step steeper than 1.5 blocks per block (56 degrees) that climbs
                    // min_rise within two steps (8 blocks): a cliff, not a long hillside
                    if ((cur - prev) / (STEP * unit) >= 1.5) {
                        int i2 = li + d[0] * (st + 1), j2 = lj + d[1] * (st + 1);
                        double two = (i2 >= 0 && j2 >= 0 && i2 < size && j2 < size) ? Math.max(cur, lat[i2][j2]) : cur;
                        if (two - prev < minRise) { prev = cur; continue; }
                        // the face: the rise while the climb stays steeper than 1 block per block
                        double faceTop = two, last = two;
                        for (int t2 = st + 2; t2 <= Math.min(reach, st + 10); t2++) {
                            int i3 = li + d[0] * t2, j3 = lj + d[1] * t2;
                            if (i3 < 0 || j3 < 0 || i3 >= size || j3 >= size) break;
                            if ((lat[i3][j3] - last) / (STEP * unit) < 1.0) break;
                            last = lat[i3][j3]; faceTop = last;
                        }
                        double rise = faceTop - prev, foot = (st - 1) * STEP * unit;
                        if (foot < bestD) { bestD = foot; bestRise = rise; }
                        break;
                    }
                    prev = cur;
                }
            }
            if (bestD == Double.MAX_VALUE) return null;
            double len = Mth.clamp(0.6 * bestRise, 8, maxLength);
            double t = bestD / len;
            if (t > 1.0) return null;
            // thinning toward the toe: patches of ground show through (tongues and gaps)
            double patch = n.getValue(x * 0.9, 0, z * 0.9);
            if (patch < -0.9 + 1.2 * t * t * t) return null;
            int band = t < 0.35 ? 0 : t < 0.75 ? 1 : 2;
            COUNT.incrementAndGet(band); DIST.addAndGet(band, Math.round(bestD));
            BlockState[] l = lists[band];
            // which block of the band: a second, offset patch sample (patches, not a roll per column)
            double pick = Mth.clamp(0.5 + 0.6 * n.getValue(x * 0.35 + 517, 0, z * 0.35 - 211), 0, 0.999);
            BlockState b = l[(int) (pick * l.length)];
            colBlock[k] = b;
            return b;
        };
    }
}
