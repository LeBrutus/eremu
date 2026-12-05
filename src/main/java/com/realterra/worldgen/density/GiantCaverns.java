package com.realterra.worldgen.density;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.worldgen.density.archetype.BlueHoles;
import com.realterra.worldgen.density.archetype.Cells;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.Map;

/**
 * The giant cavern layer (spec "Caves"): huge chambers, up to about 200 blocks tall, between {@code min_y} and
 * {@code max_y}, with stone pillar columns (wide at floor and roof, waisted in the middle). Returns a density to
 * combine with min: negative inside a chamber, large positive elsewhere. Chambers keep a roof of rock at least
 * {@code roof} blocks under the terrain surface, except under a Great Blue Hole shaft ({@link BlueHoles}, where the
 * blue hole mask is set), where a chamber always opens below the shaft floor.
 */
public record GiantCaverns(DensityFunction height, DensityFunction holeMask, NoiseHolder noise, NoiseHolder noise2, Map<String, Double> params)
        implements DensityFunction {

    public static final MapCodec<GiantCaverns> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("height").forGetter(GiantCaverns::height),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("hole_mask").forGetter(GiantCaverns::holeMask),
            NoiseHolder.CODEC.fieldOf("noise").forGetter(GiantCaverns::noise),
            NoiseHolder.CODEC.fieldOf("noise2").forGetter(GiantCaverns::noise2),
            Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("params", Map.of()).forGetter(GiantCaverns::params)
    ).apply(i, GiantCaverns::new));
    public static final KeyDispatchDataCodec<GiantCaverns> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    static final double OUTSIDE = 64.0;

    double p(String k, double d) { Double v = params.get(k); return v == null ? d : v; }

    static double smooth(double e0, double e1, double v) {
        double t = Mth.clamp((v - e0) / (e1 - e0), 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }

    @Override
    public double compute(FunctionContext c) {
        double y = c.blockY(), lo = p("min_y", -400), hi = p("max_y", -150);
        if (y < lo - 8 || y > hi + 8) return OUTSIDE;
        double x = c.blockX(), z = c.blockZ();
        double h = height.compute(c);
        // vertical envelope: full between lo+60 and hi-60, closing towards the layer's floor and ceiling
        double env = smooth(lo, lo + 70, y) * (1.0 - smooth(hi - 70, hi, y));
        double hs = p("size", 260), vs = p("vsize", 170);
        double open = noise.getValue(x / hs, y / vs, z / hs) + 0.22 * noise2.getValue(x / 48, y / 30, z / 48)
                - p("threshold", 0.42) + p("envelope", 0.25) * env;
        open -= 1.2 * (1.0 - env) * (1.0 - env);
        // blue hole: a chamber under the shaft, and no rock roof needed there
        double hole = 0, holeD = Double.MAX_VALUE;
        BlueHoles.Hole bh = BlueHoles.near(x, z);
        if (bh != null) {
            double dx = x - bh.x(), dz = z - bh.z();
            holeD = Math.sqrt(dx * dx + dz * dz);
            if (holeD < bh.radius() + 70 && holeMask.compute(new SinglePointContext(bh.x(), 0, bh.z())) > 0.6) {
                double fy = smooth(-372, -345, y) * (1.0 - smooth(-300, -280, y));
                hole = fy * (1.0 - smooth(bh.radius() * 0.6, bh.radius() + 70, holeD));
                open = Math.max(open, 1.1 * hole - 0.1);
            }
        }
        // rock roof under the terrain surface (oceans, trenches)
        double roof = p("roof", 60);
        if (hole <= 0 || holeD > bh.radius()) open -= Math.max(0, (y - (h - roof - 20)) / 20.0);
        if (open < -0.6) return OUTSIDE;
        // pillar columns
        double cell = p("pillar_cell", 64);
        long seed = Double.doubleToLongBits(noise.getValue(17.3, 4.1, -9.7)) * 0x9E3779B97F4A7C15L;
        Cells.Hit hit = Cells.nearest(seed, x, z, cell, 0.8, new Cells.Hit());
        if (Cells.rand(seed, hit.ix, hit.iz, 2) < p("pillar_chance", 0.45) && hole <= 0) {
            double rad = 3 + 7 * Cells.rand(seed, hit.ix, hit.iz, 3);
            double t = Mth.clamp((y - lo) / (hi - lo), 0, 1);
            double rr = rad * (0.45 + 0.55 * Math.pow(Math.abs(2 * t - 1), 1.4)) * (1 + 0.15 * noise2.getValue(x / 6, y / 9, z / 6));
            if (hit.f1 < rr + 3) open = Math.min(open, (hit.f1 - rr) / 3.0);
        }
        return -open * 3.0;
    }

    @Override public void fillArray(double[] ds, ContextProvider p) { p.fillAllDirectly(ds, this); }
    @Override public DensityFunction mapAll(Visitor v) {
        return v.apply(new GiantCaverns(height.mapAll(v), holeMask.mapAll(v), v.visitNoise(noise), v.visitNoise(noise2), params));
    }
    @Override public double minValue() { return -OUTSIDE; }
    @Override public double maxValue() { return OUTSIDE; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
