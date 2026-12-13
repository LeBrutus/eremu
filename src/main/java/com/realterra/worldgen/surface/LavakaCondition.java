package com.realterra.worldgen.surface;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.worldgen.placement.WiredMasks;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.SurfaceRules;

/**
 * {@code realterra:lavaka} (G3): true in a lavaka gully of the Malagasy highlands, its walls and a narrow rim
 * ({@code fan} false), or on the sediment fan below its neck ({@code fan} true), so the surface rule can make them red
 * earth instead of grass or the biome's granite.
 */
public record LavakaCondition(boolean fan) implements SurfaceRules.ConditionSource {
    public static final MapCodec<LavakaCondition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.BOOL.optionalFieldOf("fan", false).forGetter(LavakaCondition::fan)
    ).apply(i, LavakaCondition::new));

    @Override public KeyDispatchDataCodec<? extends SurfaceRules.ConditionSource> codec() { return KeyDispatchDataCodec.of(CODEC); }

    @Override
    public SurfaceRules.Condition apply(SurfaceRules.Context ctx) {
        var lav = WiredMasks.lavaka(ctx.randomState);
        return new SurfaceRules.Condition() {
            long last = Long.MIN_VALUE;
            boolean value;
            @Override public boolean test() {
                if (ctx.lastUpdateXZ != last) {
                    last = ctx.lastUpdateXZ;
                    var at = new DensityFunction.SinglePointContext(ctx.blockX, 0, ctx.blockZ);
                    double b = 0;
                    for (var l : lav) b = Math.max(b, l.lavakaPart(at, fan));
                    value = b >= 0.5;
                }
                return value;
            }
        };
    }
}
