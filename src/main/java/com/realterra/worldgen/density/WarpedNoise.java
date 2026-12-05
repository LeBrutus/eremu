package com.realterra.worldgen.density;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.config.RealTerraConfig;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * A 2D noise sampled through a domain warp, with its horizontal stretch read from config
 * (horizontalScale for terrain noises, biomeScale for climate noises).
 *
 * value = noise((x + wx * warp) * scale / stretch, (z + wz * warp) * scale / stretch)
 * where wx, wz are warp noises sampled at the same frequency and warp is in blocks (also stretched).
 */
public record WarpedNoise(NoiseHolder noise, NoiseHolder warpX, NoiseHolder warpZ, double scale, double warp, Stretch stretch)
        implements DensityFunction {

    public enum Stretch implements StringRepresentable {
        TERRAIN("terrain"), CLIMATE("climate"), NONE("none");
        public static final Codec<Stretch> CODEC = StringRepresentable.fromEnum(Stretch::values);
        private final String name;
        Stretch(String n) { this.name = n; }
        @Override public String getSerializedName() { return name; }
        double factor() {
            return switch (this) {
                case TERRAIN -> RealTerraConfig.get().horizontalScale;
                case CLIMATE -> RealTerraConfig.get().biomeScale;
                case NONE -> 1.0;
            };
        }
    }

    public static final MapCodec<WarpedNoise> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            NoiseHolder.CODEC.fieldOf("noise").forGetter(WarpedNoise::noise),
            NoiseHolder.CODEC.fieldOf("warp_x").forGetter(WarpedNoise::warpX),
            NoiseHolder.CODEC.fieldOf("warp_z").forGetter(WarpedNoise::warpZ),
            Codec.DOUBLE.fieldOf("xz_scale").forGetter(WarpedNoise::scale),
            Codec.DOUBLE.fieldOf("warp").forGetter(WarpedNoise::warp),
            Stretch.CODEC.optionalFieldOf("stretch", Stretch.NONE).forGetter(WarpedNoise::stretch)
    ).apply(i, WarpedNoise::new));
    public static final KeyDispatchDataCodec<WarpedNoise> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    /** Last warp offsets per thread: every terrain and climate noise is warped by the same two noises at the same point. */
    private static final ThreadLocal<double[]> LAST = ThreadLocal.withInitial(() -> new double[]{Double.NaN, 0, 0, 0, 0});
    private static final ThreadLocal<Object[]> LAST_NOISES = ThreadLocal.withInitial(() -> new Object[2]);

    public double sample(double x, double z) {
        double f = stretch.factor();
        double s = scale / f;
        double[] last = LAST.get();
        Object[] ln = LAST_NOISES.get();
        double wx, wz;
        if (last[0] == x && last[1] == z && last[2] == s && ln[0] == warpX.noise() && ln[1] == warpZ.noise() && warpX.noise() != null) {
            wx = last[3]; wz = last[4];
        } else {
            wx = warpX.getValue(x * s, 0, z * s);
            wz = warpZ.getValue(x * s, 0, z * s);
            last[0] = x; last[1] = z; last[2] = s; last[3] = wx; last[4] = wz;
            ln[0] = warpX.noise(); ln[1] = warpZ.noise();
        }
        double w = warp * f;
        return noise.getValue((x + wx * w) * s, 0, (z + wz * w) * s);
    }

    @Override public double compute(FunctionContext ctx) { return sample(ctx.blockX(), ctx.blockZ()); }
    @Override public void fillArray(double[] ds, ContextProvider p) { p.fillAllDirectly(ds, this); }
    @Override public DensityFunction mapAll(Visitor v) {
        return v.apply(new WarpedNoise(v.visitNoise(noise), v.visitNoise(warpX), v.visitNoise(warpZ), scale, warp, stretch));
    }
    @Override public double minValue() { return -noise.maxValue(); }
    @Override public double maxValue() { return noise.maxValue(); }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
