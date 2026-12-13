package com.realterra.worldgen.water;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.worldgen.biome.CellLayout;
import com.realterra.worldgen.density.BiomeCells;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * {@code realterra:river_carve}: shapes the terrain around the rivers and lakes of {@link RiverNetwork}.
 * <ul>
 * <li>channel: a bed 2-6 blocks under the water, shallower on the inside of bends (point bars), deeper outside;
 * braided rivers get gravel bars rising out of the water;</li>
 * <li>banks: the first blocks beside the channel are held at least one block over the water, so it never spills;</li>
 * <li>valley: beyond the banks the land rises at the style's valley slope (gentle valleys; stepped canyon walls with
 * benches at fixed heights in canyon biomes, steep walls in gorges), and is never raised;</li>
 * <li>lakes: a bowl under a flat surface with a closed rim one block over it.</li>
 * </ul>
 * 2D; cache in JSON. {@code input} is the landform-shaped terrain (also the network's routing height), {@code base} the
 * base height the cell layout reads, {@code floor} the land before the landforms rose (canyon floors).
 */
public record RiverCarve(DensityFunction.NoiseHolder noise, DensityFunction input, DensityFunction base, DensityFunction floor) implements DensityFunction {

    public static final MapCodec<RiverCarve> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.NoiseHolder.CODEC.fieldOf("noise").forGetter(RiverCarve::noise),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("input").forGetter(RiverCarve::input),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("base").forGetter(RiverCarve::base),
            // G4: the land before the landforms rose (after the relief envelope): canyon rivers cut down to it
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("floor").forGetter(RiverCarve::floor)
    ).apply(i, RiverCarve::new));
    public static final KeyDispatchDataCodec<RiverCarve> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    /** Valley influence: full to FULL blocks from the channel, fading out by REACH. */
    static final double FULL = 120, REACH = 170;

    private static final java.util.Map<Object, RiverNetwork> BY_NOISE = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    public RiverNetwork network() {
        Object key = noise.noise();
        if (key == null) return null;
        RiverNetwork n = BY_NOISE.get(key);
        if (n != null) return n;
        long seed = BiomeCells.seed(noise);
        n = RiverNetwork.of(seed, input, base, floor, CellLayout.of(seed, base));
        BY_NOISE.put(key, n);
        return n;
    }

    @Override
    public double compute(FunctionContext ctx) {
        double h = input.compute(ctx);
        RiverNetwork net = network();
        if (net == null) return h;
        RiverNetwork.Hit r = net.query(ctx.blockX(), ctx.blockZ());
        double out = h;
        if (r.dist < REACH && !Double.isNaN(r.level)) {
            out = Math.min(out, river(h, r, ctx.blockX(), ctx.blockZ()));
            if (r.kind == RiverNetwork.CANYON && r.dist < FULL) out = buttes(net, h, out, ctx.blockX(), ctx.blockZ());
        }
        if (r.lakeR < 2.5) out = lake(out, r, r.dist < r.half && r.level >= r.lakeLevel);
        return out;
    }

    /** Terrain at a column near a river (never above h except on the bank strip that holds the water in). */
    static double river(double h, RiverNetwork.Hit r, int x, int z) {
        // lv: the water surface plane (top water block lv - 1), as sea level 63 has its top water block at 62
        double lv = Math.floor(r.level), hw = r.half, d = r.dist;
        RiverNetwork.Style st = RiverNetwork.style(r.biome);
        double depth = Math.max(2, Math.min(6, 1.4 + hw / 6)) * st.depth;
        if (r.kind == RiverNetwork.BRAIDED) depth = Math.min(depth, 2.5);
        double target;
        if (d < hw) {
            double u = d / hw;
            boolean inside = r.side * r.bend > 0;
            // point bar on the inside of a bend: shallow sloping bed; cut bank outside: deep to the edge
            double prof = inside ? (1 - u) * (1 - u) * 0.9 + 0.1 * (1 - u * u) : 1 - Math.pow(u, 4);
            target = lv - 1 - depth * prof;
            if (r.kind == RiverNetwork.BRAIDED) {
                // gravel bars: low islands rising 1 block over the water inside the wide bed
                double n = bars(x, z);
                if (n > 0.35 && u < 0.85) target = lv + 0.3;
            }
            return target;
        }
        double e = d - hw;
        double bankW = 2 + hw * 0.25;
        double valley = switch (r.kind) {
            case RiverNetwork.CANYON -> canyonWall(lv, e, bankW);
            case RiverNetwork.GORGE -> lv + 0.5 + (e < bankW ? e * 0.2 : bankW * 0.2 + (e - bankW) * 2.6);
            default -> lv + 0.5 + (e < bankW ? e * 0.18 : bankW * 0.18 + (e - bankW) * r.valleySlope);
        };
        double carved = Math.min(h, valley);
        // the bank holds the water in: at least one block over it right beside the channel
        if (e < 3) carved = Math.max(carved, lv + 0.5);
        // fade the valley out far from the river, so it ends in the land's own slope
        if (d > FULL) {
            double t = (d - FULL) / (REACH - FULL);
            t = t * t * (3 - 2 * t);
            carved = carved + (h - carved) * t;
        }
        return carved;
    }

    /** Canyon walls: an average slope of about 1.2, as cliffs between benches whose heights are fixed per world Y. */
    static double canyonWall(double lv, double e, double bankW) {
        if (e < bankW + 4) return lv + 0.5 + e * 0.15;
        double f = (e - bankW - 4) * 1.25;
        double step = 14;
        double y = lv + 0.5 + (bankW + 4) * 0.15 + f;
        // quantise by absolute height: cliffs over the last 30% of each 14-block band, benches over the rest
        double k = Math.floor(y / step), frac = y / step - k;
        double s = smooth((frac - 0.62) / 0.38);
        return k * step + step * s;
    }

    // ---------------------------------------------------------------- B12: buttes and temples inside the canyon
    /** Butte sites: one candidate per BUTTE_CELL square (jittered), kept when it fits inside the canyon. */
    static final double BUTTE_CELL = 96;
    /** Average outward slope of butte sides (cliff bands and talus benches, quantised like the canyon walls). */
    static final double BUTTE_SLOPE = 2.6;

    /**
     * Colorado (canyon rivers): buttes and temples stand inside the carved canyon, in an amphitheatre cut down to the
     * canyon wall level at their foot, so they stand free of the rim with their own stepped walls. The butte top is a
     * flat cap one or more 14-block bands under the rim; its sides use the same absolute bands as the canyon walls, so
     * the beds run through butte and wall alike. A butte never reaches the river or its banks.
     */
    double buttes(RiverNetwork net, double h, double out, int x, int z) {
        long seed = BiomeCells.seed(noise) ^ 0x5EEDB077EL;
        long gx = (long) Math.floor(x / BUTTE_CELL), gz = (long) Math.floor(z / BUTTE_CELL);
        double ground = out, stand = Double.NEGATIVE_INFINITY;
        for (long a = gx - 1; a <= gx + 1; a++) for (long b = gz - 1; b <= gz + 1; b++) {
            double[] bt = butte(net, seed, a, b);
            if (bt == null) continue;
            // bt: centre x, z, radius, cap, basin, wobble phases 2..4
            double dx = x + 0.5 - bt[0], dz = z + 0.5 - bt[1], rr = Math.sqrt(dx * dx + dz * dz);
            if (rr > MAX_EXTENT) continue;
            double ang = Math.atan2(dz, dx), w = 0;
            for (int k = 2; k <= 4; k++) w += Math.sin(k * ang + bt[3 + k]) * (0.18 / (k - 1));
            double rw = bt[2] * (1 + w), top = bt[3], basin = bt[4];
            double foot = rw + (top - basin) / BUTTE_SLOPE;
            // amphitheatre: down to the basin out to the foot, then stepped walls back up into the surroundings
            ground = Math.min(ground, bands(basin + Math.max(0, rr - foot) * BOWL_SLOPE));
            stand = Math.max(stand, rr <= rw ? top : Math.min(top, bands(top - (rr - rw) * BUTTE_SLOPE)));
        }
        return Math.min(h, Math.max(ground, stand));
    }

    static final double MAX_EXTENT = 80, BOWL_SLOPE = 2.4;
    private static final java.util.Map<Long, double[]> BUTTES = new java.util.concurrent.ConcurrentHashMap<>();
    private static final double[] NO_BUTTE = new double[0];

    /** Butte of cell (a, b), or null: placed only where it fits inside a canyon, clear of the river and the rim. */
    private double[] butte(RiverNetwork net, long seed, long a, long b) {
        long key = com.realterra.worldgen.density.archetype.Cells.hash(seed, a, b);   // per world (seed) and cell
        double[] v = BUTTES.get(key);
        if (v == null) {
            v = computeButte(net, seed, a, b);
            if (BUTTES.size() > 65536) BUTTES.clear();
            BUTTES.put(key, v);
        }
        return v.length == 0 ? null : v;
    }

    /** Diagnostics: butte candidates by outcome (0 chance, 1 not canyon, 2 no room, 3 too low, 4 too wide, 5 placed). */
    public static final java.util.concurrent.atomic.AtomicLongArray BUTTE_STATS = new java.util.concurrent.atomic.AtomicLongArray(6);
    public static final java.util.Queue<String> BUTTE_PLACED = new java.util.concurrent.ConcurrentLinkedQueue<>();

    private double[] computeButte(RiverNetwork net, long seed, long a, long b) {
        double[] v = computeButte0(net, seed, a, b);
        if (v.length > 0 && BUTTE_PLACED.size() < 40)
            BUTTE_PLACED.add(String.format("%d,%d r%.0f top %.0f basin %.0f", (int) v[0], (int) v[1], v[2], v[3], v[4]));
        return v;
    }

    private double[] computeButte0(RiverNetwork net, long seed, long a, long b) {
        if (com.realterra.worldgen.density.archetype.Cells.rand(seed, a, b, 5) > 0.8) { BUTTE_STATS.incrementAndGet(0); return NO_BUTTE; }
        double px = (a + 0.5 + (com.realterra.worldgen.density.archetype.Cells.rand(seed, a, b, 0) - 0.5) * 0.8) * BUTTE_CELL;
        double pz = (b + 0.5 + (com.realterra.worldgen.density.archetype.Cells.rand(seed, a, b, 1) - 0.5) * 0.8) * BUTTE_CELL;
        RiverNetwork.Hit c = net.query((int) Math.floor(px), (int) Math.floor(pz));
        if (c.kind != RiverNetwork.CANYON || Double.isNaN(c.level) || c.lakeR < 1.5 || c.dist >= FULL) { BUTTE_STATS.incrementAndGet(1); return NO_BUTTE; }
        double lv = Math.floor(c.level), bankW = 2 + c.half * 0.25, ec = c.dist - c.half;
        double rad = 9 + 14 * com.realterra.worldgen.density.archetype.Cells.rand(seed, a, b, 6);
        double room = ec - bankW - 6;                       // free distance between the river bank and the centre
        if (room < rad * 1.3 + 16 || ec + rad > FULL - 20) { BUTTE_STATS.incrementAndGet(2); return NO_BUTTE; }
        double rim = input.compute(new DensityFunction.SinglePointContext((int) px, 0, (int) pz));
        double reach = Math.min(room, rad * 1.3 + 40);      // centre to the basin edge on the river side
        double basin = canyonWall(lv, Math.max(bankW + 4, ec - reach), bankW);
        double top = rim - 14 * (1 + Math.floor(3 * com.realterra.worldgen.density.archetype.Cells.rand(seed, a, b, 7)));
        top = Math.min(top, basin + (reach - rad * 1.3) * BUTTE_SLOPE);
        top = 14 * Math.floor(top / 14) + 13.5;             // caps sit on a resistant bed (top of a band)
        if (top < basin + 28) { BUTTE_STATS.incrementAndGet(3); return NO_BUTTE; }
        // the amphitheatre must close within MAX_EXTENT, or a neighbouring cell boundary would show
        double foot = rad * 1.3 + (top - basin) / BUTTE_SLOPE;
        if (foot + (rim - basin) / BOWL_SLOPE > MAX_EXTENT) { BUTTE_STATS.incrementAndGet(4); return NO_BUTTE; }
        BUTTE_STATS.incrementAndGet(5);
        return new double[]{px, pz, rad, top, basin,
                com.realterra.worldgen.density.archetype.Cells.rand(seed, a, b, 12) * 6.283,
                com.realterra.worldgen.density.archetype.Cells.rand(seed, a, b, 13) * 6.283,
                com.realterra.worldgen.density.archetype.Cells.rand(seed, a, b, 14) * 6.283};
    }

    /** Absolute 14-block bands as on the canyon walls: cliff over the last 38% of each band, bench below. */
    static double bands(double y) {
        double step = 14, k = Math.floor(y / step), frac = y / step - k;
        return k * step + step * smooth((frac - 0.62) / 0.38);
    }

    static double lake(double h, RiverNetwork.Hit r, boolean inflow) {
        double ll = r.lakeLevel, rr = r.lakeR;
        if (rr < 1) {
            double depth = 2 + 6 * (1 - rr * rr);
            return Math.min(h, ll - 1 - depth * (1 - rr) * (1 + rr) * 0.5);
        }
        // closed rim just outside the outline, then the shore rises into the land within about a third of the lake's
        // radius (G4: a gentle cone out to 2.5 radii cut round pits into the landscape around every lake)
        double rim = ll + 0.5 + (rr - 1) * 40;
        if (rr < 1.12 && !inflow) return Math.max(Math.min(h, rim), ll + 0.5);
        return Math.min(h, rim);
    }

    static double bars(int x, int z) {
        double a = Math.sin(x * 0.11 + Math.sin(z * 0.07) * 2.1) * Math.cos(z * 0.13 + Math.sin(x * 0.05) * 1.7);
        return a;
    }

    static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    @Override public void fillArray(double[] ds, ContextProvider p) { p.fillAllDirectly(ds, this); }
    @Override public DensityFunction mapAll(Visitor v) { return v.apply(new RiverCarve(v.visitNoise(noise), input.mapAll(v), base.mapAll(v), floor.mapAll(v))); }
    @Override public double minValue() { return input.minValue() - 16; }
    @Override public double maxValue() { return input.maxValue() + 2; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
