package com.realterra.worldgen.surface;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.SurfaceRules;

/**
 * {@code realterra:surface_gate} (performance): true only where some biome rule can apply, i.e. at or above the
 * preliminary surface (what minecraft:above_preliminary_surface tests), or within `depth` blocks below the lowest of
 * the column's own surface and its four neighbours' (what realterra:exposed and near_surface test). The biome rule
 * block sits behind it, so the 1400 or so stone blocks below each column's surface skip every biome test.
 */
public record SurfaceGateCondition(int depth) implements SurfaceRules.ConditionSource {
    public static final MapCodec<SurfaceGateCondition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("depth", 8).forGetter(SurfaceGateCondition::depth)
    ).apply(i, SurfaceGateCondition::new));

    @Override public KeyDispatchDataCodec<? extends SurfaceRules.ConditionSource> codec() { return KeyDispatchDataCodec.of(CODEC); }

    @Override
    public SurfaceRules.Condition apply(SurfaceRules.Context ctx) {
        return new SurfaceRules.Condition() {
            long last = Long.MIN_VALUE;
            int threshold;
            @Override public boolean test() {
                if (ctx.lastUpdateXZ != last) {
                    last = ctx.lastUpdateXZ;
                    var ch = ctx.chunk;
                    int x = ctx.blockX, z = ctx.blockZ;
                    int h = ColumnHeights.height(ch, x, z);
                    for (int[] d : new int[][]{{0, -1}, {0, 1}, {1, 0}, {-1, 0}}) {
                        int nx = x + d[0], nz = z + d[1];
                        if (nx == ColumnHeights.clampX(ch, nx) && nz == ColumnHeights.clampZ(ch, nz)) h = Math.min(h, ColumnHeights.height(ch, nx, nz));
                    }
                    threshold = Math.min(h - depth, ctx.getMinSurfaceLevel());
                }
                return ctx.blockY >= threshold;
            }
        };
    }
}
