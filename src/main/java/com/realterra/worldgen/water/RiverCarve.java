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
 * plain base height (cell layout and canyon floors).
 */
public record RiverCarve(DensityFunction.NoiseHolder noise, DensityFunction input, DensityFunction base) implements DensityFunction {

    public static final MapCodec<RiverCarve> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.NoiseHolder.CODEC.fieldOf("noise").forGetter(RiverCarve::noise),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("input").forGetter(RiverCarve::input),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("base").forGetter(RiverCarve::base)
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
        n = RiverNetwork.of(seed, input, base, CellLayout.of(seed, base));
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
        if (r.dist < REACH && !Double.isNaN(r.level)) out = Math.min(out, river(h, r, ctx.blockX(), ctx.blockZ()));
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

    static double lake(double h, RiverNetwork.Hit r, boolean inflow) {
        double ll = r.lakeLevel, rr = r.lakeR;
        if (rr < 1) {
            double depth = 2 + 6 * (1 - rr * rr);
            return Math.min(h, ll - 1 - depth * (1 - rr) * (1 + rr) * 0.5);
        }
        // closed rim just outside the outline, then the shore rises gently into the land
        double rim = ll + 0.5 + (rr - 1) * 30 * 0.25;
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
    @Override public DensityFunction mapAll(Visitor v) { return v.apply(new RiverCarve(v.visitNoise(noise), input.mapAll(v), base.mapAll(v))); }
    @Override public double minValue() { return input.minValue() - 16; }
    @Override public double maxValue() { return input.maxValue() + 2; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
