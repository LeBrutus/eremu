package com.realterra.worldgen.density;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * {@code realterra:uniform}: maps a roughly normal noise value (centred on 0, standard deviation {@code sigma}) to
 * an evenly spread value in -1..1 (its normal CDF, rescaled). The climate layout splits temperature and humidity
 * into bands of equal width, so this makes each band cover the same share of the world.
 */
public record Uniform(DensityFunction input, double sigma) implements DensityFunction {
    public static final MapCodec<Uniform> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("input").forGetter(Uniform::input),
            Codec.doubleRange(0.01, 2.0).fieldOf("sigma").forGetter(Uniform::sigma)
    ).apply(i, Uniform::new));
    public static final KeyDispatchDataCodec<Uniform> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    /** erf, Abramowitz and Stegun 7.1.26 (max error 1.5e-7). */
    static double erf(double x) {
        double s = Math.signum(x), a = Math.abs(x);
        double t = 1.0 / (1.0 + 0.3275911 * a);
        double y = 1.0 - ((((1.061405429 * t - 1.453152027) * t + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * Math.exp(-a * a);
        return s * y;
    }

    @Override public double compute(FunctionContext ctx) { return erf(input.compute(ctx) / (sigma * Math.sqrt(2.0))); }
    @Override public void fillArray(double[] ds, ContextProvider p) { p.fillAllDirectly(ds, this); }
    @Override public DensityFunction mapAll(Visitor v) { return v.apply(new Uniform(input.mapAll(v), sigma)); }
    @Override public double minValue() { return -1; }
    @Override public double maxValue() { return 1; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
