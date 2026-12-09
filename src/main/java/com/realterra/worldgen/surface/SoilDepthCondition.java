package com.realterra.worldgen.surface;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.SurfaceRules;

/**
 * {@code realterra:soil_depth} (spec A4.7 data maps): true when the column's soil depth is within [min, max]. Starting
 * formula of the spec:
 * <pre>
 *   soilDepth = clamp(base * (1 - smoothstep(slopeLo, slopeHi, slope)) + 3 deposition - 4 wear
 *                     + 1.5 concavity - 1 convexity, 0, 6)
 * </pre>
 * slope in degrees over 2 blocks (chunk heights); concavity / convexity from the height Laplacian over 4 blocks
 * (blocks of height difference per 4 blocks, capped at 1) and the erosion filter's ridge mask (crease = concave);
 * wear and deposition from the erosion filter, in units of 4 blocks of removed / added height.
 */
public record SoilDepthCondition(double min, double max, double base, double slopeLo, double slopeHi) implements SurfaceRules.ConditionSource {
    public static final MapCodec<SoilDepthCondition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.DOUBLE.optionalFieldOf("min", 0.0).forGetter(SoilDepthCondition::min),
            Codec.DOUBLE.optionalFieldOf("max", 6.0).forGetter(SoilDepthCondition::max),
            Codec.DOUBLE.optionalFieldOf("base", 3.0).forGetter(SoilDepthCondition::base),
            Codec.DOUBLE.optionalFieldOf("slope_lo", 30.0).forGetter(SoilDepthCondition::slopeLo),
            Codec.DOUBLE.optionalFieldOf("slope_hi", 45.0).forGetter(SoilDepthCondition::slopeHi)
    ).apply(i, SoilDepthCondition::new));

    @Override public KeyDispatchDataCodec<? extends SurfaceRules.ConditionSource> codec() { return KeyDispatchDataCodec.of(CODEC); }

    static double smooth(double lo, double hi, double v) {
        double t = Mth.clamp((v - lo) / (hi - lo), 0.0, 1.0);
        return t * t * (3 - 2 * t);
    }

    /** Soil depth of the column the context is on. */
    static double depth(SurfaceRules.Context ctx, double base, double slopeLo, double slopeHi) {
        var ch = ctx.chunk;
        int x = ctx.blockX, z = ctx.blockZ;
        double slope = ColumnHeights.slopeDegrees(ctx, 2);
        int h = ColumnHeights.height(ch, x, z);
        double lap = (ColumnHeights.height(ch, ColumnHeights.clampX(ch, x + 4), z) + ColumnHeights.height(ch, ColumnHeights.clampX(ch, x - 4), z)
                + ColumnHeights.height(ch, x, ColumnHeights.clampZ(ch, z + 4)) + ColumnHeights.height(ch, x, ColumnHeights.clampZ(ch, z - 4)) - 4.0 * h) / 4.0;
        double wear = 0, dep = 0, ridge = 0;
        var erosion = com.realterra.worldgen.placement.WiredMasks.erosion(ctx.randomState);
        if (erosion != null) {
            double[] s = erosion.sample(x, z);
            ridge = s[1]; wear = s[2] / 4.0; dep = s[3] / 4.0;
        }
        double concave = Mth.clamp(lap / 4.0, 0, 1) + Math.max(0, -ridge) * 0.5;
        double convex = Mth.clamp(-lap / 4.0, 0, 1) + Math.max(0, ridge) * 0.5;
        return Mth.clamp(base * (1 - smooth(slopeLo, slopeHi, slope)) + 3 * Math.min(dep, 1) - 4 * Math.min(wear, 1)
                + 1.5 * concave - convex, 0, 6);
    }

    @Override
    public SurfaceRules.Condition apply(SurfaceRules.Context ctx) {
        return new SurfaceRules.Condition() {
            long last = Long.MIN_VALUE;
            boolean value;
            @Override public boolean test() {
                if (ctx.lastUpdateXZ != last) {
                    last = ctx.lastUpdateXZ;
                    double sd = depth(ctx, base, slopeLo, slopeHi);
                    value = sd >= min && sd <= max;
                }
                return value;
            }
        };
    }
}
