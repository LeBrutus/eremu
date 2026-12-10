package com.realterra.worldgen.surface;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.worldgen.placement.WiredMasks;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.SurfaceRules;

/** {@code realterra:landmark_rock} (B13): true where a rock landmark (tools/landmarks.py) rises at least {@code min} blocks over the terrain, so it is bare rock. */
public record LandmarkRockCondition(double min) implements SurfaceRules.ConditionSource {
    public static final MapCodec<LandmarkRockCondition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.DOUBLE.optionalFieldOf("min", 3.0).forGetter(LandmarkRockCondition::min)
    ).apply(i, LandmarkRockCondition::new));

    @Override public KeyDispatchDataCodec<? extends SurfaceRules.ConditionSource> codec() { return KeyDispatchDataCodec.of(CODEC); }

    @Override
    public SurfaceRules.Condition apply(SurfaceRules.Context ctx) {
        var marks = WiredMasks.landmarks(ctx.randomState);
        return new SurfaceRules.Condition() {
            long last = Long.MIN_VALUE;
            boolean value;
            @Override public boolean test() {
                if (ctx.lastUpdateXZ != last) {
                    last = ctx.lastUpdateXZ;
                    double b = 0;
                    for (var l : marks) b = Math.max(b, l.rockRise(ctx.blockX, ctx.blockZ));
                    value = b >= min;
                }
                return value;
            }
        };
    }
}
