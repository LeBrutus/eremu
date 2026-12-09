package com.realterra.worldgen.surface;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.worldgen.TerrainConstants;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/**
 * {@code realterra:shore}: true on a beach. The column's surface is between {@code below} blocks under and
 * {@code above} blocks over sea level, and open sea (2D terrain height under sea level) lies within a width that
 * varies along the coast between {@code min_width} and {@code max_width} blocks. Reads the 2D terrain height, so it
 * sees across chunk borders.
 */
public record ShoreCondition(int minWidth, int maxWidth, int above, int below) implements SurfaceRules.ConditionSource {
    public static final MapCodec<ShoreCondition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(1, 32).optionalFieldOf("min_width", 4).forGetter(ShoreCondition::minWidth),
            Codec.intRange(1, 32).optionalFieldOf("max_width", 12).forGetter(ShoreCondition::maxWidth),
            Codec.intRange(0, 16).optionalFieldOf("above", 3).forGetter(ShoreCondition::above),
            Codec.intRange(0, 16).optionalFieldOf("below", 4).forGetter(ShoreCondition::below)
    ).apply(i, ShoreCondition::new));

    @Override public KeyDispatchDataCodec<? extends SurfaceRules.ConditionSource> codec() { return KeyDispatchDataCodec.of(CODEC); }

    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    @Override
    public SurfaceRules.Condition apply(SurfaceRules.Context ctx) {
        NormalNoise n = ctx.randomState.getOrCreateNoise(DitheredBiomeCondition.NOISE);
        int sea = TerrainConstants.SEA_LEVEL;
        return new SurfaceRules.Condition() {
            long lastXZ = Long.MIN_VALUE;
            boolean value;

            @Override
            public boolean test() {
                if (ctx.lastUpdateXZ != lastXZ) {
                    lastXZ = ctx.lastUpdateXZ;
                    value = compute();
                }
                return value;
            }

            private boolean compute() {
                int x = ctx.blockX, z = ctx.blockZ;
                int top = ColumnHeights.height(ctx.chunk, x, z) - 1;
                if (top > sea + above || top < sea - below) return false;
                if (top < sea) return true;   // shallow ground under the sea next to the beach
                double t = Math.max(0, Math.min(1, 0.5 + 1.6 * n.getValue(x * 0.05, 31.0, z * 0.05)));
                int w = (int) Math.round(minWidth + (maxWidth - minWidth) * t);
                for (int d = 2; d <= w; d += 2) {
                    int dd = d;
                    for (int[] v : DIRS) {
                        int step = v[0] != 0 && v[1] != 0 ? (int) Math.round(dd * 0.7071) : dd;
                        // B9: nearest point of the shared 2-block height lattice (at most 1 block from the sample)
                        if (com.realterra.worldgen.placement.HeightLattice.nearest(ctx.randomState, 2, x + v[0] * step, z + v[1] * step) < sea - 0.5) return true;
                    }
                }
                return false;
            }
        };
    }
}
