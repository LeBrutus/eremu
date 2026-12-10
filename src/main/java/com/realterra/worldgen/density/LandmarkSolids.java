package com.realterra.worldgen.density;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.worldgen.TerrainConstants;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * {@code realterra:landmark_solids} (B16, Part B section 3): the 3D landmarks, solid where positive, combined with the
 * terrain by max (with the karst towers and fins). Natural arches ({@code arch}, {@code sea_arch}) and a natural
 * bridge high between two pillars ({@code bridge}). Placement is the one of {@link Landmarks} (same grid, same sites,
 * same {@code input} and {@code base}), so the 2D parts (the bridge pillars, the needle beside a sea arch) and the 3D
 * parts always agree. {@code height}: the final 2D terrain height (the arch legs reach down to it).
 */
public record LandmarkSolids(DensityFunction.NoiseHolder noise, DensityFunction input, DensityFunction base,
                             DensityFunction height) implements DensityFunction, Solid3D {

    public static final MapCodec<LandmarkSolids> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.NoiseHolder.CODEC.fieldOf("noise").forGetter(LandmarkSolids::noise),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("input").forGetter(LandmarkSolids::input),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("base").forGetter(LandmarkSolids::base),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("height").forGetter(LandmarkSolids::height)
    ).apply(i, LandmarkSolids::new));
    public static final KeyDispatchDataCodec<LandmarkSolids> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    static boolean is3d(String shape) { return "arch".equals(shape) || "sea_arch".equals(shape) || "bridge".equals(shape); }

    private static final boolean ANY = Landmarks.CONFIG.landmarks.stream().anyMatch(d -> is3d(d.shape));

    private Landmarks placer() { return new Landmarks(noise, input, base); }

    /** Per-thread memo of the last column: the 3D site covering it (or none), so a column's samples look up once. */
    private static final class Col { int x = Integer.MIN_VALUE, z; Object owner; Landmarks.Site site; }
    private static final ThreadLocal<Col> COL = ThreadLocal.withInitial(Col::new);

    private Landmarks.Site siteAt(int x, int z) {
        Col c = COL.get();
        if (c.x == x && c.z == z && c.owner == this) return c.site;
        Landmarks.Site found = null;
        if (ANY && noise.noise() != null) {
            Landmarks lm = placer();
            double g = Landmarks.CONFIG.grid;
            long ga = (long) Math.floor(x / g), gb = (long) Math.floor(z / g);
            search:
            for (long a = ga - 1; a <= ga + 1; a++) for (long b = gb - 1; b <= gb + 1; b++) {
                double cx = (a + 0.5) * g, cz = (b + 0.5) * g;
                if (Math.abs(x - cx) > g * 0.85 || Math.abs(z - cz) > g * 0.85) continue;
                Landmarks.Site s = lm.site(a, b);
                if (s == null || !is3d(s.def().shape)) continue;
                double dx = x + 0.5 - s.x(), dz = z + 0.5 - s.z(), ext = extent(s.def());
                if (dx * dx + dz * dz <= ext * ext) { found = s; break search; }
            }
        }
        c.x = x; c.z = z; c.owner = this; c.site = found;
        return found;
    }

    /** Horizontal reach of a 3D landmark from its centre. */
    static double extent(Landmarks.Def d) { return d.radius + d.width + 4; }

    /** The level the arch or bridge stands on: the ground at the centre, the water line for a sea arch. */
    static double footing(Landmarks.Site s) {
        return s.def().sea > 0 ? Math.max(s.ground(), TerrainConstants.SEA_LEVEL - 3) : s.ground();
    }

    @Override
    public double compute(FunctionContext ctx) {
        int x = ctx.blockX(), z = ctx.blockZ();
        Landmarks.Site s = siteAt(x, z);
        if (s == null) return -1;
        Landmarks.Def d = s.def();
        double y = ctx.blockY(), gb = footing(s);
        if (y > gb + d.height + 4) return -1;
        double ang = s.r3() * Math.PI, ca = Math.cos(ang), sa = Math.sin(ang);
        double dx = x + 0.5 - s.x(), dz = z + 0.5 - s.z();
        double u = dx * ca + dz * sa, v = -dx * sa + dz * ca;
        double rough = 1.2 * noise.getValue(x / 6.0, y / 6.0, z / 6.0);
        double dist;
        if ("bridge".equals(d.shape)) {
            // a deck between the two pillars (drawn by the 2D landmark), its underside arched, high above the ground
            double span = d.radius, top = gb + d.height * 0.82, t = d.thick;
            double bottom = top - t - t * 1.4 * Math.pow(Math.min(1, Math.abs(u) / span), 2);
            double halfW = d.width / 2 * (1 + 0.15 * Math.abs(u) / span);
            dist = Math.min(Math.min(top - y, y - bottom), Math.min(halfW - Math.abs(v), span + d.width * 0.5 - Math.abs(u)));
        } else {
            // a natural arch: a band along a half ellipse (span 2 * radius, rise height) with vertical legs below it
            double ao = d.radius, bo = d.height, ai = ao - d.thick, bi = bo - d.thick * 1.25;
            double ry = y - gb;
            double band;
            if (ry >= 0) {
                double eo = Math.sqrt(sq(u / ao) + sq(ry / bo)), ei = Math.sqrt(sq(u / ai) + sq(ry / bi));
                band = Math.min((1 - eo) * Math.min(ao, bo), (ei - 1) * Math.min(ai, bi));
            } else {
                double h = height.compute(new SinglePointContext(x, 0, z));
                if (y < h - 8) return -1;                              // the legs stop in the ground
                band = Math.min(ao - Math.abs(u), Math.abs(u) - ai);
            }
            double halfW = d.width / 2 * (1 - 0.35 * Mth.clamp(ry / bo, 0, 1));   // slimmer towards the crown
            dist = Math.min(band, halfW - Math.abs(v));
        }
        return Mth.clamp((dist + rough) / 2.5, -1, 1);
    }

    static double sq(double v) { return v * v; }

    @Override
    public double topBound(int x, int z) {
        Landmarks.Site s = siteAt(x, z);
        if (s == null) return Double.NEGATIVE_INFINITY;
        return footing(s) + s.def().height + 4;
    }

    @Override public boolean isPillars() { return true; }

    @Override public void fillArray(double[] ds, ContextProvider p) { p.fillAllDirectly(ds, this); }
    @Override public DensityFunction mapAll(Visitor v) {
        return v.apply(new LandmarkSolids(v.visitNoise(noise), input.mapAll(v), base.mapAll(v), height.mapAll(v)));
    }
    @Override public double minValue() { return -1; }
    @Override public double maxValue() { return 1; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
