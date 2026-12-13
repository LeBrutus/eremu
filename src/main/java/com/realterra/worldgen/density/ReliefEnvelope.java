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
 * <pre>out = base + (1 - inland) rc + inland (level R + cap tanh(gain (r - R) / cap))</pre>
 * where rc is r with its rises softly capped at the same cap (the coast's share of the raw relief).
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

    private static final ThreadLocal<double[]> ACC = ThreadLocal.withInitial(() -> new double[2]);

    /** The cells around one column (own cell first). */
    private static final class Near {
        int n;
        final int[] biome = new int[32];
        final double[] edge = new double[32], mean = new double[32];
        final double[] w = new double[32], s = new double[32], pm = new double[32], pl = new double[32], pg = new double[32], pi = new double[32];
        final boolean[] ramp = new boolean[32];
    }
    private static final ThreadLocal<Near> NEAR = ThreadLocal.withInitial(Near::new);

    /** Relief family rank of a biome: flat 0, rolling 1, hilly 2, mountain (or none) 3. */
    static int rank(CellLayout.Entry e) {
        if (e.relief_cap <= 0) return 3;
        return e.relief_cap < 15 ? 0 : e.relief_cap < 40 ? 1 : 2;
    }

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
        double rp = layout.probeRadius();
        double half = CellLayout.CONFIG.transition_width / 2;
        // Gather the own cell and its neighbours within reach: {biome, edge, mean relief}
        Near nb = NEAR.get();
        nb.n = 0;
        layout.landCellsNear(ctx.blockX(), ctx.blockZ(), Math.max(blend, MAX_RAMP) + half, (i, j, sx, sz, biome, edge) -> {
            if (biome < 0 || nb.n >= nb.biome.length) return;
            nb.biome[nb.n] = biome; nb.edge[nb.n] = edge;
            nb.mean[nb.n] = means.computeIfAbsent(i * 0x9E3779B97F4A7C15L ^ j, k -> meanRelief(clean, sx, sz, rp));
            nb.n++;
        });
        if (nb.n == 0) return h;
        // Foothills belong to the steeper biome: at a border between two families the flatter one's envelope holds
        // right up to the border and the steeper one ramps up from it inside its own cell (so the flat biome stays
        // flat, as its relief gate requires), over a ramp long enough for the level difference (ramp()). Equal
        // families meet half way. A transition strip (Sahel, Kimberley...) keeps its own envelope across its whole
        // width, at the level of its flatter (or lower) side; the other side ramps from it beyond the strip.
        CellLayout.Entry oe = CellLayout.entry(nb.biome[0]);
        int orank = rank(oe);
        double lOwn = oe.relief_level * nb.mean[0];
        // Weights: a ramp neighbour (flatter family, or a strip) has 1 - s, where s rises from 0 at its border over
        // the ramp; every other weight, own included, is multiplied by the other ramps' s, so at a border with a
        // flatter cell only the flatter side's values are left whichever side computes them (a third cell counted on
        // one side and not the other left steps along the border).
        double[] ws = nb.w, ss = nb.s, pm = nb.pm, pl = nb.pl, pg = nb.pg, pi = nb.pi;
        boolean[] isRamp = nb.ramp;
        int m = 0;
        // inside a transition strip only the strips count: other cells would weigh in on one half of the strip and
        // not the other (their rank is compared with each half's own cell), which left 20-30 block steps along the
        // strip's centre line
        boolean inStrip = false;
        for (int k = 1; k < nb.n && !inStrip; k++)
            inStrip = nb.edge[k] < half && layout.transitionBetween(nb.biome[0], nb.biome[k]) >= 0;
        for (int k = 1; k < nb.n; k++) {
            CellLayout.Entry ne = CellLayout.entry(nb.biome[k]);
            double e = nb.edge[k];
            double ln = ne.relief_level * nb.mean[k];
            int rn = rank(ne);
            int tr = layout.transitionBetween(nb.biome[0], nb.biome[k]);
            if (tr >= 0) {
                CellLayout.Entry te = CellLayout.entry(tr);
                // the strip sits at the flatter side's level (equal families: the lower one), so the other side
                // carries the whole rise, over a ramp long enough for its own family's slopes
                boolean useOwn = orank < rn || (orank == rn && lOwn <= ln);
                ss[m] = smoothstep(0, useOwn ? blend : ramp(orank, lOwn - ln), e - half);
                isRamp[m] = true;
                pm[m] = useOwn ? nb.mean[0] : nb.mean[k];
                pl[m] = useOwn ? lOwn : ln;
                pg[m] = te.relief_gain; pi[m] = te.relief_cap > 0 ? 1 / te.relief_cap : 0;
            } else {
                if (rn > orank || inStrip) continue;
                if (rn < orank) { ss[m] = smoothstep(0, ramp(orank, lOwn - ln), e); isRamp[m] = true; }
                else {
                    // equal families meet half way, over a ramp scaled to their level difference
                    double L = Math.max(blend, 0.5 * ramp(orank, lOwn - ln));
                    double t = Math.max(0, Math.min(1, 1 - e / L));
                    ws[m] = t * t * (3 - 2 * t); ss[m] = 1; isRamp[m] = false;
                }
                pm[m] = nb.mean[k]; pl[m] = ln;
                pg[m] = ne.relief_gain; pi[m] = ne.relief_cap > 0 ? 1 / ne.relief_cap : 0;
            }
            if (isRamp[m] && ss[m] >= 1) continue;   // beyond its ramp: no weight, no damping
            m++;
        }
        double ownW = 1;
        for (int k = 0; k < m; k++) if (isRamp[k]) ownW *= ss[k];
        double sw = 0, sMean = 0, sLevel = 0, sGain = 0, sInv = 0;
        for (int k = 0; k < m; k++) {
            double w;
            if (isRamp[k]) {
                w = 1 - ss[k];
                for (int j = 0; j < m; j++) if (j != k && isRamp[j]) w *= ss[j];
            } else w = ws[k] * ownW;
            if (w <= 0) continue;
            sw += w; sMean += w * pm[k]; sLevel += w * pl[k]; sGain += w * pg[k]; sInv += w * pi[k];
        }
        if (sw + ownW <= 1e-9) {
            // at a point where two ramps both start (a corner): plain ramp weights
            for (int k = 0; k < m; k++) {
                double w = isRamp[k] ? 1 - ss[k] : 0;
                sw += w; sMean += w * pm[k]; sLevel += w * pl[k]; sGain += w * pg[k]; sInv += w * pi[k];
            }
        }
        sw += ownW; sMean += ownW * nb.mean[0]; sLevel += ownW * oe.relief_level * nb.mean[0];
        sGain += ownW * oe.relief_gain; sInv += ownW * (oe.relief_cap > 0 ? 1 / oe.relief_cap : 0);
        if (sw <= 0) return h;
        double mean = sMean / sw, level = sLevel / sw, gain = sGain / sw, inv = sInv / sw;
        double r = h - b, dev = r - mean;
        double env = inv < 1e-6 ? gain * dev : Math.tanh(gain * dev * inv) / inv;
        // near the coast (inland < 1) the raw relief keeps its share, but its rises are capped by the same family
        // (a flat coast had raw mountains up to ~75 blocks where inland is about 0.5); dips (bays, sea floor) stay
        double rc = r <= 0 || inv < 1e-6 ? r : Math.min(r, Math.tanh(r * inv) / inv);
        return b + (1 - inl) * rc + inl * (level + env);
    }

    /** Longest foothill ramp (blocks): about half a cell. */
    static final double MAX_RAMP = 1100;
    /** Steepest mean gradient a ramp may have inside a family (flat, rolling, hilly; mountain: none). */
    private static final double[] RAMP_GRADIENT = {0.03, 0.08, 0.2, 0};

    /**
     * Length of the ramp that carries a level difference `dl` inside a biome of family `rank`: at least `blend`, and
     * long enough that the ramp's steepest part (a smoothstep: 1.5 times its mean gradient) stays within the family's
     * gradient, so the foothills of a rolling biome stay rolling. At most MAX_RAMP.
     */
    double ramp(int rank, double dl) {
        double g = RAMP_GRADIENT[Math.min(rank, 3)];
        if (g <= 0) return blend;
        return Math.max(blend, Math.min(MAX_RAMP, 1.5 * Math.abs(dl) / g));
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
