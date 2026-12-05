package com.realterra.worldgen.surface;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.SurfaceRules;

/**
 * Scree: true near the base of a cliff. Looks up to `radius` blocks along both axes (inside the chunk) for a column
 * at least `rise` blocks higher than this one; passes with a probability that falls off with distance to it.
 */
public record NearCliffCondition(int radius, int rise) implements SurfaceRules.ConditionSource {
    public static final MapCodec<NearCliffCondition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(1, 8).fieldOf("radius").forGetter(NearCliffCondition::radius),
            Codec.intRange(1, 512).fieldOf("rise").forGetter(NearCliffCondition::rise)
    ).apply(i, NearCliffCondition::new));

    @Override public KeyDispatchDataCodec<? extends SurfaceRules.ConditionSource> codec() { return KeyDispatchDataCodec.of(CODEC); }

    @Override
    public SurfaceRules.Condition apply(SurfaceRules.Context ctx) {
        return new SurfaceRules.Condition() {
            long last = Long.MIN_VALUE;
            boolean value;
            @Override public boolean test() {
                if (ctx.lastUpdateXZ != last) {
                    last = ctx.lastUpdateXZ;
                    var ch = ctx.chunk;
                    int x = ctx.blockX, z = ctx.blockZ;
                    int h = ColumnHeights.height(ch, x, z);
                    int nearest = Integer.MAX_VALUE;
                    for (int d = 1; d <= radius && nearest == Integer.MAX_VALUE; d++) {
                        int[][] off = {{d, 0}, {-d, 0}, {0, d}, {0, -d}, {d, d}, {-d, -d}, {d, -d}, {-d, d}};
                        for (int[] o : off) {
                            int nx = x + o[0], nz = z + o[1];
                            if (nx != ColumnHeights.clampX(ch, nx) || nz != ColumnHeights.clampZ(ch, nz)) continue;
                            if (ColumnHeights.height(ch, nx, nz) - h >= rise) { nearest = d; break; }
                        }
                    }
                    if (nearest == Integer.MAX_VALUE) value = false;
                    else {
                        double p = 1.0 - (nearest - 1.0) / radius;
                        long seed = Mth.getSeed(x, 7, z);
                        value = ((seed >>> 16) & 1023) / 1024.0 < p;
                    }
                }
                return value;
            }
        };
    }
}
