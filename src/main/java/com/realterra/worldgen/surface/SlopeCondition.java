package com.realterra.worldgen.surface;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.SurfaceRules;

/** True when the surface slope of the column (neighbours 2 blocks away on both axes) is within [min, max] degrees. */
public record SlopeCondition(double min, double max) implements SurfaceRules.ConditionSource {
    public static final MapCodec<SlopeCondition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.DOUBLE.optionalFieldOf("min", 0.0).forGetter(SlopeCondition::min),
            Codec.DOUBLE.optionalFieldOf("max", 90.0).forGetter(SlopeCondition::max)
    ).apply(i, SlopeCondition::new));

    @Override public KeyDispatchDataCodec<? extends SurfaceRules.ConditionSource> codec() { return KeyDispatchDataCodec.of(CODEC); }

    @Override
    public SurfaceRules.Condition apply(SurfaceRules.Context ctx) {
        return new SurfaceRules.Condition() {
            long last = Long.MIN_VALUE;
            boolean value;
            @Override public boolean test() {
                if (ctx.lastUpdateXZ != last) {
                    last = ctx.lastUpdateXZ;
                    double s = ColumnHeights.slopeDegrees(ctx, 2);
                    value = s >= min && s <= max;
                }
                return value;
            }
        };
    }
}
