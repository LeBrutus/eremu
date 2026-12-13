package com.realterra.worldgen.density;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.worldgen.biome.CellLayout;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code realterra:relief_envelope} (G4 §1): limits the base landscape's relief to what the biome of each land cell
 * allows (tools/biome_cells.py RELIEF: flat, rolling, hilly, mountain).
 *
 * <p>The base height is split into the continental profile {@code base} and the relief above it, r = input - base.
 * Each land cell has a mean relief R (its seven classify probes). Around that level the relief is scaled by the
 * biome's gain and softly capped (tanh) at its cap; the level itself is kept in the biome's share:
 * <pre>out = base + (1 - inland) r + inland (level R + cap tanh(gain (r - R) / cap))</pre>
 * so a flat biome on high ground becomes a plateau, not a pit, and mountain biomes (1, 1, no cap) keep the input.
 * The cell values blend by distance to the cell border over {@link #blend} blocks on each side, so a flat biome
 * beside a mountain biome rises through foothills. At sea (inland 0) the input passes unchanged.
 */
public record ReliefEnvelope(NoiseHolder noise, DensityFunction cells, DensityFunction input, DensityFunction raw,
                             DensityFunction base, DensityFunction inland, double blend) implements DensityFunction {

    public static final MapCodec<ReliefEnvelope> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            NoiseHolder.CODEC.fieldOf("noise").forGetter(ReliefEnvelope::noise),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("cells").forGetter(ReliefEnvelope::cells),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("input").forGetter(ReliefEnvelope::input),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("raw").forGetter(ReliefEnvelope::raw),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("base").forGetter(ReliefEnvelope::base),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("inland").forGetter(ReliefEnvelope::inland),
            Codec.DOUBLE.optionalFieldOf("blend", 350.0).forGetter(ReliefEnvelope::blend)
    ).apply(i, ReliefEnvelope::new));
    public static final KeyDispatchDataCodec<ReliefEnvelope> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    /** Whether the envelope is off (A/B runs): RT_NOENVELOPE=1 or -Drealterra.noenvelope=true. */
    static final boolean OFF = "1".equals(System.getenv("RT_NOENVELOPE")) || Boolean.getBoolean("realterra.noenvelope");

    /** Mean relief per land cell, per seed: {seed, i, j} -> R. Shared by every chunk and thread. */
    private static final Map<Long, Map<Long, Double>> MEANS = new ConcurrentHashMap<>();
    /** Cache-free copies of input and base for the probes (NoiseChunk's caches are per chunk and single-threaded). */
    private static final Map<Long, DensityFunction[]> CLEAN = new ConcurrentHashMap<>();

    private static final ThreadLocal<double[]> ACC = ThreadLocal.withInitial(() -> new double[8]);

    /** Blend width (blocks each side of a border) of the ocean cells' floors. */
    static final double OCEAN_BLEND = 700;

    @Override
    public double compute(FunctionContext ctx) {
        if (OFF || noise.noise() == null) return input.compute(ctx);
        long seed = BiomeCells.seed(noise);
        CellLayout layout = CellLayout.of(seed, cells);
        double b = base.compute(ctx);
        DensityFunction[] clean = CLEAN.computeIfAbsent(seed, s -> new DensityFunction[]{input.mapAll(f -> f), base.mapAll(f -> f), raw.mapAll(f -> f)});
        double h;
        // G4 §2: the open sea floor follows the blended floor depth of the ocean cells (tools/archetypes.py seabed
        // floors), so the seabed landforms, which fade out at their cell borders, meet one smooth floor there instead
        // of the raw continental profile (that left ridges and walls along every ocean cell border). The local relief
        // (raw - base) is kept; the coast's shallow ramp (base above -60) blends in gradually. Islands go on top.
        double o = 1 - smoothstep(-60, 40, b);
        if (o > 0) {
            double hr = raw.compute(ctx);
            double[] a = ACC.get();
            java.util.Arrays.fill(a, 0);
            layout.oceanCellsNear(ctx.blockX(), ctx.blockZ(), OCEAN_BLEND, (i, j, sx, sz, biome, edge) -> {
                if (biome < 0) return;
                double fl = CellLayout.entry(biome).floor;
                if (Double.isNaN(fl)) return;
                double t = Math.max(0, Math.min(1, 1 - edge / OCEAN_BLEND));
                double w = t * t * (3 - 2 * t);
                a[0] += w; a[1] += w * fl;
            });
            if (a[0] > 0) hr += o * (a[1] / a[0] - b);
            com.realterra.worldgen.island.IslandField f = Islands.OFF ? null : com.realterra.worldgen.island.IslandField.of(seed, clean[2]);
            h = f == null ? hr : f.height(ctx.blockX(), ctx.blockZ(), hr);
        } else h = input.compute(ctx);
        double inl = inland.compute(ctx);
        if (inl <= 0) return h;
        Map<Long, Double> means = MEANS.computeIfAbsent(seed, s -> new ConcurrentHashMap<>());
        if (means.size() > 200_000) means.clear();
        double[] a = ACC.get();
        java.util.Arrays.fill(a, 0);
        double rp = layout.probeRadius();
        double half = CellLayout.CONFIG.transition_width / 2;
        a[6] = -1;
        layout.landCellsNear(ctx.blockX(), ctx.blockZ(), blend + half, (i, j, sx, sz, biome, edge) -> {
            if (biome < 0) return;
            if (edge == 0 && a[0] == 0) a[7] = biome;   // the own cell comes first
            else {
                // a transition strip (Sahel, Kimberley...) on this border has its own envelope: full inside the strip,
                // fading over `blend` beyond it
                int tr = layout.transitionBetween((int) a[7], biome);
                if (tr >= 0) {
                    double u = Math.max(0, Math.min(1, 1 - Math.max(0, edge - half) / blend));
                    double ws = u * u * (3 - 2 * u);
                    if (ws > a[5]) { a[5] = ws; a[6] = tr; }
                }
            }
            double t = Math.max(0, Math.min(1, 1 - edge / blend));
            double w = t * t * (3 - 2 * t);
            if (w <= 0) return;
            double r = means.computeIfAbsent(i * 0x9E3779B97F4A7C15L ^ j, k -> meanRelief(clean, sx, sz, rp));
            CellLayout.Entry e = CellLayout.entry(biome);
            a[0] += w;
            a[1] += w * r;
            a[2] += w * e.relief_level * r;
            a[3] += w * e.relief_gain;
            a[4] += w * (e.relief_cap > 0 ? 1 / e.relief_cap : 0);
        });
        if (a[0] <= 0) return h;
        double mean = a[1] / a[0], level = a[2] / a[0], gain = a[3] / a[0], inv = a[4] / a[0];
        if (a[6] >= 0) {
            CellLayout.Entry e = CellLayout.entry((int) a[6]);
            double ws = a[5];
            level += (e.relief_level * mean - level) * ws;
            gain += (e.relief_gain - gain) * ws;
            inv += ((e.relief_cap > 0 ? 1 / e.relief_cap : 0) - inv) * ws;
        }
        double r = h - b, dev = r - mean;
        double env = inv < 1e-6 ? gain * dev : Math.tanh(gain * dev * inv) / inv;
        return b + (1 - inl) * r + inl * (level + env);
    }

    static double smoothstep(double e0, double e1, double x) {
        double t = Math.max(0, Math.min(1, (x - e0) / (e1 - e0)));
        return t * t * (3 - 2 * t);
    }

    /** Mean of input - base at the seven classify probes of a cell (unwarped site sx, sz). */
    private static double meanRelief(DensityFunction[] f, double sx, double sz, double rp) {
        double sum = 0;
        for (int k = 0; k < 7; k++) {
            double ang = k * Math.PI / 3;
            int x = (int) Math.floor(k == 6 ? sx : sx + rp * Math.cos(ang)), z = (int) Math.floor(k == 6 ? sz : sz + rp * Math.sin(ang));
            var p = new SinglePointContext(x, 0, z);
            sum += f[0].compute(p) - f[1].compute(p);
        }
        return sum / 7;
    }

    @Override public void fillArray(double[] ds, ContextProvider p) { p.fillAllDirectly(ds, this); }
    @Override public DensityFunction mapAll(Visitor v) {
        return v.apply(new ReliefEnvelope(v.visitNoise(noise), cells.mapAll(v), input.mapAll(v), raw.mapAll(v), base.mapAll(v), inland.mapAll(v), blend));
    }
    @Override public double minValue() { return input.minValue(); }
    @Override public double maxValue() { return input.maxValue(); }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
