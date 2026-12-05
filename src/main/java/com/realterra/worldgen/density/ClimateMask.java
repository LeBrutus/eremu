package com.realterra.worldgen.density;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.List;

/**
 * 0..1 mask of a biome's climate slots: 1 inside, falling to 0 exactly at the slot edge over `fade` noise units
 * per parameter, so a landform archetype disappears at its biome border. Max over the slots. 2D; cache in JSON.
 * Ranges reaching -1 / +1 are open-ended.
 */
public record ClimateMask(DensityFunction temperature, DensityFunction humidity, DensityFunction continents, DensityFunction erosion,
                          DensityFunction weirdness, List<Slot> slots, List<Double> fade) implements DensityFunction {

    public record Slot(List<Double> t, List<Double> h, List<Double> c, List<Double> e, List<Double> w) {
        static final Codec<List<Double>> RANGE = Codec.DOUBLE.listOf(2, 2);
        public static final Codec<Slot> CODEC = RecordCodecBuilder.create(i -> i.group(
                RANGE.fieldOf("t").forGetter(Slot::t), RANGE.fieldOf("h").forGetter(Slot::h), RANGE.fieldOf("c").forGetter(Slot::c),
                RANGE.fieldOf("e").forGetter(Slot::e), RANGE.fieldOf("w").forGetter(Slot::w)).apply(i, Slot::new));
    }

    public static final MapCodec<ClimateMask> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("temperature").forGetter(ClimateMask::temperature),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("humidity").forGetter(ClimateMask::humidity),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("continents").forGetter(ClimateMask::continents),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("erosion").forGetter(ClimateMask::erosion),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("weirdness").forGetter(ClimateMask::weirdness),
            Slot.CODEC.listOf().fieldOf("slots").forGetter(ClimateMask::slots),
            Codec.DOUBLE.listOf(5, 5).fieldOf("fade").forGetter(ClimateMask::fade)
    ).apply(i, ClimateMask::new));
    public static final KeyDispatchDataCodec<ClimateMask> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    static double inside(double v, List<Double> r, double fade) {
        double lo = r.get(0), hi = r.get(1);
        double a = lo <= -1.0 ? 1.0 : smooth((v - lo) / fade);
        double b = hi >= 1.0 ? 1.0 : smooth((hi - v) / fade);
        return a * b;
    }

    static double smooth(double t) {
        t = Mth.clamp(t, 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }

    @Override
    public double compute(FunctionContext ctx) {
        double t = temperature.compute(ctx), h = humidity.compute(ctx), c = continents.compute(ctx), e = erosion.compute(ctx), w = weirdness.compute(ctx);
        double best = 0;
        for (Slot s : slots) {
            double m = inside(t, s.t(), fade.get(0));
            if (m <= best) continue;
            m *= inside(h, s.h(), fade.get(1));
            if (m <= best) continue;
            m *= inside(c, s.c(), fade.get(2));
            if (m <= best) continue;
            m *= inside(e, s.e(), fade.get(3)) * inside(w, s.w(), fade.get(4));
            best = Math.max(best, m);
        }
        return best;
    }

    @Override public void fillArray(double[] ds, ContextProvider p) { p.fillAllDirectly(ds, this); }
    @Override public DensityFunction mapAll(Visitor v) {
        return v.apply(new ClimateMask(temperature.mapAll(v), humidity.mapAll(v), continents.mapAll(v), erosion.mapAll(v), weirdness.mapAll(v), slots, fade));
    }
    @Override public double minValue() { return 0; }
    @Override public double maxValue() { return 1; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
