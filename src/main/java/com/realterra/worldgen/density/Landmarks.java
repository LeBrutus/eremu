package com.realterra.worldgen.density;

import com.google.gson.Gson;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.worldgen.TerrainConstants;
import com.realterra.worldgen.biome.CellLayout;
import com.realterra.worldgen.density.archetype.Cells;
import com.realterra.worldgen.water.RiverNetwork;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code realterra:landmarks} (B13, Part B section 3): terrain landmarks added to the height, about one per million
 * blocks of eligible biome (spec A10). Definitions in realterra_landmarks.json (tools/landmarks.py). One candidate per
 * grid square at a jittered point; it becomes the landmark of the biome there when the biome reaches far enough around
 * it and no river passes nearby. 2D; cache in JSON. {@code input}: the terrain so far; {@code base}: the plain base
 * height (for the cell layout).
 */
public record Landmarks(DensityFunction.NoiseHolder noise, DensityFunction input, DensityFunction base) implements DensityFunction {

    public static final MapCodec<Landmarks> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.NoiseHolder.CODEC.fieldOf("noise").forGetter(Landmarks::noise),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("input").forGetter(Landmarks::input),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("base").forGetter(Landmarks::base)
    ).apply(i, Landmarks::new));
    public static final KeyDispatchDataCodec<Landmarks> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    // ---------------------------------------------------------------- configuration
    public static final class Def {
        public String biome, shape;
        public double radius = 50, height = 60, sea, step, ridge, saddle = 0.35, rock, thick = 8, width = 12;
        transient int biomeIndex;
    }

    public static final class Config {
        public double grid = 1000, margin = 40;
        public List<Def> landmarks = new ArrayList<>();
    }

    public static final Config CONFIG = load();
    /** Landmark definitions per cell-layout biome index (null: none). */
    private static final Def[][] BY_BIOME = new Def[CellLayout.CONFIG.biomes.size()][];

    static {
        Map<Integer, List<Def>> m = new java.util.HashMap<>();
        for (Def d : CONFIG.landmarks) {
            d.biomeIndex = CellLayout.index(d.biome);
            if (d.biomeIndex < 0) throw new IllegalArgumentException("landmarks: " + d.biome + " is not in realterra_cells.json");
            m.computeIfAbsent(d.biomeIndex, k -> new ArrayList<>()).add(d);
        }
        m.forEach((k, v) -> BY_BIOME[k] = v.toArray(new Def[0]));
    }

    private static Config load() {
        try (var in = Landmarks.class.getResourceAsStream("/realterra_landmarks.json")) {
            return in == null ? new Config() : new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Config.class);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---------------------------------------------------------------- placement
    /** A placed landmark: definition, centre, ground level at the centre, per-site random values. */
    public record Site(Def def, double x, double z, double ground, double r1, double r2, double r3) {}

    private static final Site NONE = new Site(null, 0, 0, 0, 0, 0, 0);
    private static final Map<Long, Site> SITES = new ConcurrentHashMap<>();
    /** Diagnostics: candidates by outcome (0 no landmark biome, 1 too near the biome edge, 2 river, 3 dry/wet ground, 4 placed). */
    public static final java.util.concurrent.atomic.AtomicLongArray STATS = new java.util.concurrent.atomic.AtomicLongArray(5);
    public static final java.util.Queue<String> PLACED = new java.util.concurrent.ConcurrentLinkedQueue<>();

    long seed() { return BiomeCells.seed(noise) ^ 0x1A4D3A2C5L; }

    /** The landmark of grid square (a, b), or null. */
    public Site site(long a, long b) {
        long seed = seed();
        long key = Cells.hash(seed, a, b);
        Site s = SITES.get(key);
        if (s == null) {
            s = place(seed, a, b);
            if (SITES.size() > 100_000) SITES.clear();
            SITES.put(key, s);
            if (s != NONE && PLACED.size() < 200) PLACED.add(String.format("%s %s at %d,%d ground %.0f", s.def.biome.substring(10), s.def.shape, (int) s.x, (int) s.z, s.ground));
        }
        return s == NONE ? null : s;
    }

    private Site place(long seed, long a, long b) {
        double g = CONFIG.grid;
        double px = (a + 0.5 + (Cells.rand(seed, a, b, 0) - 0.5) * 0.7) * g, pz = (b + 0.5 + (Cells.rand(seed, a, b, 1) - 0.5) * 0.7) * g;
        CellLayout layout = CellLayout.of(BiomeCells.seed(noise), base);
        double bh = base.compute(new SinglePointContext((int) px, 0, (int) pz));
        CellLayout.Hit hit = layout.biome(px, pz, bh, 0, new CellLayout.Hit());
        Def[] defs = hit.biome < 0 ? null : BY_BIOME[hit.biome];
        if (defs == null) { STATS.incrementAndGet(0); return NONE; }
        Def d = defs[(int) (Cells.rand(seed, a, b, 2) * defs.length)];
        // the biome must reach around the landmark (all 8 directions at radius + margin)
        double need = d.radius + CONFIG.margin;
        for (int k = 0; k < 8; k++) {
            double ang = k * Math.PI / 4, qx = px + need * Math.cos(ang), qz = pz + need * Math.sin(ang);
            double qh = base.compute(new SinglePointContext((int) qx, 0, (int) qz));
            if (layout.biome(qx, qz, qh, 0, new CellLayout.Hit()).biome != hit.biome) { STATS.incrementAndGet(1); return NONE; }
        }
        double ground = input.compute(new SinglePointContext((int) px, 0, (int) pz));
        double sea = TerrainConstants.SEA_LEVEL;
        if (d.sea <= 0 ? ground < sea + 1 : ground > sea - 4) { STATS.incrementAndGet(3); return NONE; }
        if ("arch".equals(d.shape) || "sea_arch".equals(d.shape)) {     // B16: an arch stands on level ground (or sea floor)
            for (int k = 0; k < 8; k++) {
                double ang = k * Math.PI / 4;
                double gk = input.compute(new SinglePointContext((int) (px + d.radius * Math.cos(ang)), 0, (int) (pz + d.radius * Math.sin(ang))));
                if (Math.abs(gk - ground) > Math.max(6, d.height * 0.25)) { STATS.incrementAndGet(3); return NONE; }
            }
        }
        RiverNetwork net = RiverNetwork.bySeed(BiomeCells.seed(noise));
        if (net != null) {
            for (int k = 0; k < 9; k++) {
                double ang = k * Math.PI / 4, rr = k == 8 ? 0 : d.radius;
                var q = net.query((int) (px + rr * Math.cos(ang)), (int) (pz + rr * Math.sin(ang)));
                if (q.dist < q.half + 24 || q.lakeR < 1.3) { STATS.incrementAndGet(2); return NONE; }
            }
            if (LandmarkSolids.is3d(d.shape)) {                          // B16: the whole footprint (bridge pillar feet)
                double rr = LandmarkSolids.extent(d) + d.width;
                for (int k = 0; k < 16; k++) {
                    double ang = k * Math.PI / 8;
                    var q = net.query((int) (px + rr * Math.cos(ang)), (int) (pz + rr * Math.sin(ang)));
                    if (q.dist < q.half + 12 || q.lakeR < 1.3) { STATS.incrementAndGet(2); return NONE; }
                }
            }
        }
        STATS.incrementAndGet(4);
        return new Site(d, px, pz, ground, Cells.rand(seed, a, b, 3), Cells.rand(seed, a, b, 4), Cells.rand(seed, a, b, 5));
    }

    // ---------------------------------------------------------------- shapes
    @Override
    public double compute(FunctionContext ctx) {
        double h = input.compute(ctx);
        if (CONFIG.landmarks.isEmpty() || noise.noise() == null) return h;
        int x = ctx.blockX(), z = ctx.blockZ();
        double g = CONFIG.grid;
        long ga = (long) Math.floor(x / g), gb = (long) Math.floor(z / g);
        double out = h;
        for (long a = ga - 1; a <= ga + 1; a++) for (long b = gb - 1; b <= gb + 1; b++) {
            // a site lies within 0.35 * grid of its square's centre; skip squares too far for any landmark
            double cx = (a + 0.5) * g, cz = (b + 0.5) * g;
            if (Math.abs(x - cx) > g * 0.85 || Math.abs(z - cz) > g * 0.85) continue;
            Site s = site(a, b);
            if (s == null) continue;
            double dx = x + 0.5 - s.x, dz = z + 0.5 - s.z;
            if (dx * dx + dz * dz > sq(s.def.radius * 1.6 + 10)) continue;
            out = Math.max(out, shape(s, dx, dz, h));
        }
        return out;
    }

    static double sq(double v) { return v * v; }

    /** Height a rock landmark (def.rock) rises over the terrain at (x, z); 0 elsewhere (surface rule landmark_rock). */
    public double rockRise(int x, int z) {
        if (CONFIG.landmarks.isEmpty() || noise.noise() == null) return 0;
        double g = CONFIG.grid, h = Double.NaN, best = 0;
        long ga = (long) Math.floor(x / g), gb = (long) Math.floor(z / g);
        for (long a = ga - 1; a <= ga + 1; a++) for (long b = gb - 1; b <= gb + 1; b++) {
            double cx = (a + 0.5) * g, cz = (b + 0.5) * g;
            if (Math.abs(x - cx) > g * 0.85 || Math.abs(z - cz) > g * 0.85) continue;
            Site s = site(a, b);
            if (s == null || s.def.rock <= 0) continue;
            double dx = x + 0.5 - s.x, dz = z + 0.5 - s.z;
            if (LandmarkSolids.is3d(s.def.shape)) {                    // B16: bare rock on and under an arch or bridge
                double ext = LandmarkSolids.extent(s.def);
                if (dx * dx + dz * dz <= ext * ext) {
                    double ca = Math.cos(s.r3 * Math.PI), sa = Math.sin(s.r3 * Math.PI);
                    double u = dx * ca + dz * sa, v = -dx * sa + dz * ca;
                    if (Math.abs(u) <= s.def.radius + s.def.width && Math.abs(v) <= s.def.width) best = Math.max(best, s.def.height);
                }
            }
            if (dx * dx + dz * dz > sq(s.def.radius * 1.6 + 10)) continue;
            if (h != h) h = input.compute(new SinglePointContext(x, 0, z));
            best = Math.max(best, shape(s, dx, dz, h) - h);
        }
        return best;
    }

    /** Absolute height of the landmark at offset (dx, dz) from its centre, or -inf outside it. */
    static double shape(Site s, double dx, double dz, double h) {
        Def d = s.def;
        double R = d.radius, H = d.height, base = d.sea > 0 ? Math.min(s.ground, h) : s.ground;
        double r = Math.sqrt(dx * dx + dz * dz), ang = Math.atan2(dz, dx);
        double wob = 1 + 0.12 * Math.sin(3 * ang + s.r1 * 6.283) + 0.07 * Math.sin(5 * ang + s.r2 * 6.283);
        double top = d.sea > 0 ? Math.max(base, TerrainConstants.SEA_LEVEL - 1) + H : base + H;
        switch (d.shape) {
            case "mesa": {
                double rr = r / (R * wob);
                if (rr <= 1) return top;
                double drop = (rr - 1) * R * 3.5;                       // sheer sides, about 3.5 blocks down per block out
                double y = top - drop;
                double step = d.step > 0 ? d.step : 10;                // stepped bands: cliff then a narrow ledge
                double k = Math.floor(y / step), f = y / step - k;
                y = k * step + step * smooth((f - 0.55) / 0.45);
                return y < h ? Double.NEGATIVE_INFINITY : y;
            }
            case "dome": {
                double rr = r / (R * wob);
                if (rr >= 1) return Double.NEGATIVE_INFINITY;
                return base + (top - base) * Math.pow(1 - rr * rr, 0.75); // rounded top, steepening towards the foot
            }
            case "spire": {
                // G3: ribs and gullies (7, 11 and 17 lobes) and a tilted summit, so a lone spire (the Antarctic
                // nunatak) reads as rock rather than as a smooth turned cylinder
                double ribs = wob + 0.07 * Math.sin(7 * ang + s.r1 * 18.85) + 0.045 * Math.sin(11 * ang + s.r2 * 31.4)
                        + 0.03 * Math.sin(17 * ang + s.r1 * 9.4);
                double tilt = (top - base) * 0.08 * Mth.clamp((dx * Math.cos(s.r2 * 6.283) + dz * Math.sin(s.r2 * 6.283)) / R, -1, 1);
                double sp = Math.min(spire(r / ribs, R, base, top + tilt), top + tilt);
                // G4d (owner §5): horizontal structure: ledges every 12-20 blocks (a narrow bench, then the riser),
                // their height wavering around the spire, so the nunatak is not a turned cylinder
                double rel = sp - base;
                if (rel > 8 && sp < top + tilt - 6) {
                    double stp = 12 + 8 * s.r3, q = rel / stp + 0.25 * Math.sin(3 * ang + s.r1 * 6.283);
                    double k = Math.floor(q), fr = q - k;
                    if (fr < 0.22) sp = base + (k + 0.22 * smooth(fr / 0.22) * 0.3) * stp - 0.25 * Math.sin(3 * ang + s.r1 * 6.283) * stp;
                }
                return sp;
            }
            case "twin": {
                double sep = R * 1.2, ca = Math.cos(s.r3 * 6.283), sa = Math.sin(s.r3 * 6.283);
                double ax = dx - ca * sep / 2, az = dz - sa * sep / 2, bx = dx + ca * sep / 2, bz = dz + sa * sep / 2;
                double t1 = spire(Math.sqrt(ax * ax + az * az) / wob, R * 0.32, base, top);
                double t2 = spire(Math.sqrt(bx * bx + bz * bz) / wob, R * 0.28, base, base + (top - base) * 0.88);
                // saddle between them
                double along = (dx * ca + dz * sa) / (sep / 2), across = Math.abs(-dx * sa + dz * ca);
                double sad = Math.abs(along) <= 1 && across < R * 0.3
                        ? base + (top - base) * (d.saddle + 0.25 * along * along) * Math.sqrt(1 - across / (R * 0.3)) : Double.NEGATIVE_INFINITY;
                return Math.max(Math.max(t1, t2), sad);
            }
            case "towers3": {
                double ca = Math.cos(s.r3 * 6.283), sa = Math.sin(s.r3 * 6.283);
                double best = Double.NEGATIVE_INFINITY;
                double ridgeTop = base + (d.ridge > 0 ? d.ridge : H * 0.3);
                double along = dx * ca + dz * sa, across = -dx * sa + dz * ca;
                double rr = Math.sqrt(sq(along / (R * 1.6)) + sq(across / (R * 0.8)));
                if (rr < 1) best = base + (ridgeTop - base) * Math.pow(1 - rr * rr, 0.6);   // the shared ridge
                for (int k = -1; k <= 1; k++) {
                    double ox = along - k * R * 0.75, oz = across - (k == 0 ? R * 0.12 : 0);
                    double hk = top - (k == 0 ? 0 : (k < 0 ? 0.12 : 0.2) * H);
                    best = Math.max(best, spire(Math.sqrt(ox * ox + oz * oz) / wob, R * 0.32, ridgeTop - 10, hk));
                }
                return best;
            }
            case "stacks": {
                double best = Double.NEGATIVE_INFINITY;
                int n = 3 + (int) (s.r3 * 3);
                for (int k = 0; k < n; k++) {
                    double a = k * 2.4 + s.r1 * 6.283, dist = R * (0.15 + 0.7 * ((k * 0.618 + s.r2) % 1));
                    double ox = dx - dist * Math.cos(a), oz = dz - dist * Math.sin(a);
                    double hk = top - H * 0.35 * ((k * 0.37 + s.r3) % 1);
                    best = Math.max(best, spire(Math.sqrt(ox * ox + oz * oz), R * (0.12 + 0.06 * ((k * 0.71) % 1)), base, hk));
                }
                return best;
            }
            case "pingo": {
                double rr = r / (R * wob);
                if (rr >= 1) return Double.NEGATIVE_INFINITY;
                double y = base + H * 0.5 * (1 - rr * rr) * (1 - rr * rr) * (2 - rr);   // smooth mound, peak H
                if (rr < 0.18) y -= H * 0.25 * (1 - rr / 0.18);                  // collapsed crater on top
                return y;
            }
            case "kopje":
            case "tor": {
                // heap of rounded boulders: overlapping small domes on a low mound
                double rr = r / (R * wob);
                if (rr >= 1.1) return Double.NEGATIVE_INFINITY;
                double best = rr < 1 ? base + H * 0.35 * (1 - rr * rr) : Double.NEGATIVE_INFINITY;
                int n = "tor".equals(d.shape) ? 4 : 9;
                for (int k = 0; k < n; k++) {
                    double a = k * 2.4 + s.r1 * 6.283, dist = R * 0.75 * Math.sqrt((k + 0.5) / n);
                    double ox = dx - dist * Math.cos(a), oz = dz - dist * Math.sin(a);
                    double br = R * ("tor".equals(d.shape) ? 0.45 : 0.28) * (0.7 + 0.6 * ((k * 0.618 + s.r2) % 1));
                    double q = Math.sqrt(ox * ox + oz * oz) / br;
                    if (q >= 1) continue;
                    double bh = H * (0.55 + 0.45 * ((k * 0.37 + s.r3) % 1)) * (1 - 0.6 * dist / R);
                    double y = base + bh * ("tor".equals(d.shape) ? (q < 0.8 ? 1 : (1 - q) * 5) : Math.sqrt(1 - q * q));
                    if ("tor".equals(d.shape)) y = Math.floor(y / 4) * 4 + 3.5;  // stacked slabs of granite
                    best = Math.max(best, y);
                }
                return best;
            }
            case "sea_arch": {
                // B16: the arch itself is 3D (LandmarkSolids); beside it, a needle stack standing in the water
                double ca = Math.cos(s.r3 * Math.PI), sa = Math.sin(s.r3 * Math.PI);
                double ox = dx - ca * (R + d.width + 10), oz = dz - sa * (R + d.width + 10);
                return spire(Math.sqrt(ox * ox + oz * oz) / wob, d.width * 0.45, base, top - H * 0.15);
            }
            case "bridge": {
                // B16: the two pillars the natural bridge (3D deck, LandmarkSolids) spans, rising a little above it
                double ca = Math.cos(s.r3 * Math.PI), sa = Math.sin(s.r3 * Math.PI);
                double best = Double.NEGATIVE_INFINITY;
                for (int k = -1; k <= 1; k += 2) {
                    double ox = dx - k * ca * R, oz = dz - k * sa * R;
                    double hk = top - (k > 0 ? 0 : H * 0.08);
                    best = Math.max(best, spire(Math.sqrt(ox * ox + oz * oz) / wob, d.width * 0.8, base, hk));
                }
                return best;
            }
            default:                                                    // arch: 3D only (LandmarkSolids)
                return Double.NEGATIVE_INFINITY;
        }
    }

    /** A needle: near-vertical sides with a flared foot and a rounded tip. */
    static double spire(double r, double R, double base, double top) {
        if (r >= R * 1.8) return Double.NEGATIVE_INFINITY;
        double H = top - base;
        if (r <= R) {
            double u = r / R;
            return top - H * 0.12 * u * u - (u > 0.85 ? H * 0.25 * (u - 0.85) / 0.15 : 0);
        }
        double u = (r - R) / (R * 0.8);                                   // flared foot
        return base + H * 0.63 * Math.pow(1 - Mth.clamp(u, 0, 1), 2.2);
    }

    static double smooth(double t) { t = Mth.clamp(t, 0, 1); return t * t * (3 - 2 * t); }

    @Override public void fillArray(double[] ds, ContextProvider p) { p.fillAllDirectly(ds, this); }
    @Override public DensityFunction mapAll(Visitor v) { return v.apply(new Landmarks(v.visitNoise(noise), input.mapAll(v), base.mapAll(v))); }
    @Override public double minValue() { return input.minValue(); }
    @Override public double maxValue() { return input.maxValue() + 300; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
