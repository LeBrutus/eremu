package com.realterra.worldgen.surface;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.worldgen.placement.WiredMasks;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.SurfaceRules;

/**
 * {@code realterra:rock_hill} (round 2 B7): true where the owner's terrain-level rock types (realterra:rock_hills:
 * inselbergs and domes) raise the column by at least {@code min} blocks, so the hill is bare rock instead of soil
 * ("smooth rounded rock dome rising from grass", "lone steep rock hill").
 */
public record RockHillCondition(double min) implements SurfaceRules.ConditionSource {
    public static final MapCodec<RockHillCondition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.DOUBLE.optionalFieldOf("min", 4.0).forGetter(RockHillCondition::min)
    ).apply(i, RockHillCondition::new));

    @Override public KeyDispatchDataCodec<? extends SurfaceRules.ConditionSource> codec() { return KeyDispatchDataCodec.of(CODEC); }

    @Override
    public SurfaceRules.Condition apply(SurfaceRules.Context ctx) {
        var hills = WiredMasks.rockHills(ctx.randomState);
        return new SurfaceRules.Condition() {
            long last = Long.MIN_VALUE;
            boolean value;
            @Override public boolean test() {
                if (ctx.lastUpdateXZ != last) {
                    last = ctx.lastUpdateXZ;
                    var at = new DensityFunction.SinglePointContext(ctx.blockX, 0, ctx.blockZ);
                    double b = 0;
                    for (var l : hills) b = Math.max(b, l.rockHillBump(at));
                    value = b >= min;
                }
                return value;
            }
        };
    }
}
