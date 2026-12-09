package com.realterra.worldgen.density;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.worldgen.island.IslandField;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * {@code realterra:islands}: the base height with the islands of {@link IslandField} raised out of the ocean
 * (spec Part B 1.10). {@code input} is the base height before islands (it decides where open, deep water is), so the
 * islands never depend on themselves. 2D; cache in JSON.
 */
public record Islands(DensityFunction.NoiseHolder noise, DensityFunction input) implements DensityFunction {
    public static final MapCodec<Islands> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.NoiseHolder.CODEC.fieldOf("noise").forGetter(Islands::noise),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("input").forGetter(Islands::input)
    ).apply(i, Islands::new));
    public static final KeyDispatchDataCodec<Islands> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    /** Whether islands are off (A/B runs): system property or environment RT_NOISLANDS=1. */
    static final boolean OFF = "1".equals(System.getenv("RT_NOISLANDS")) || Boolean.getBoolean("realterra.noislands");

    public IslandField field() {
        if (OFF || noise.noise() == null) return null;
        return IslandField.of(BiomeCells.seed(noise), input);
    }

    @Override
    public double compute(FunctionContext ctx) {
        double h = input.compute(ctx);
        IslandField f = field();
        return f == null ? h : f.height(ctx.blockX(), ctx.blockZ(), h);
    }

    @Override public void fillArray(double[] ds, ContextProvider p) { p.fillAllDirectly(ds, this); }
    @Override public DensityFunction mapAll(Visitor v) { return v.apply(new Islands(v.visitNoise(noise), input.mapAll(v))); }
    @Override public double minValue() { return input.minValue(); }
    @Override public double maxValue() { return input.maxValue() + 400; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
