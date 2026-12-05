package com.realterra.worldgen.density;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * {@code realterra:soft_cap}: leaves values below {@code knee} alone and bends larger ones smoothly towards
 * {@code limit} (tanh), so stacked landforms (a cone on a high plateau) round off below the build limit instead of
 * being cut flat.
 */
public record SoftCap(DensityFunction input, double knee, double limit) implements DensityFunction {
    public static final MapCodec<SoftCap> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("input").forGetter(SoftCap::input),
            Codec.DOUBLE.fieldOf("knee").forGetter(SoftCap::knee),
            Codec.DOUBLE.fieldOf("limit").forGetter(SoftCap::limit)
    ).apply(i, SoftCap::new));
    public static final KeyDispatchDataCodec<SoftCap> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    @Override
    public double compute(FunctionContext ctx) {
        double v = input.compute(ctx);
        if (v <= knee) return v;
        double r = limit - knee;
        return knee + r * Math.tanh((v - knee) / r);
    }

    @Override public void fillArray(double[] ds, ContextProvider p) { p.fillAllDirectly(ds, this); }
    @Override public DensityFunction mapAll(Visitor v) { return v.apply(new SoftCap(input.mapAll(v), knee, limit)); }
    @Override public double minValue() { return input.minValue(); }
    @Override public double maxValue() { return Math.min(input.maxValue(), limit); }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
