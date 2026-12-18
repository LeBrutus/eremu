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
    private static final Map<Long, Map<Long, double[]>> MEANS = new ConcurrentHashMap<>();
    /** Cache-free copies of input and base for the probes (NoiseChunk's caches are per chunk and single-threaded). */
    private static final Map<Long, DensityFunction[]> CLEAN = new ConcurrentHashMap<>();

    private static final ThreadLocal<double[]> ACC = ThreadLocal.withInitial(() -> new double[2]);
    /** Debug (WorldMaps RT_ENVDBG): print the cells that weigh in at a column. */
    public static volatile boolean DBG;

    /** The cells around one column (own cell first). */
    private static final class Near {
        int n;
        final int[] biome = new int[32];
        final double[] edge = new double[32], q = new double[32], mean = new double[32], level = new double[32], base = new double[32];
        final double[] w = new double[32], s = new double[32], pm = new double[32], pl = new double[32], pg = new double[32], pi = new double[32], pb = new double[32], pf = new double[32];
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
            layout.oceanCellsNear(ctx.blockX(), ctx.blockZ(), OCEAN_BLEND, (i, j, sx, sz, biome, edge, q) -> {
                if (biome < 0) return;
                double fl = CellLayout.entry(biome).floor;
                if (Double.isNaN(fl)) return;
                double t = Math.max(0, Math.min(1, 1 - q / OCEAN_BLEND));   // q: no seams at other borders
                double w = t * t * (3 - 2 * t);
                a[0] += w; a[1] += w * fl;
            });
            if (a[0] > 0) hr += o * (a[1] / a[0] - b);
            com.realterra.worldgen.island.IslandField f = Islands.OFF ? null : com.realterra.worldgen.island.IslandField.of(seed, clean[2]);
            h = f == null ? hr : f.height(ctx.blockX(), ctx.blockZ(), hr);
        } else h = input.compute(ctx);
        double inl = inland.compute(ctx);
        if (inl <= 0) return h;
        double[] P = PARAMS.get();
        if (!params(seed, layout, clean, ctx.blockX(), ctx.blockZ(), P)) return h;
        double mean = P[0], level = P[1], gain = P[2], inv = P[3];
        // the flattened base: each cell's share of the continental tilt is replaced by its mean base
        double flat = P[5] - P[4] * b;
        double r = h - b, dev = r - mean;
        double env = inv < 1e-6 ? gain * dev : Math.tanh(gain * dev * inv) / inv;
        // near the coast (inland < 1) the raw relief keeps its share, but its rises are capped by the same family
        // (a flat coast had raw mountains up to ~75 blocks where inland is about 0.5); dips (bays, sea floor) stay
        double rc = r <= 0 || inv < 1e-6 ? r : Math.min(r, Math.tanh(r * inv) / inv);
        return b + (1 - inl) * rc + inl * (flat + level + env);
    }

    /** Lattice spacing (blocks) of the envelope's blend parameters, interpolated between (G4 speed). */
    static final int LATTICE = 16;
    private static final ThreadLocal<double[]> PARAMS = ThreadLocal.withInitial(() -> new double[6]);
    private static final ThreadLocal<double[]> CORNER = ThreadLocal.withInitial(() -> new double[6]);
    /** Per-thread lattice cache: key, valid flag and the six parameters per slot. */
    private static final class Lattice { final long[] key = new long[4096]; final double[] v = new double[4096 * 7]; long seed = Long.MIN_VALUE; }
    private static final ThreadLocal<Lattice> LAT = ThreadLocal.withInitial(Lattice::new);

    /**
     * The envelope's blend parameters at a column, {mean relief, level, gain, 1/cap, flatten share, flatten share x mean
     * base} (all normalised by the weight sum): bilinear between the LATTICE points around it. They are smooth (every
     * blend is at least 350 blocks wide), so the cell search runs about 9 times per chunk instead of 256.
     */
    private boolean params(long seed, CellLayout layout, DensityFunction[] clean, int x, int z, double[] out) {
        if (DBG) return paramsAt(seed, layout, clean, x, z, out);
        int lx = Math.floorDiv(x, LATTICE), lz = Math.floorDiv(z, LATTICE);
        double fx = (x - lx * LATTICE) / (double) LATTICE, fz = (z - lz * LATTICE) / (double) LATTICE;
        java.util.Arrays.fill(out, 0);
        Lattice lat = LAT.get();
        if (lat.seed != seed) { java.util.Arrays.fill(lat.key, Long.MIN_VALUE); lat.seed = seed; }
        for (int c = 0; c < 4; c++) {
            int cx = lx + (c & 1), cz = lz + (c >> 1);
            double w = ((c & 1) == 1 ? fx : 1 - fx) * ((c >> 1) == 1 ? fz : 1 - fz);
            long key = ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
            int slot = (int) ((key * 0x9E3779B97F4A7C15L) >>> 52);
            int o = slot * 7;
            if (lat.key[slot] != key) {
                double[] cv = CORNER.get();
                boolean ok = paramsAt(seed, layout, clean, cx * LATTICE, cz * LATTICE, cv);
                lat.key[slot] = key;
                lat.v[o] = ok ? 1 : 0;
                System.arraycopy(cv, 0, lat.v, o + 1, 6);
            }
            if (lat.v[o] == 0) return paramsAt(seed, layout, clean, x, z, out);   // a corner without cells: exact
            for (int k = 0; k < 6; k++) out[k] += w * lat.v[o + 1 + k];
        }
        return true;
    }

    /** The blend parameters at one column (see params); false where no land cell is near. */
    private boolean paramsAt(long seed, CellLayout layout, DensityFunction[] clean, int x, int z, double[] out) {
        Map<Long, double[]> means = MEANS.computeIfAbsent(seed, s -> new ConcurrentHashMap<>());
        if (means.size() > 200_000) { means.clear(); EFF.computeIfAbsent(seed, s -> new ConcurrentHashMap<>()).clear(); }
        double rp = layout.probeRadius();
        double half = CellLayout.CONFIG.transition_width / 2;
        // Gather the own cell and its neighbours within reach: {biome, edge, mean relief}
        Near nb = NEAR.get();
        nb.n = 0;
        layout.landCellsNear(x, z, Math.max(blend, MAX_RAMP) + half, (i, j, sx, sz, biome, edge, q) -> {
            if (biome < 0 || nb.n >= nb.biome.length) return;
            nb.biome[nb.n] = biome; nb.edge[nb.n] = edge; nb.q[nb.n] = q;
            double[] mb = mean(means, clean, rp, i, j, sx, sz);
            nb.mean[nb.n] = mb[0]; nb.base[nb.n] = mb[1];
            nb.level[nb.n] = effLevel(seed, layout, means, clean, rp, i, j);
            nb.n++;
        });
        if (nb.n == 0) return false;
        // Foothills belong to the steeper biome: at a border between two families the flatter one's envelope holds
        // right up to the border and the steeper one ramps up from it inside its own cell (so the flat biome stays
        // flat, as its relief gate requires), over a ramp long enough for the level difference (ramp()). Equal
        // families meet half way. A transition strip (Sahel, Kimberley...) keeps its own envelope across its whole
        // width, low (its own level share of its flatter side's mean); both sides ramp from it beyond the strip.
        CellLayout.Entry oe = CellLayout.entry(nb.biome[0]);
        int orank = rank(oe);
        // levels are relative to the base; ramps are sized on absolute heights (cell level + mean base)
        double lOwn = nb.level[0], hOwn = lOwn + nb.base[0], rawOwn = oe.relief_level * nb.mean[0] + nb.base[0];
        // Weights: a ramp neighbour (flatter family, or a strip) has 1 - s, where s rises from 0 at its border over
        // the ramp; every other weight, own included, is multiplied by the other ramps' s, so at a border with a
        // flatter cell only the flatter side's values are left whichever side computes them (a third cell counted on
        // one side and not the other left steps along the border).
        double[] ws = nb.w, ss = nb.s, pm = nb.pm, pl = nb.pl, pg = nb.pg, pi = nb.pi, pb = nb.pb, pf = nb.pf;
        boolean[] isRamp = nb.ramp;
        int m = 0;
        // inside a transition strip only the strips count: other cells would weigh in on one half of the strip and
        // not the other (their rank is compared with each half's own cell), which left 20-30 block steps along the
        // strip's centre line
        boolean inStrip = false;
        for (int k = 1; k < nb.n && !inStrip; k++)
            inStrip = nb.edge[k] < half && layout.transitionBetween(nb.biome[0], nb.biome[k]) >= 0;
        double[] acc = ACC5.get();
        java.util.Arrays.fill(acc, 0);
        // The strip segments around, blended: every segment counts, also those between two other cells (at a
        // junction of three cells each side saw only its own two segments, at different heights, and left 30-block
        // steps). The weight of the segment between cells x and y falls with both cells' q (0 for the own cell): the
        // same from every side of every border, so the segments meet smoothly. Inside a strip this blend is the
        // envelope; outside, the cells ramp from it (so the strip's edge has no step either).
        double[] sacc = SACC.get();
        java.util.Arrays.fill(sacc, 0);
        boolean anyStrip = inStrip;
        for (int k = 1; k < nb.n && !anyStrip; k++) anyStrip = layout.transitionBetween(nb.biome[0], nb.biome[k]) >= 0;
        if (anyStrip) {
            for (int px = 0; px < nb.n; px++) for (int py = px + 1; py < nb.n; py++) {
                double w = stripWeight(nb.q[px], half) * stripWeight(nb.q[py], half);
                if (w <= 0) continue;
                int tr = layout.transitionBetween(nb.biome[px], nb.biome[py]);
                if (tr < 0) continue;
                CellLayout.Entry ex = CellLayout.entry(nb.biome[px]), ey = CellLayout.entry(nb.biome[py]), te = CellLayout.entry(tr);
                int rx = rank(ex), ry = rank(ey);
                double hx = ex.relief_level * nb.mean[px] + nb.base[px], hy = ey.relief_level * nb.mean[py] + nb.base[py];
                int sd = rx < ry || (rx == ry && hx <= hy) ? px : py;   // the flatter (or lower) side, as below
                add(sacc, w, nb.mean[sd], Math.min(te.relief_level * nb.mean[sd], nb.level[sd]), te.relief_gain,
                        te.relief_cap > 0 ? 1 / te.relief_cap : 0, te.relief_flatten, nb.base[sd]);
                sacc[7] += w * nb.base[sd];
            }
            if (inStrip) System.arraycopy(sacc, 0, acc, 0, 7);
        }
        if (acc[0] <= 0) for (int k = 1; k < nb.n; k++) {
            CellLayout.Entry ne = CellLayout.entry(nb.biome[k]);
            double e = nb.edge[k];
            double ln = nb.level[k], hN = ln + nb.base[k], rawN = ne.relief_level * nb.mean[k] + nb.base[k];
            int rn = rank(ne);
            int tr = layout.transitionBetween(nb.biome[0], nb.biome[k]);
            if (tr >= 0) {
                CellLayout.Entry te = CellLayout.entry(tr);
                // the strip is a flat belt low on its flatter (or lower) side: the strip family's share of that side's
                // mean relief over that side's mean base, so strip segments between different cell pairs meet at
                // nearly the same height; the cells on both sides ramp from it over ramps sized for their families
                boolean useOwn = orank < rn || (orank == rn && rawOwn <= rawN);   // raw heights: the same from both sides
                pm[m] = useOwn ? nb.mean[0] : nb.mean[k];
                pb[m] = useOwn ? nb.base[0] : nb.base[k];
                // never above that side's effective level: the strip is part of that side's plain (a strip at the raw
                // level stood 40 blocks above a clamped Namib cell and left the slope between them in Namib)
                pl[m] = Math.min(te.relief_level * pm[m], useOwn ? lOwn : ln);
                pf[m] = te.relief_flatten;
                pg[m] = te.relief_gain; pi[m] = te.relief_cap > 0 ? 1 / te.relief_cap : 0;
                if (sacc[0] > 0) {
                    // the blended segments, with this pair's own values at a tiny weight (where every q is large)
                    double w0 = 1e-4, tw = sacc[0] + w0;
                    pm[m] = (sacc[1] + w0 * pm[m]) / tw; pl[m] = (sacc[2] + w0 * pl[m]) / tw;
                    pg[m] = (sacc[3] + w0 * pg[m]) / tw; pi[m] = (sacc[4] + w0 * pi[m]) / tw;
                    pf[m] = (sacc[5] + w0 * pf[m]) / tw; pb[m] = (sacc[7] + w0 * pb[m]) / tw;
                }
                ss[m] = smoothstep(0, ramp(orank, hOwn - pl[m] - pb[m]), e - half);
                isRamp[m] = true;
            } else {
                if (rn > orank || inStrip) continue;
                // q, not the bisector distance: the same from both sides of a border between two other cells
                double q = nb.q[k];
                if (rn < orank) { ss[m] = smoothstep(0, ramp(orank, hOwn - hN), q); isRamp[m] = true; }
                else {
                    // equal families meet half way, over a ramp scaled to their height difference
                    double L = Math.max(blend, 0.5 * ramp(orank, hOwn - hN));
                    double t = Math.max(0, Math.min(1, 1 - q / L));
                    ws[m] = t * t * (3 - 2 * t); ss[m] = 1; isRamp[m] = false;
                }
                pm[m] = nb.mean[k]; pl[m] = ln; pb[m] = nb.base[k]; pf[m] = ne.relief_flatten;
                pg[m] = ne.relief_gain; pi[m] = ne.relief_cap > 0 ? 1 / ne.relief_cap : 0;
            }
            if (isRamp[m] && ss[m] >= 1) continue;   // beyond its ramp: no weight, no damping
            m++;
        }
        double ownW = 1;
        for (int k = 0; k < m; k++) if (isRamp[k]) ownW *= ss[k];
        if (acc[0] <= 0) {
        for (int k = 0; k < m; k++) {
            double w;
            if (isRamp[k]) {
                w = 1 - ss[k];
                for (int j = 0; j < m; j++) if (j != k && isRamp[j]) w *= ss[j];
            } else w = ws[k] * ownW;
            add(acc, w, pm[k], pl[k], pg[k], pi[k], pf[k], pb[k]);
        }
        if (acc[0] + ownW <= 1e-9) {
            // at a point where two ramps both start (a corner): plain ramp weights
            for (int k = 0; k < m; k++) add(acc, isRamp[k] ? 1 - ss[k] : 0, pm[k], pl[k], pg[k], pi[k], pf[k], pb[k]);
        }
        add(acc, ownW, nb.mean[0], lOwn, oe.relief_gain, oe.relief_cap > 0 ? 1 / oe.relief_cap : 0, oe.relief_flatten, nb.base[0]);
        }
        double sw = acc[0];
        if (DBG) {
            long[] cij = layout.cellAt(0, x, z);
            EFF.get(seed).remove(key(cij[0], cij[1]));
            System.out.printf("ENVDBG cell %d,%d biome %d site %s recomputed %.1f%n", cij[0], cij[1], cij[2],
                    java.util.Arrays.toString(layout.landSite(cij[0], cij[1])), effLevel(seed, layout, means, clean, rp, cij[0], cij[1]));
            System.out.printf("ENVDBG own %s rank %d mean %.1f base %.1f level %.1f ownW %.3f inStrip %b h %.1f b %.1f%n",
                    oe.id, orank, nb.mean[0], nb.base[0], lOwn, ownW, inStrip, 0.0, 0.0);
            for (int k = 1; k < nb.n; k++) System.out.printf("ENVDBG   nb %s edge %.0f q %.0f mean %.1f base %.1f level %.1f%n",
                    CellLayout.entry(nb.biome[k]).id, nb.edge[k], nb.q[k], nb.mean[k], nb.base[k], nb.level[k]);
            for (int k = 0; k < m; k++) System.out.printf("ENVDBG   used ramp %b s %.3f w %.3f mean %.1f level %.1f base %.1f%n",
                    isRamp[k], ss[k], ws[k], pm[k], pl[k], pb[k]);
        }
        if (sw <= 0) return false;
        out[0] = acc[1] / sw; out[1] = acc[2] / sw; out[2] = acc[3] / sw; out[3] = acc[4] / sw; out[4] = acc[5] / sw; out[5] = acc[6] / sw;
        return true;
    }

    /** Weight of a cell in the strip segments it borders: 1 at its own cell (q 0), 0 from q = 6 half widths. */
    static double stripWeight(double q, double half) { return 1 - smoothstep(0, 6 * half, q); }

    private static final ThreadLocal<double[]> SACC = ThreadLocal.withInitial(() -> new double[8]);

    private static final ThreadLocal<double[]> ACC5 = ThreadLocal.withInitial(() -> new double[7]);

    /** Accumulates weight w of {mean relief, level, gain, 1/cap, flatten share, flatten share x mean base}. */
    private static void add(double[] a, double w, double m, double l, double g, double i, double f, double b) {
        if (w <= 0) return;
        a[0] += w; a[1] += w * m; a[2] += w * l; a[3] += w * g; a[4] += w * i; a[5] += w * f; a[6] += w * f * b;
    }

    /**
     * Cache key of land cell (i, j): exact (i * G ^ j collided for nearby cells, e.g. (-1, 0) and (1, -2), so cells
     * took another cell's mean relief and level).
     */
    static long key(long i, long j) { return com.realterra.worldgen.density.archetype.Cells.mix((i << 32) ^ (j & 0xFFFFFFFFL)); }

    /** Effective level per land cell, per seed (see effLevel). */
    private static final Map<Long, Map<Long, Double>> EFF = new ConcurrentHashMap<>();

    /** {mean relief, mean base} of a land cell at its seven classify probes (cached per seed). */
    private static double[] mean(Map<Long, double[]> means, DensityFunction[] clean, double rp, long i, long j, double sx, double sz) {
        return means.computeIfAbsent(key(i, j), k -> meanRelief(clean, sx, sz, rp));
    }

    /** Most a family's height may stand above a flatter or lower neighbour: what its longest ramp can climb. */
    static double levelStep(int rank) {
        double g = RAMP_GRADIENT[Math.min(rank, 3)];
        return g <= 0 ? Double.POSITIVE_INFINITY : g * MAX_RAMP / 1.5;
    }

    /**
     * The level (relative to the base) of a land cell: its family's share of its mean relief, but its height (level +
     * mean base) at most levelStep(rank) above the effective height of every neighbour of a lower family, of the same
     * family standing lower, or of a transition strip between them (at the strip's height). So no ramp has to climb
     * more than its family allows, whichever cells meet. Per cell, cached; the recursion only goes to lower (rank,
     * height), so it ends.
     */
    double effLevel(long seed, CellLayout layout, Map<Long, double[]> means, DensityFunction[] clean, double rp, long i, long j) {
        Map<Long, Double> eff = EFF.computeIfAbsent(seed, s -> new ConcurrentHashMap<>());
        long key = key(i, j);
        Double c = eff.get(key);
        if (c != null) return c;
        double[] site = layout.landSite(i, j);
        int bi = (int) site[0];
        if (bi < 0) return 0;
        CellLayout.Entry e = CellLayout.entry(bi);
        int r = rank(e);
        double[] own = mean(means, clean, rp, i, j, site[1], site[2]);
        double rawH = e.relief_level * own[0] + own[1];
        double[] lim = {rawH};
        if (r < 3) {
            double step = levelStep(r);
            layout.landNeighbours(i, j, (a, b, ux, uz, bn, ed, sep) -> {
                if (bn < 0) return;
                CellLayout.Entry ne = CellLayout.entry(bn);
                int rn = rank(ne);
                double[] nm = mean(means, clean, rp, a, b, ux, uz);
                double nRawH = ne.relief_level * nm[0] + nm[1];
                int tr = layout.transitionBetween(bi, bn);
                if (tr >= 0) {
                    boolean useOwn = r < rn || (r == rn && rawH <= nRawH);
                    double[] side = useOwn ? own : nm;
                    double sh = CellLayout.entry(tr).relief_level * side[0] + side[1];
                    if (!useOwn) sh = Math.min(sh, effLevel(seed, layout, means, clean, rp, a, b) + nm[1]);
                    lim[0] = Math.min(lim[0], sh + step);
                } else if (rn < r || (rn == r && nRawH < rawH)) {
                    lim[0] = Math.min(lim[0], effLevel(seed, layout, means, clean, rp, a, b) + nm[1] + step);
                }
            });
        }
        double v = Math.min(rawH, lim[0]) - own[1];
        if (DBG) System.out.printf("ENVDBG   eff %d,%d %s rank %d mean %.1f base %.1f rawH %.1f lim %.1f -> %.1f%n", i, j, e.id, r, own[0], own[1], rawH, lim[0], v);
        eff.put(key, v);   // a pure function of the seed and the cell: any thread computes the same value
        return v;
    }

    /** Longest foothill ramp (blocks): about half a cell. */
    static final double MAX_RAMP = 1100;
    /** Steepest mean gradient a ramp may have inside a family (flat, rolling, hilly; mountain: none). */
    private static final double[] RAMP_GRADIENT = {0.02, 0.05, 0.15, 0};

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
    private static double[] meanRelief(DensityFunction[] f, double sx, double sz, double rp) {
        double sum = 0, sb = 0;
        for (int k = 0; k < 7; k++) {
            double ang = k * Math.PI / 3;
            int x = (int) Math.floor(k == 6 ? sx : sx + rp * Math.cos(ang)), z = (int) Math.floor(k == 6 ? sz : sz + rp * Math.sin(ang));
            var p = new SinglePointContext(x, 0, z);
            double bb = f[1].compute(p);
            sum += f[0].compute(p) - bb;
            // a probe at sea counts as a plain just above the sea: a coastal cell's flattened base must not sink
            // its land (the coastline itself stays where the base crosses the sea level, where inland is about 0)
            sb += Math.max(bb, com.realterra.worldgen.TerrainConstants.SEA_LEVEL + 2);
        }
        return new double[]{sum / 7, sb / 7};
    }

    @Override public void fillArray(double[] ds, ContextProvider p) { p.fillAllDirectly(ds, this); }
    @Override public DensityFunction mapAll(Visitor v) {
        return v.apply(new ReliefEnvelope(v.visitNoise(noise), cells.mapAll(v), input.mapAll(v), raw.mapAll(v), base.mapAll(v), inland.mapAll(v), blend));
    }
    @Override public double minValue() { return input.minValue(); }
    @Override public double maxValue() { return input.maxValue(); }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
