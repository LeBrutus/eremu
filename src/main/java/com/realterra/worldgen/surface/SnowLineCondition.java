package com.realterra.worldgen.surface;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/**
 * {@code realterra:snow_line} (spec A4.7 snow by aspect and passes): true above the column's snow line. The line is
 * {@code y}, lowered up to {@code shade} blocks on north-facing slopes and up to half that in creases (erosion filter
 * ridge mask), raised up to {@code sun} blocks on south-facing convex ridges. Over {@code band} blocks above the line the
 * cover builds in three steps (a third of the columns, two thirds, all), picked by a smooth noise, not a dither.
 */
public record SnowLineCondition(int y, double shade, double sun, double band, ResourceKey<NormalNoise.NoiseParameters> noise)
        implements SurfaceRules.ConditionSource {
    public static final MapCodec<SnowLineCondition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.fieldOf("y").forGetter(SnowLineCondition::y),
            Codec.DOUBLE.optionalFieldOf("shade", 12.0).forGetter(SnowLineCondition::shade),
            Codec.DOUBLE.optionalFieldOf("sun", 8.0).forGetter(SnowLineCondition::sun),
            Codec.DOUBLE.optionalFieldOf("band", 24.0).forGetter(SnowLineCondition::band),
            ResourceKey.codec(Registries.NOISE).fieldOf("noise").forGetter(SnowLineCondition::noise)
    ).apply(i, SnowLineCondition::new));

    @Override public KeyDispatchDataCodec<? extends SurfaceRules.ConditionSource> codec() { return KeyDispatchDataCodec.of(CODEC); }

    @Override
    public SurfaceRules.Condition apply(SurfaceRules.Context ctx) {
        NormalNoise n = ctx.randomState.getOrCreateNoise(noise);
        var erosion = com.realterra.worldgen.placement.WiredMasks.erosion(ctx.randomState);
        return new SurfaceRules.Condition() {
            long last = Long.MIN_VALUE;
            double line, cover;
            @Override public boolean test() {
                if (ctx.lastUpdateXZ != last) {
                    last = ctx.lastUpdateXZ;
                    var ch = ctx.chunk;
                    int x = ctx.blockX, z = ctx.blockZ;
                    // the line is never below y - 1.5 shade, and the rules only reach blocks up to the column's top:
                    // a column whose top is lower has no snow, without the erosion sample (G4b speed; exact)
                    if (ColumnHeights.height(ch, x, z) + 1 < y - 1.5 * shade) { line = Double.POSITIVE_INFINITY; cover = 0; return false; }
                    // height rises toward +z (south) on a slope that faces north
                    int zs = ColumnHeights.clampZ(ch, z + 2), zn = ColumnHeights.clampZ(ch, z - 2);
                    int xe = ColumnHeights.clampX(ch, x + 2), xw = ColumnHeights.clampX(ch, x - 2);
                    double dz = zs == zn ? 0 : (ColumnHeights.height(ch, x, zs) - ColumnHeights.height(ch, x, zn)) / (double) (zs - zn);
                    double dx = xe == xw ? 0 : (ColumnHeights.height(ch, xe, z) - ColumnHeights.height(ch, xw, z)) / (double) (xe - xw);
                    double g = Math.sqrt(dx * dx + dz * dz);
                    double north = g < 1e-6 ? 0 : (dz / g) * Mth.clamp(g / 0.6, 0, 1);   // +1 steep north face, -1 steep south face
                    double ridge = erosion == null ? 0 : erosion.sample(x, z)[1];
                    double shift = -shade * Math.max(0, north) + sun * Math.max(0, -north) * Math.max(0, ridge)
                            - 0.5 * shade * Math.max(0, -ridge);
                    line = y + shift;
                    cover = Mth.clamp(0.5 + 0.6 * n.getValue(x * 0.5, 0, z * 0.5), 0, 0.999);
                }
                double t = (ctx.blockY - line) / band;
                if (t <= 0) return false;
                double step = Math.min(3, Math.ceil(t * 3)) / 3.0;   // 1/3, 2/3, full
                return cover < step;
            }
        };
    }
}
