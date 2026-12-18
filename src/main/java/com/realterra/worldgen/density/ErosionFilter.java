package com.realterra.worldgen.density;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.worldgen.TerrainConstants;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * {@code realterra:erosion_filter} (spec A4.6, analytic erosion): a slope-aligned gully filter evaluated per column,
 * after runevision's erosion filter (Phacelle noise). For each octave a jittered cell grid lays stripes across the
 * local downhill direction (each cell gives the phase, its neighbours are blended in), the stripes' own slope is added
 * to the running slope, and the next octave is half the size, so smaller gullies branch off the larger ones at an
 * angle. Only neighbouring cells are read: deterministic and chunk-safe, no simulation.
 * <p>
 * Gullies only cut slopes (flat ground is left alone, finer octaves need steeper ground: {@code detail}), and a fade from
 * the local altitude decides what a stripe does: near peaks (+1) stripes only cut, in valleys (-1) they only fill, in
 * between both. Ocean floors and the first metres above sea level are untouched (beaches are shaped later).
 * <p>
 * Outputs: {@code height} the filtered surface; {@code ridge} +1 on gully ridges, -1 in creases, 0 neutral (the
 * ridgeMask of spec A4.7); {@code wear} the height removed (exposed rock); {@code deposit} the height added.
 */
public final class ErosionFilter implements DensityFunction {

    public enum Output implements StringRepresentable {
        HEIGHT("height"), RIDGE("ridge"), WEAR("wear"), DEPOSIT("deposit");
        public static final Codec<Output> CODEC = StringRepresentable.fromEnum(Output::values);
        private final String name;
        Output(String n) { this.name = n; }
        @Override public String getSerializedName() { return name; }
    }

