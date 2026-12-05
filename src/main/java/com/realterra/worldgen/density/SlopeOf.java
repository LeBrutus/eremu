package com.realterra.worldgen.density;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;

/** 0..1 steepness of a 2D height function (neighbours `step` blocks away); 1 = slope of `full` (blocks per block) or more. */
public record SlopeOf(DensityFunction input, int step, double full) implements DensityFunction {
    public static final MapCodec<SlopeOf> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("input").forGetter(SlopeOf::input),
            Codec.intRange(1, 16).optionalFieldOf("step", 4).forGetter(SlopeOf::step),
            Codec.DOUBLE.optionalFieldOf("full", 1.5).forGetter(SlopeOf::full)
    ).apply(i, SlopeOf::new));
    public static final KeyDispatchDataCodec<SlopeOf> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    @Override
    public double compute(FunctionContext ctx) {
        int x = ctx.blockX(), z = ctx.blockZ();
        double e = input.compute(new SinglePointContext(x + step, 0, z)), w = input.compute(new SinglePointContext(x - step, 0, z));
        double n = input.compute(new SinglePointContext(x, 0, z - step)), s = input.compute(new SinglePointContext(x, 0, z + step));
        return Mth.clamp(Math.max(Math.abs(e - w), Math.abs(s - n)) / (2.0 * step) / full, 0.0, 1.0);
    }

    @Override public void fillArray(double[] ds, ContextProvider p) { p.fillAllDirectly(ds, this); }
    @Override public DensityFunction mapAll(Visitor v) { return v.apply(new SlopeOf(input.mapAll(v), step, full)); }
    @Override public double minValue() { return 0; }
    @Override public double maxValue() { return 1; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