    public record Params(double strength, int octaves, double cell, double lacunarity, double detail, double slopeLo,
                         double slopeHi, double fadeRange, double rounding) {
        public static final Codec<Params> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.DOUBLE.optionalFieldOf("strength", 0.16).forGetter(Params::strength),
                Codec.intRange(1, 6).optionalFieldOf("octaves", 3).forGetter(Params::octaves),
                Codec.DOUBLE.optionalFieldOf("cell", 64.0).forGetter(Params::cell),
                Codec.DOUBLE.optionalFieldOf("lacunarity", 0.5).forGetter(Params::lacunarity),
                Codec.DOUBLE.optionalFieldOf("detail", 0.15).forGetter(Params::detail),
                Codec.DOUBLE.optionalFieldOf("slope_lo", 0.08).forGetter(Params::slopeLo),
                Codec.DOUBLE.optionalFieldOf("slope_hi", 0.45).forGetter(Params::slopeHi),
                Codec.DOUBLE.optionalFieldOf("fade_range", 40.0).forGetter(Params::fadeRange),
                Codec.DOUBLE.optionalFieldOf("rounding", 0.35).forGetter(Params::rounding)
        ).apply(i, Params::new));
    }

    public static final MapCodec<ErosionFilter> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("input").forGetter(ErosionFilter::input),
            Params.CODEC.fieldOf("params").forGetter(ErosionFilter::params),
            Output.CODEC.optionalFieldOf("output", Output.HEIGHT).forGetter(ErosionFilter::output)
    ).apply(i, ErosionFilter::new));
    public static final KeyDispatchDataCodec<ErosionFilter> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    /** Mean of the input on a 64-block lattice (for the altitude fade), shared by copies of one wiring. G4 speed: 65536
     *  slots (Streams Reflowing samples heights over wide areas and thrashed 4096), and the lattice points themselves
     *  are cached too, so a mean costs one height evaluation instead of ten. */
    private static final int LATTICE = 64, BITS = 16, SIZE = 1 << BITS, MASK = SIZE - 1;
    private record Entry(long key, double value) {}

    private final DensityFunction input;
    private final Params params;
    private final Output output;
    private final AtomicReferenceArray<Entry> means;
    private final AtomicReferenceArray<Entry> points;

    public ErosionFilter(DensityFunction input, Params params, Output output) { this(input, params, output, new AtomicReferenceArray<>(SIZE)); }

    private ErosionFilter(DensityFunction input, Params params, Output output, AtomicReferenceArray<Entry> means) {
        this(input, params, output, means, new AtomicReferenceArray<>(SIZE));
    }

    private ErosionFilter(DensityFunction input, Params params, Output output, AtomicReferenceArray<Entry> means, AtomicReferenceArray<Entry> points) {
        this.input = input; this.params = params; this.output = output; this.means = means; this.points = points;
    }

    private static int slot(long key) { return (int) ((key * 0x9E3779B97F4A7C15L) >>> (64 - BITS)) & MASK; }

    /** The input at lattice point (lx, lz). */
    private double point(int lx, int lz) {
        long key = ((long) lx << 32) | (lz & 0xFFFFFFFFL);
        int idx = slot(key);
        Entry e = points.get(idx);
        if (e != null && e.key == key) return e.value;
        double v = in(lx * LATTICE, lz * LATTICE);
        points.set(idx, new Entry(key, v));
        return v;
    }

    public DensityFunction input() { return input; }
    public Params params() { return params; }
    public Output output() { return output; }

    private double in(int x, int z) { return input.compute(new SinglePointContext(x, 0, z)); }

    private double latticeMean(int lx, int lz) {
        long key = ((long) lx << 32) | (lz & 0xFFFFFFFFL);
        int idx = slot(key);
        Entry e = means.get(idx);
        if (e != null && e.key == key) return e.value;
        double m = (2 * point(lx, lz) + point(lx + 1, lz) + point(lx - 1, lz) + point(lx, lz + 1) + point(lx, lz - 1)
                + point(lx + 2, lz) + point(lx - 2, lz) + point(lx, lz + 2) + point(lx, lz - 2)) / 10.0;
        means.set(idx, new Entry(key, m));
        return m;
    }

    /** Smoothly interpolated mean of the input over about 250 blocks around (x, z). */
    private double localMean(int x, int z) {
        int lx = Math.floorDiv(x, LATTICE), lz = Math.floorDiv(z, LATTICE);
        double fx = (x - lx * (double) LATTICE) / LATTICE, fz = (z - lz * (double) LATTICE) / LATTICE;
        fx = fx * fx * (3 - 2 * fx); fz = fz * fz * (3 - 2 * fz);
        double a = latticeMean(lx, lz), b = latticeMean(lx + 1, lz), c = latticeMean(lx, lz + 1), d = latticeMean(lx + 1, lz + 1);
        return Mth.lerp(fz, Mth.lerp(fx, a, b), Mth.lerp(fx, c, d));
    }

    private static double smooth(double lo, double hi, double v) {
        double t = Mth.clamp((v - lo) / (hi - lo), 0.0, 1.0);
        return t * t * (3 - 2 * t);
    }

    private static long hash(long a, long b, long salt) {
        long h = a * 0x9E3779B97F4A7C15L ^ b * 0xC2B2AE3D27D4EB4FL ^ salt;
        h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29;
        return h;
    }

    /** {height, ridge, wear, deposit} at (x, z). */
    public double[] sample(int x, int z) {
        double h0 = in(x, z);
        int sea = TerrainConstants.SEA_LEVEL;
        double land = smooth(sea + 2, sea + 14, h0);
        if (land <= 0) return new double[]{h0, 0, 0, 0};
        final int d = 4;
        double gx = (in(x + d, z) - in(x - d, z)) / (2.0 * d), gz = (in(x, z + d) - in(x, z - d)) / (2.0 * d);
        double fade = Math.tanh((h0 - localMean(x, z)) / params.fadeRange());
        double h = h0, ridgeSum = 0, ampSum = 0, cell = params.cell();
        for (int o = 0; o < params.octaves(); o++, cell *= params.lacunarity()) {
            double s = Math.sqrt(gx * gx + gz * gz);
            // finer octaves only on steeper ground (detail), none on the flat
            double lo = params.slopeLo() + o * params.detail(), hi = params.slopeHi() + o * params.detail();
            double amp = params.strength() * cell * smooth(lo, hi, s) * land;
            if (amp < 1e-3 || s < 1e-6) continue;
            double nx = -gz / s, nz = gx / s;              // across the slope: stripes run downhill
            int cx = Math.floorDiv(x, (int) cell), cz = Math.floorDiv(z, (int) cell);
            double v = 0, dv = 0, wsum = 0, k = 2 * Math.PI / cell;
            for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
                long hh = hash(cx + i, cz + j, o * 0x632BE59BD9B4E019L);
                double px = (cx + i + 0.15 + 0.7 * ((hh & 0xFFFF) / 65535.0)) * cell;
                double pz = (cz + j + 0.15 + 0.7 * (((hh >>> 16) & 0xFFFF) / 65535.0)) * cell;
                double ddx = (x - px) / cell, ddz = (z - pz) / cell, r2 = ddx * ddx + ddz * ddz;
                if (r2 >= 2.25) continue;
                double w = 1 - r2 / 2.25; w = w * w * w;
                double ph = ((x - px) * nx + (z - pz) * nz) * k;
                v += w * Math.cos(ph); dv -= w * Math.sin(ph) * k;
                wsum += w;
            }
            if (wsum <= 0) continue;
            v /= wsum; dv /= wsum;
            // rounding: broaden ridges and creases (|v| pushed toward 1 at its extremes)
            double r = params.rounding();
            v = Mth.clamp(v * (1 + r), -1, 1);
            double off = amp * 0.5 * (v - fade);
            h += off;
            gx += amp * 0.5 * dv * nx; gz += amp * 0.5 * dv * nz;
            ridgeSum += v * amp; ampSum += amp;
        }
        double ridge = ampSum > 0 ? ridgeSum / ampSum : 0;
        return new double[]{h, ridge, Math.max(0, h0 - h), Math.max(0, h - h0)};
    }

    @Override
    public double compute(FunctionContext ctx) {
        double[] s = sample(ctx.blockX(), ctx.blockZ());
        return switch (output) { case HEIGHT -> s[0]; case RIDGE -> s[1]; case WEAR -> s[2]; case DEPOSIT -> s[3]; };
    }

    @Override public void fillArray(double[] ds, ContextProvider p) { p.fillAllDirectly(ds, this); }

    @Override
    public DensityFunction mapAll(Visitor v) {
        ColumnCache.RebindWatch w = new ColumnCache.RebindWatch(v);
        DensityFunction a = input.mapAll(w);
        return v.apply(w.rebound ? new ErosionFilter(a, params, output, new AtomicReferenceArray<>(SIZE)) : new ErosionFilter(a, params, output, means, points));
    }

    @Override public boolean equals(Object o) {
        return o == this || o instanceof ErosionFilter f && f.input.equals(input) && f.params.equals(params) && f.output == output;
    }
    @Override public int hashCode() { return (input.hashCode() * 31 + params.hashCode()) * 31 + output.ordinal(); }

    @Override public double minValue() { return output == Output.HEIGHT ? input.minValue() - 64 : output == Output.RIDGE ? -1 : 0; }
    @Override public double maxValue() { return output == Output.HEIGHT ? input.maxValue() + 64 : output == Output.RIDGE ? 1 : 64; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
