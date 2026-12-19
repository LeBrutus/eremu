package com.realterra.worldgen.density.archetype;

import com.realterra.config.RealTerraConfig;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction.FunctionContext;

import static com.realterra.worldgen.density.archetype.Landform.smooth;

/** The archetype shapes. Lengths are in blocks (scaled by horizontalScale), heights by verticalScale/2.5. */
final class Shapes {
    private Shapes() {}

    static double hs() { return RealTerraConfig.get().horizontalScale; }

    static double n(Landform f, double x, double z) { return f.noise.getValue(x, 0, z); }
    static double n2(Landform f, double x, double z) { return f.noise2.getValue(x, 0, z); }

    /** Flat treads, steep risers: the last `riser` fraction of every step rises. */
    static double terrace(double h, double step, double riser) {
        double base = Math.floor(h / step) * step;
        return base + step * smooth(1.0 - riser, 1.0, (h - base) / step);
    }

    // ---------------------------------------------------------------- layered plateau and canyon
    static double plateauCanyon(Landform f, FunctionContext c, double h, double m) {
        if (m <= 0) return h;
        double x = c.blockX(), z = c.blockZ(), v = Landform.vs(), hs = hs();
        double mesa = n(f, x / (f.p("mesa_size", 1400) * hs), z / (f.p("mesa_size", 1400) * hs));
        // G4e: tiers 0 lifts the whole masked area as one plateau (Alabaster: a single chalk plateau over the sea)
        double tiers = f.p("tiers", 1) > 0 ? smooth(-0.04, 0.04, mesa) * 0.55 + smooth(0.30, 0.36, mesa) * 0.45 : 1.0;
        // G4: with `scarp`, the plateau does not rise along the cell border (a straight wall, as the mask fades over
        // its fade width) but at an eroded escarpment: a noisy contour of the mask set back inside the cell, with
        // spurs and re-entrants a few hundred blocks deep; the ground below it is the plain of the neighbour.
        double lm = m;
        if (f.p("scarp", 0) > 0) {
            double sn = 0.34 * n2(f, x / 760 + 11, z / 760 - 7) + 0.14 * n2(f, x / 190 - 3, z / 190 + 5)
                    + 0.06 * n2(f, x / 48 + 21, z / 48 - 17);   // G4d (owner §5): lobes and notches on the face, no planar wall
            lm = smooth(0.0, 1.0, (m - 0.42 + sn) / 0.1);
        }
        double h1 = h + lm * f.p("lift", 130) * v * tiers;
        double len = f.p("canyon_size", 1100) * hs;
        double wx = n2(f, x / 2000 + 40, z / 2000) * 250, wz = n2(f, x / 2000, z / 2000 + 40) * 250;
        double cn = Math.abs(n2(f, (x + wx) / len, (z + wz) / len));
        double w = f.p("canyon_width", 0.07);
        double cut = f.p("canyon_depth", 170) * v * (1.0 - smooth(w * 0.3, w, cn));
        double floor = Landform.sea() + f.p("floor", 4);
        double h2 = Math.max(h1 - m * cut, Math.min(h1, floor));
        double t = terrace(h2, f.p("step", 16) * v, f.p("riser", 0.3));
        double out = h2 + m * (t - h2);
        double rd = f.p("river_depth", 0);
        if (rd > 0 && h2 <= floor + 1e-6 && h1 >= floor + 4) {
            // a canyon floor held at one level (no terrace step on it), with a river channel down its middle; the
            // channel is filled by realterra:canyon_river (water level floor - 1). Deep inside the biome only, so it
            // never runs out across the cell border.
            double ch = 1.0 - smooth(w * 0.02, w * 0.05, cn);
            double inner = smooth(0.8, 0.95, m) * smooth(floor + 4, floor + 10, h1);
            out = floor - rd * ch * inner;
        }
        return out;
    }

    // ---------------------------------------------------------------- dune field
    /**
     * G4c dune model (owner review §3). One regional wind per dune sea (its direction drifts only over thousands of
     * blocks). Transverse and barchanoid crests are the level lines of a warped phase along the wind, so they curve,
     * their spacing varies (about 60-200 blocks) and noise along the crest breaks them into gaps and branches.
     * Profile across a crest, in blocks: a long windward slope (5-12 degrees) up to the crest, then a slip face at
     * the angle of repose (about 33 degrees) down to the interdune floor. Crest height is capped so the windward
     * slope never passes 12 degrees. Options: {@code star} adds star dunes (a peak with three to five arms) on a
     * coarse cell grid; {@code pans} opens broad flat pans; {@code floor_relief} gives the interdune floor gentle
     * hollows (where Maranhao's lagoons form); {@code shore_taper} lowers crests over ground near sea level.
     */
    static double dunes(Landform f, FunctionContext c, double h, double m) {
        if (m <= 0) return h;
        double x = c.blockX(), z = c.blockZ(), hs = hs(), v = Landform.vs();
        // a dune sea lies on a flat floor: pull the base terrain towards its smooth average first
        double fl = f.p("flatten", 0.75);
        if (fl > 0) {
            double r = 300 * hs;
            double avg = 0.25 * (f.heightAt(x + r, z) + f.heightAt(x - r, z) + f.heightAt(x, z + r) + f.heightAt(x, z - r));
            h += m * fl * (avg - h);
        }
        double taper = 1;
        double st = f.p("shore_taper", 0);                                 // Namib: crests die out before the shore
        if (st > 0) taper = smooth(Landform.sea() + 1, Landform.sea() + st, h);
        // a coastal dune field (Maranhao) lies on a plain just above the sea, whatever the hills of the base terrain
        double lv = f.p("level", Double.NaN);
        if (!Double.isNaN(lv)) h += m * (Landform.sea() + lv - h);
        double lam = f.p("wavelength", 130) * hs;
        double a = f.p("angle", 0.6) + 0.45 * n2(f, x / (3200 * hs) + 17, z / (3200 * hs) - 23);
        double ca = Math.cos(a), sa = Math.sin(a);
        double u = x * ca + z * sa, w = -x * sa + z * ca;
        // warped phase: curved crests, spacing varying by about +-40%
        double ph = u / lam + 0.9 * n(f, x / (lam * 3.5), z / (lam * 3.5)) + 0.15 * n2(f, x / (lam * 1.3) + 77, z / (lam * 1.3) - 31)
                + f.p("bend", 0.6) * n2(f, w / (lam * 2.0) - 51, u / (lam * 5.0) + 13);   // crests bend along their length (barchanoid)
        double s = ph - Math.floor(ph), d = s * lam;
        double amp = Mth.lerp(Mth.clamp(0.5 + 0.6 * n2(f, x / (lam * 6), z / (lam * 6)), 0, 1), f.p("min_height", 8), f.p("max_height", 30));
        // gaps and branches along each crest
        double brk = f.p("breakup", 0.6);
        amp *= 1.0 - brk + brk * smooth(-0.12, 0.22, n2(f, w / (lam * 1.1) + 300, u / (lam * 2.4) + 300));   // ~40% of crest length is gap
        double pans = f.p("pans", 0);
        if (pans > 0) amp *= 1.0 - pans + pans * smooth(-0.2, 0.1, n(f, x / (lam * 9) + 900, z / (lam * 9) - 900));
        // flat interdune corridor (Maranhao: where the lagoons lie) for the first `corridor` of each wavelength
        double cor = f.p("corridor", 0) * lam;
        amp = Math.min(amp, 0.159 * (lam - cor) / hs) * taper;            // windward slope at most ~12 degrees
        double lee = amp * hs / 0.65, crest = lam - lee;                  // slip face at ~33 degrees
        double prof = d < cor ? 0 : d < crest ? amp * Math.pow((d - cor) / (crest - cor), 1.15) : amp * (1.0 - (d - crest) / lee);
        double star = f.p("star", 0);
        if (star > 0) prof = Math.max(prof, starDune(f, x, z, star, taper));
        // interdune hollows (Maranhao): in the flat corridor, one bowl per corridor cell (or none), elongated along the
        // crest and curved with it (its coordinates follow the warped phase), always closed by the plain around it,
        // shallow at the edge and deepest in the middle (down to floor_relief blocks)
        double floor = 0, fr = f.p("floor_relief", 0);
        if (fr > 0 && d < cor) {
            long seed = f.seed(), k = (long) Math.floor(ph);
            double cl = 130 * hs, wc = w / cl, cu = d / cor;
            long j = (long) Math.floor(wc);
            double fw = wc - j;
            if (Cells.rand(seed, k, j, 40) < 0.8) {
                double uc = 0.35 + 0.3 * Cells.rand(seed, k, j, 41), fc = 0.35 + 0.3 * Cells.rand(seed, k, j, 42);
                double ha = 0.12 + 0.2 * Cells.rand(seed, k, j, 43), hb = 0.2 + 0.12 * Cells.rand(seed, k, j, 44);
                double e = Math.pow((fw - fc) / ha, 2) + Math.pow((cu - uc) / hb, 2);
                if (e < 1) floor = -fr * (0.6 + 0.4 * Cells.rand(seed, k, j, 45)) * Math.pow(1 - e, 0.6);
            }
        }
        double out = h + m * ((Math.max(0, prof) + floor) * v + f.p("base_offset", 0));
        // hollow floors stay above the sea: ground below it would be filled with sea water by the noise router
        return floor < 0 ? Math.max(out, Math.min(h, Landform.sea() + 1.5)) : out;
    }

    /** Star dune: a peak of {@code height} blocks with three to five arms, one per cell of a coarse grid (or none). */
    static double starDune(Landform f, double x, double z, double height, double taper) {
        double hs = hs(), cell = f.p("star_cell", 520) * hs, rad = f.p("star_radius", 190) * hs;
        long gx = (long) Math.floor(x / cell), gz = (long) Math.floor(z / cell), seed = f.seed();
        double best = 0;
        for (long i = gx - 1; i <= gx + 1; i++) for (long j = gz - 1; j <= gz + 1; j++) {
            if (Cells.rand(seed, i, j, 30) > f.p("star_chance", 0.55)) continue;
            double px = (i + 0.2 + 0.6 * Cells.rand(seed, i, j, 31)) * cell, pz = (j + 0.2 + 0.6 * Cells.rand(seed, i, j, 32)) * cell;
            double dx = x - px, dz = z - pz, r = Math.sqrt(dx * dx + dz * dz);
            double R = rad * (0.7 + 0.5 * Cells.rand(seed, i, j, 33));
            if (r >= R * 1.3) continue;
            int arms = 3 + (int) (Cells.rand(seed, i, j, 34) * 3);
            double th = Math.atan2(dz, dx) + Cells.rand(seed, i, j, 35) * 6.283;
            double re = r / (R * (0.55 + 0.45 * Math.pow(0.5 + 0.5 * Math.cos(arms * th), 3)));
            if (re >= 1) continue;
            double hi = height * (0.7 + 0.3 * Cells.rand(seed, i, j, 36));
            best = Math.max(best, hi * Math.pow(1.0 - re, 1.4));
        }
        return Math.min(best, best * taper + 0.0);
    }

    // ---------------------------------------------------------------- flooded U-valley (fjords)
    static double uValley(Landform f, FunctionContext c, double h, double m) {
        if (m <= 0) return h;
        double x = c.blockX(), z = c.blockZ(), v = Landform.vs(), hs = hs();
        double len = f.p("size", 1300) * hs;
        double wx = n2(f, x / (len * 1.7) + 11, z / (len * 1.7)) * len * 0.35, wz = n2(f, x / (len * 1.7), z / (len * 1.7) + 11) * len * 0.35;
        double d = Math.abs(n(f, (x + wx) / len, (z + wz) / len));
        double w = f.p("width", 0.09);
        double u = 1.0 - Math.pow(smooth(w * 0.45, w, d), 0.7);       // flat floor, steep walls
        // lift the land between the troughs, tapering out on ground that is already high (walls up to ~500 blocks)
        double top = Landform.sea() + f.p("max_wall_top", 480) * v;
        double lift = f.p("lift", 300) * v * (0.75 + 0.25 * n2(f, x / 2400 + 50, z / 2400 + 50));
        double raised = h + m * Math.max(0, Math.min(lift, top - h));
        double floor = f.p("floor", -220) + 90 * n2(f, x / 1300 + 90, z / 1300 + 90);
        return raised + (Math.min(raised, floor) - raised) * u * m;
    }

    // ---------------------------------------------------------------- volcanic cone
    static double cones(Landform f, FunctionContext c, double h, double m) {
        double x = c.blockX(), z = c.blockZ(), v = Landform.vs(), hs = hs();
        double cell = f.p("cell", 2200) * hs, rad = f.p("radius", 950) * hs, mm = f.p("min_mask", 0.15);
        long gx = (long) Math.floor(x / cell), gz = (long) Math.floor(z / cell), seed = f.seed();
        double best = 0;
        for (long a = gx - 1; a <= gx + 1; a++) for (long b = gz - 1; b <= gz + 1; b++) {
            if (Cells.rand(seed, a, b, 2) > f.p("chance", 0.7)) continue;
            // the summit goes to whichever of 9 jittered points in the cell lies deepest in the biome (cached per cell),
            // so small or patchy biomes still get their cone
            final long fa = a, fb = b;
            int pick = (int) f.cell(a, b, 1, () -> {
                int bi = 0; double bm = -1;
                for (int k = 0; k < 9; k++) {
                    double mk = f.maskAt(conePoint(fa, k % 3, Cells.rand(seed, fa, fb, 10 + k), cell), conePoint(fb, k / 3, Cells.rand(seed, fa, fb, 20 + k), cell));
                    if (mk > bm) { bm = mk; bi = k; }
                }
                return bi;
            });
            double px = conePoint(a, pick % 3, Cells.rand(seed, a, b, 10 + pick), cell), pz = conePoint(b, pick / 3, Cells.rand(seed, a, b, 20 + pick), cell);
            double r = Math.sqrt((px - x) * (px - x) + (pz - z) * (pz - z));
            if (r >= rad) continue;
            final double fx = px, fz = pz;
            double mc = f.cell(a, b, 0, () -> f.maskAt(fx, fz));        // the cone belongs to the biome at its summit
            if (mc < mm) continue;
            double hi = f.p("height", 600) * v * (0.75 + 0.25 * Cells.rand(seed, a, b, 3)) * smooth(mm, mm + 0.4, mc);
            double val = hi * Math.pow(1.0 - r / rad, 2.2);              // concave flanks
            // G4: radial gullies (barrancos) down the flanks and a lopsided profile, so no cone is a perfect solid of
            // revolution
            double ang = Math.atan2(z - pz, x - px);
            double lop = 1 + 0.18 * Math.cos(ang - 2 * Math.PI * Cells.rand(seed, a, b, 4));
            val *= lop;
            // G4 §1: with a wide mask fade, `taper` brings the flanks down to the plain inside the cone's own biome
            // (the cone's mask is read at its summit, so without it the flanks spill over the border)
            double tp = f.p("taper", 0);
            if (tp > 0) val *= smooth(0, tp, m);
            if (r > 0.12 * rad) {
                double g = 0.5 + 0.5 * Math.sin(ang * (11 + (int) (6 * Cells.rand(seed, a, b, 5))) + 4 * Math.sin(r / (0.35 * rad) + ang * 2));
                val -= 0.07 * hi * g * g * (1 - r / rad) * smooth(0.12, 0.3, r / rad);
            }
            double cr = f.p("crater_radius", 70) * hs;
            if (r < cr) {
                double rim = hi * Math.pow(1.0 - cr / rad, 2.2);
                val = Math.min(val, rim - f.p("crater_depth", 45) * v * (1.0 - (r / cr) * (r / cr)));
            }
            best = Math.max(best, val);
        }
        return h + best;
    }

    /** Candidate summit coordinate: sub-cell i (0..2) of grid cell g, jittered by j (0..1). */
    static double conePoint(long g, int i, double j, double cell) {
        return (g + (i + 0.25 + 0.5 * j) / 3.0) * cell;
    }

    // ---------------------------------------------------------------- beehive domes
    static double domes(Landform f, FunctionContext c, double h, double m) {
        if (m <= 0) return h;
        double x = c.blockX(), z = c.blockZ(), hs = hs();
        double cluster = smooth(f.p("cluster_lo", -0.15), f.p("cluster_hi", 0.15), n(f, x / (450 * hs), z / (450 * hs)));
        if (cluster <= 0) return h;
        double cell = f.p("cell", 56) * hs;
        Cells.Hit hit = Cells.nearest(f.seed(), x, z, cell, 0.9, new Cells.Hit());
        double b = (hit.f2 - hit.f1) / 2.0;                            // distance to the cell border
        double t = Mth.clamp((b - f.p("slot", 2.5)) / (cell * 0.28), 0, 1);
        double prof = 1.0 - Math.pow(1.0 - t, 3.0);                    // steep sides from the slot, rounded top
        double hi = Mth.lerp(Cells.rand(f.seed(), hit.ix, hit.iz, 2), f.p("min_height", 30), f.p("max_height", 80)) * Landform.vs();
        return h + m * cluster * hi * prof;
    }

    // ---------------------------------------------------------------- lone rock hills: inselbergs and domes
    /**
     * Owner rock types {@code inselberg} (size 20-60, steep sides, flat or rounded top) and {@code dome} (size 15-40,
     * smooth rounded rock rising from the ground): terrain-level hills, at most one per cell of {@code cell} blocks with
     * probability {@code chance}. {@code min_height}/{@code max_height} are the owner's size range (blocks above the
     * ground, before {@code sink}); the radius is {@code aspect} times the height, its edge wobbled by noise.
     * {@code dome} 0 gives the inselberg profile (sheer sides, a gently rounded cap), 1 the dome profile (onion-skin
     * rounding all the way to the foot). The hill stands on whatever ground is there (sand drifts against its foot).
     */
    static double rockHills(Landform f, FunctionContext c, double h, double m) {
        if (m <= 0.05 || h < Landform.sea() + 2) return h;
        double best = rockHillBump(f, c, m);
        return best <= 0 ? h : h + best;
    }

    /** Height the rock hills add at a column (0 away from them). */
    static double rockHillBump(Landform f, FunctionContext c, double m) {
        if (m <= 0.05) return 0;
        double x = c.blockX(), z = c.blockZ(), v = Landform.vs(), hs = hs();
        double cell = f.p("cell", 360) * hs, chance = f.p("chance", 0.4), dome = f.p("dome", 0), sink = f.p("sink", 0.1);
        long gx = (long) Math.floor(x / cell), gz = (long) Math.floor(z / cell), seed = f.seed();
        double best = 0;
        for (long a = gx - 1; a <= gx + 1; a++) for (long b = gz - 1; b <= gz + 1; b++) {
            if (Cells.rand(seed, a, b, 2) > chance) continue;
            double px = (a + 0.5 + (Cells.rand(seed, a, b, 0) - 0.5) * 0.7) * cell, pz = (b + 0.5 + (Cells.rand(seed, a, b, 1) - 0.5) * 0.7) * cell;
            double hi = Mth.lerp(Cells.rand(seed, a, b, 4), f.p("min_height", 20), f.p("max_height", 60));
            double rad = hi * Mth.lerp(Cells.rand(seed, a, b, 5), f.p("aspect_lo", 0.9), f.p("aspect_hi", 1.4)) * hs;
            double dx = x - px, dz = z - pz;
            // the wobble below widens the radius by at most 0.26 x the noise's bound: columns beyond that skip the
            // noise (G4b speed; exact)
            double reach = rad * (1.0 + 0.26 * f.noise2.maxValue());
            if (dx * dx + dz * dz >= reach * reach) continue;
            // irregular outline: radius wobbled by two noise octaves sampled around the hill
            rad *= 1.0 + 0.18 * n2(f, dx / 40 + a * 3.1, dz / 40 + b * 3.1) + 0.08 * n2(f, dx / 13 + 50, dz / 13 - b);
            double t = Math.sqrt(dx * dx + dz * dz) / rad;
            if (t >= 1) continue;
            double prof;
            if (dome > 0.5) prof = Math.pow(1.0 - t * t, 0.55);                       // onion dome: rounded to the foot
            else prof = (1.0 - smooth(0.62, 1.0, t)) * (1.0 - 0.18 * t * t);           // sheer sides, rounded cap
            best = Math.max(best, hi * (1.0 - sink) * v * prof);
        }
        return smooth(0.05, 0.5, m) * best;
    }

    // ---------------------------------------------------------------- oasis basins
    private static final java.util.Map<Long, double[]> OASES = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Desert oasis (spec 3.4 Saharan Erg landmark): at most one per cell of {@code cell} blocks with probability
     * {@code chance}, only where the ground at the centre and on a ring of {@code coast} blocks around it stands above
     * the sea (at least 32 blocks from the ocean). The dunes within {@code radius} settle to the centre's level, with a
     * bowl {@code depth} deep in the middle third; realterra:dune_lagoons fills the bowl. With {@code mask_out} 1 the
     * function returns the oasis mask instead (1 over the bowl, 0 away from oases) for the lagoon feature and the palms.
     */
    static double oasis(Landform f, FunctionContext c, double h, double m) {
        return oasis(f, c, h, m, f.p("mask_out", 0) > 0.5);
    }

    static double oasis(Landform f, FunctionContext c, double h, double m, boolean maskOut) {
        if (m <= 0.3) return maskOut ? 0 : h;
        double x = c.blockX(), z = c.blockZ(), hs = hs();
        double cell = f.p("cell", 1500) * hs, rad = f.p("radius", 48) * hs;
        long gx = (long) Math.floor(x / cell), gz = (long) Math.floor(z / cell), seed = f.seed();
        double px = (gx + 0.5 + (Cells.rand(seed, gx, gz, 0) - 0.5) * 0.6) * cell, pz = (gz + 0.5 + (Cells.rand(seed, gx, gz, 1) - 0.5) * 0.6) * cell;
        double r = Math.sqrt((x - px) * (x - px) + (z - pz) * (z - pz));
        if (r >= rad || Cells.rand(seed, gx, gz, 2) > f.p("chance", 0.6)) return maskOut ? 0 : h;
        long key = seed * 31 + gx * 0x9E3779B97F4A7C15L + gz * 0xC2B2AE3D27D4EB4FL + (maskOut ? 1 : 0);
        double[] info = OASES.computeIfAbsent(key, k -> {
            double sea = Landform.sea(), lc = f.heightAt(px, pz), lo = lc;
            double ring = f.p("coast", 40) * hs;
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6, y = f.heightAt(px + Math.cos(a) * ring, pz + Math.sin(a) * ring);
                if (y < sea + 2) return new double[]{Double.NaN};
                lo = Math.min(lo, y);
            }
            if (lc < sea + 6) return new double[]{Double.NaN};
            return new double[]{Math.max(sea + 6, Math.min(lc, lo + 4))};
        });
        if (OASES.size() > 4096) OASES.clear();
        if (Double.isNaN(info[0])) return maskOut ? 0 : h;
        double t = r / rad;
        if (maskOut) return 1.0 - smooth(0.25, 0.5, t);
        double level = info[0], depth = f.p("depth", 4) * Landform.vs();
        double floor = level - depth * (1.0 - smooth(0.12, 0.36, t));             // bowl in the middle third
        double w = (1.0 - smooth(0.55, 1.0, t)) * smooth(0.3, 0.6, m);
        return h + (floor - h) * w;
    }

    // ---------------------------------------------------------------- lavaka (Malagasy highlands)
    /**
     * Lavaka: horseshoe gullies cut into hillsides, wide and round at the upslope head, narrowing to a neck where
     * they open onto the slope below, with steep walls and a low sediment fan under the neck. One possible gully per
     * cell ({@code cell}, {@code chance}), only where the ground at the site slopes ({@code min_slope}) and stands
     * well above the sea. Red walls and the fan come from the surface rule (realterra:lavaka).
     */
    static double lavaka(Landform f, FunctionContext c, double h, double m) {
        if (m <= 0) return h;
        double[] g = lavakaAt(f, c.blockX(), c.blockZ());
        double out = h;
        if (g[1] > 0 && !Double.isNaN(g[0])) out = Math.min(h, h + g[3] * (Math.max(g[0], Landform.sea() + 2) - h));
        out += g[4];
        return h + m * (out - h);
    }

    /** {floor, gully part with rim (0..1), fan part (0..1), cut weight (0..1), fan rise} at a column. */
    static double[] lavakaAt(Landform f, double x, double z) {
        double hs = hs(), v = Landform.vs(), cell = f.p("cell", 120) * hs, sea = Landform.sea();
        long gx = (long) Math.floor(x / cell), gz = (long) Math.floor(z / cell), seed = f.seed();
        double floor = Double.NaN, part = 0, fan = 0, cut = 0, rise = 0;
        final double chance = f.p("chance", 0.5), length = f.p("length", 34);
        for (long a = gx - 1; a <= gx + 1; a++) for (long b = gz - 1; b <= gz + 1; b++) {
            if (Cells.rand(seed, a, b, 2) > chance) continue;
            double px = (a + 0.5 + (Cells.rand(seed, a, b, 0) - 0.5) * 0.7) * cell, pz = (b + 0.5 + (Cells.rand(seed, a, b, 1) - 0.5) * 0.7) * cell;
            double len = (length + 30 * Cells.rand(seed, a, b, 3)) * hs;
            double rx = x - px, rz = z - pz;
            if (rx * rx + rz * rz > len * len * 1.4) continue;
            final long ca = a, cb = b;
            double hc = f.cell(a, b, 0, () -> f.heightAt(px, pz));
            if (hc < sea + f.p("min_above_sea", 14)) continue;
            double sx = f.cell(ca, cb, 1, () -> (f.heightAt(px + 6, pz) - f.heightAt(px - 6, pz)) / 12);
            double sz = f.cell(ca, cb, 2, () -> (f.heightAt(px, pz + 6) - f.heightAt(px, pz - 6)) / 12);
            double slope = Math.sqrt(sx * sx + sz * sz);
            if (slope < f.p("min_slope", 0.12) || slope > 1.5) continue;
            double dx = -sx / slope, dz = -sz / slope;                              // downslope
            double u = rx * dx + rz * dz, w = -rx * dz + rz * dx;
            w += 2.5 * Math.sin(u * 0.21 + Cells.rand(seed, a, b, 4) * 6.28) + 1.5 * Math.sin(u * 0.47 + Cells.rand(seed, a, b, 5) * 6.28);
            double half = len * (0.22 + 0.16 * Cells.rand(seed, a, b, 6)), t = (u + 0.45 * len) / len;
            if (t >= 0 && t <= 1) {
                double hw = t < 0.18 ? half * Math.sqrt(Math.max(0, 1 - Math.pow((0.18 - t) / 0.18, 2)))
                        : t < 0.55 ? half : Mth.lerp(smooth(0.55, 1.0, t), half, 2.0);
                double in = Mth.clamp((hw - Math.abs(w)) / 1.6 + 0.5, 0, 1);
                double rim = Mth.clamp((hw + 2.5 - Math.abs(w)), 0, 1);
                if (rim > part) part = rim;
                if (in > 0) {
                    double dmax = (f.p("depth", 9) + 8 * Cells.rand(seed, a, b, 7)) * v;
                    double fl = hc - slope * u * (u > 0 ? 0.9 : 0.25) - dmax * (1 - smooth(0.6, 1.0, t));
                    if (in > cut || Double.isNaN(floor)) { cut = in; floor = Double.isNaN(floor) ? fl : Math.min(floor, fl); }
                }
            }
            double fu = u - 0.55 * len, flen = 0.5 * len;
            if (fu > -2 && fu < flen) {
                double fw = 3 + Math.max(0, fu) * 0.7, k = Mth.clamp((fw - Math.abs(w)) / 3, 0, 1) * (1 - Math.max(0, fu) / flen);
                if (k > fan) { fan = k; rise = Math.max(rise, 2.5 * v * k); }
            }
        }
        return new double[]{floor, part, fan, cut, rise};
    }

    // ---------------------------------------------------------------- granite towers over glacier valleys
    static double towers(Landform f, FunctionContext c, double h, double m) {
        if (m <= 0) return h;
        double x = c.blockX(), z = c.blockZ(), v = Landform.vs(), hs = hs();
        double cell = f.p("cell", 210) * hs;
        long gx = (long) Math.floor(x / cell), gz = (long) Math.floor(z / cell), seed = f.seed();
        double best = 0;
        for (long a = gx - 1; a <= gx + 1; a++) for (long b = gz - 1; b <= gz + 1; b++) {
            if (Cells.rand(seed, a, b, 2) > f.p("chance", 0.55)) continue;
            double px = (a + 0.5 + (Cells.rand(seed, a, b, 0) - 0.5) * 0.8) * cell, pz = (b + 0.5 + (Cells.rand(seed, a, b, 1) - 0.5) * 0.8) * cell;
            double r = Math.sqrt((px - x) * (px - x) + (pz - z) * (pz - z));
            double rad = Mth.lerp(Cells.rand(seed, a, b, 3), 45, 110) * hs;
            if (r >= rad) continue;
            double hi = Mth.lerp(Cells.rand(seed, a, b, 4), f.p("min_height", 150), f.p("max_height", 420)) * v;
            best = Math.max(best, hi * Math.pow(1.0 - r / rad, 0.5) * (1.0 - 0.25 * r / rad));
        }
        best *= 0.92 + 0.08 * n(f, x / 25, z / 25);
        double h1 = h + m * best;
        double s = f.p("glacier_reach", 200) * hs;
        double avg = 0.25 * (f.heightAt(x + s, z) + f.heightAt(x - s, z) + f.heightAt(x, z + s) + f.heightAt(x, z - s));
        double ice = avg - f.p("glacier_below", 40) * v;               // valley floors fill up to a smooth ice level
        return h1 + m * Math.max(0, ice - h1);
    }

    // ---------------------------------------------------------------- contour terraces
    /**
     * Rice terraces. With {@code reshape} > 0 the ground is first pulled toward rolling hills ({@code hill_base} to
     * {@code hill_base + hill_height} above sea, wavelength {@code hill_size}), so lowland gets hills to terrace and
     * steep mountains get slopes gentle enough for treads several blocks wide instead of a rock staircase.
     */
    static double contourTerraces(Landform f, FunctionContext c, double h, double m) {
        if (m <= 0) return h;
        double sea = Landform.sea(), h0 = h, k = f.p("reshape", 0);
        if (k > 0) {
            double x = c.blockX(), z = c.blockZ(), v = Landform.vs(), len = f.p("hill_size", 420) * hs();
            double a = n(f, x / len, z / len), b = n2(f, x / (len * 0.45), z / (len * 0.45));
            double hills = sea + f.p("hill_base", 6) * v + f.p("hill_height", 80) * v * Mth.clamp(0.5 + 0.45 * a + 0.15 * b, 0, 1.1);
            h0 = h + k * (hills - h);
        }
        if (h0 < sea + 2) return h + m * (h0 - h);
        double t = terrace(h0, f.p("step", 3), f.p("riser", 0.34));
        return h + m * (t - h);
    }

    // ---------------------------------------------------------------- gorge
    static double gorge(Landform f, FunctionContext c, double h, double m) {
        if (m <= 0) return h;
        double x = c.blockX(), z = c.blockZ(), hs = hs();
        double len = f.p("size", 700) * hs;
        double wx = n2(f, x / (len * 2) + 7, z / (len * 2)) * len * 0.3, wz = n2(f, x / (len * 2), z / (len * 2) + 7) * len * 0.3;
        double d = Math.abs(n(f, (x + wx) / len, (z + wz) / len));
        double w = f.p("width", 0.02);
        if (d >= w) return h;
        double depth = Mth.lerp(Mth.clamp(0.5 + 0.5 * n2(f, x / 900, z / 900), 0, 1), f.p("min_depth", 30), f.p("max_depth", 120)) * Landform.vs();
        double cut = depth * (1.0 - smooth(w * 0.55, w, d));
        cut = Math.min(cut, Math.max(0, h - (Landform.sea() + 1)));
        return h - m * cut;
    }

    // ---------------------------------------------------------------- atoll
    static double atoll(Landform f, FunctionContext c, double h, double m) {
        if (m <= 0) return h;
        double x = c.blockX(), z = c.blockZ(), hs = hs(), sea = Landform.sea();
        double deep = h - f.p("deepen", 90);
        double target = deep;
        double cell = f.p("cell", 1500) * hs, wr = f.p("reef_width", 45) * hs;
        long gx = (long) Math.floor(x / cell), gz = (long) Math.floor(z / cell), seed = f.seed();
        for (long a = gx - 1; a <= gx + 1; a++) for (long b = gz - 1; b <= gz + 1; b++) {
            if (Cells.rand(seed, a, b, 2) > f.p("chance", 0.75)) continue;
            double px = (a + 0.5 + (Cells.rand(seed, a, b, 0) - 0.5) * 0.4) * cell, pz = (b + 0.5 + (Cells.rand(seed, a, b, 1) - 0.5) * 0.4) * cell;
            double rad = Mth.lerp(Cells.rand(seed, a, b, 3), 220, 420) * hs;
            // slightly oval, wobbly ring
            double dx = px - x, dz = pz - z;
            double r = Math.sqrt(dx * dx * 1.2 + dz * dz * 0.85) * (1.0 + 0.08 * n(f, x / 120, z / 120));
            if (r > rad + wr + 30) continue;
            final double fx = px, fz = pz;
            if (f.cell(a, b, 0, () -> f.maskAt(fx, fz)) < 0.5) continue;
            double lagoon = sea - f.p("lagoon_depth", 9) + 2 * n2(f, x / 50, z / 50);
            double reef = sea - 2 + (n2(f, x / 60 + 70, z / 60) > 0.45 ? 4 : 0);   // motu islets break the surface
            double v;
            if (r < rad) v = Mth.lerp(smooth(rad - 14, rad, r), lagoon, reef);
            else if (r < rad + wr) v = reef;
            else v = Mth.lerp(smooth(rad + wr, rad + wr + 22, r), reef, deep);
            target = Math.max(target, v);
        }
        return h + (target - h) * m;
    }

    // ---------------------------------------------------------------- ice shelf
    static double iceShelf(Landform f, FunctionContext c, double h, double m) {
        if (m <= 0) return h;
        double x = c.blockX(), z = c.blockZ();
        double top = Landform.sea() + f.p("height", 40) * Landform.vs() + 1.5 * n(f, x / 80, z / 80);
        double edge = smooth(0.40, 0.46, m + 0.06 * n2(f, x / 150, z / 150));   // sheer cliff partway into the fade
        return h + (Math.max(h, top) - h) * edge;
    }

    // ---------------------------------------------------------------- pillar field (3D: density, not height)
    /** B10: highest Y a pillar can reach at column (x, z) (exact, from the same cell values), or -inf if none there. */
    static double pillarsTop(Landform f, double x, double z, double m) {
        if (m <= 0) return Double.NEGATIVE_INFINITY;
        double cell = f.p("cell", 64) * hs();
        long gx = (long) Math.floor(x / cell), gz = (long) Math.floor(z / cell);
        double best = Double.NEGATIVE_INFINITY;
        for (long a = gx - 1; a <= gx + 1; a++) for (long b = gz - 1; b <= gz + 1; b++) {
            double[] s = pillarSite(f, a, b, x, z, cell, m);
            if (s != null) best = Math.max(best, s[3]);
        }
        return best;
    }

    /** One pillar site of cell (a, b): {centre x, centre z, distance to (x, z), top, base, radius}, or null when the
     *  cell has no pillar or (x, z) is beyond its reach. */
    private static double[] pillarSite(Landform f, long a, long b, double x, double z, double cell, double m) {
        long seed = f.seed();
        if (Cells.rand(seed, a, b, 2) > f.p("chance", 0.6)) return null;
        double cx = (a + 0.5 + (Cells.rand(seed, a, b, 0) - 0.5) * 0.85) * cell;
        double cz = (b + 0.5 + (Cells.rand(seed, a, b, 1) - 0.5) * 0.85) * cell;
        // G4d (owner §8): a pillar belongs to the biome at its centre, deep inside it (core margin), and is whole or
        // absent; the old per-column mask test cut pillars at the biome edge into flat-faced slabs and walls
        if (f.cell(a, b, 3, () -> f.maskAt(cx, cz)) < f.p("core_mask", 0.9)) return null;
        double d = Math.sqrt((cx - x) * (cx - x) + (cz - z) * (cz - z));
        double rad = Mth.lerp(Cells.rand(seed, a, b, 3), f.p("min_radius", 7), f.p("max_radius", 22)) * hs();
        if (d > rad * (1.3 + f.p("flare", 0)) + (f.p("flare", 0) > 0 ? 10 : 2)) return null;
        double base = f.cell(a, b, 1, () -> f.heightAt(cx, cz));
        if (f.p("sea", 0) > 0) base = Math.max(base, Landform.sea());
        double top = base + Mth.lerp(Math.pow(Cells.rand(seed, a, b, 4), 1.5), f.p("min_height", 40), f.p("max_height", 300)) * Landform.vs();
        return new double[]{cx, cz, d, top, base, rad};
    }

    /** B10: upper bound of fin tops at column (x, z) given the input height h, or -inf where there are none. */
    static double finsTop(Landform f, double h, double m) {
        if (m <= 0.15) return Double.NEGATIVE_INFINITY;
        return h + f.p("max_height", 80) * Landform.vs() + 1;
    }

    /** Pillar field. G3: every pillar whose reach covers (x, z) counts, not only the nearest cell's: a wide pillar cut
     *  at the Voronoi edge of its cell had flat vertical faces (and between two edges, a flat slab). */
    static double pillars(Landform f, FunctionContext c, double h, double m) {
        if (m <= 0) return -1;
        double x = c.blockX(), y = c.blockY(), z = c.blockZ();
        double cell = f.p("cell", 64) * hs();
        long gx = (long) Math.floor(x / cell), gz = (long) Math.floor(z / cell);
        double best = -1;
        for (long a = gx - 1; a <= gx + 1; a++) for (long b = gz - 1; b <= gz + 1; b++) {
            double[] s = pillarSite(f, a, b, x, z, cell, m);
            if (s != null) best = Math.max(best, pillarDensity(f, a, b, s, x, y, z));
            if (best >= 1) return 1;
        }
        return best;
    }

    private static double pillarDensity(Landform f, long a, long b, double[] s, double x, double y, double z) {
        long seed = f.seed();
        double top = s[3], base = s[4], rad = s[5], sea = Landform.sea();
        if (y > top || y < base - 40) return -1;   // G4d: down into any river cut beside it, so a tower never overhangs a channel
        // G4d (owner §5): horizontal structure: ledges and notches (noise squashed vertically), and necks and
        // shoulders per 10-18 block band of the tower, so no tower is a straight extrusion
        double r = rad * (1.0 + 0.10 * f.noise.getValue(x / 14, y / 5, z / 14));
        double band = (y - base) / (10 + 8 * Cells.rand(seed, a, b, 6));
        long bi = (long) Math.floor(band);
        double bf = band - bi, sh0 = Cells.rand(seed, a, b + 31 * bi, 7), sh1 = Cells.rand(seed, a, b + 31 * (bi + 1), 7);
        r *= 1.0 + 0.3 * (Mth.lerp(smooth(0.7, 1.0, bf), sh0, sh1) - 0.5);
        double flare = f.p("flare", 0);                                // karst towers: wider foot, a fillet into the floor
        if (flare > 0) {
            double t = Mth.clamp((y - base) / Math.max(1, top - base), 0, 1);
            r *= 1.0 + flare * (1 - t) * (1 - t);
            if (y < base + 6) r += (base + 6 - y) * 1.2;
        }
        double dome = rad * f.p("dome", 1);
        if (Cells.rand(seed, a, b, 5) < f.p("round", 0.5) && y > top - dome) {
            double k = (y - (top - dome)) / dome;
            r *= Math.sqrt(Math.max(0, 1 - k * k));
        }
        double und = f.p("undercut", 0);
        if (und > 0) {
            double dy = Math.abs(y - (sea + 1));
            if (dy < 4) r -= und * (1 - dy / 4);
        }
        return Mth.clamp((r - s[2]) / 1.5, -1, 1);
    }

    // ---------------------------------------------------------------- flattened valley floors (karst plains)
    /** Squashes the relief towards a floor {@code floor} blocks above sea level, keeping {@code keep} of it. */
    static double flatten(Landform f, FunctionContext c, double h, double m) {
        if (m <= 0 || h < Landform.sea() + 1) return h;
        double x = c.blockX(), z = c.blockZ();
        double floor = Landform.sea() + f.p("floor", 6) * Landform.vs() + f.p("relief", 3) * n(f, x / 300, z / 300);
        double target = Math.max(Landform.sea() + 1, floor + (h - floor) * f.p("keep", 0.2));
        return h + (target - h) * m;
    }

    // ---------------------------------------------------------------- sandstone fins and arches (3D)
    /**
     * Parallel walls of rock (fins) along one direction per world, broken into segments, with rounded tops and
     * ends; some segments have an arch (an elliptical hole) cut through them. Density +1 inside rock, -1 outside.
     */
    static double fins(Landform f, FunctionContext c, double h, double m) {
        if (m <= 0.15) return -1;
        double x = c.blockX(), y = c.blockY(), z = c.blockZ(), hs = hs(), v3 = Landform.vs();
        long seed = f.seed();
        double ang = (seed & 1023) / 1024.0 * Math.PI;
        double ca = Math.cos(ang), sa = Math.sin(ang);
        double wob = f.p("wobble", 14) * hs;
        double u = x * ca + z * sa, v = -x * sa + z * ca + wob * n2(f, x / 260, z / 260);
        double sp = f.p("spacing", 34) * hs, len = f.p("length", 150) * hs;
        long k = (long) Math.floor(v / sp);
        double best = -1;
        for (long kk = k - 1; kk <= k + 1; kk++) {
            double v0 = (kk + 0.5 + (Cells.rand(seed, kk, 7, 0) - 0.5) * 0.5) * sp;
            double off = Cells.rand(seed, kk, 7, 1) * len;               // segments of neighbouring fins are staggered
            long j = (long) Math.floor((u - off) / len);
            if (Cells.rand(seed, kk, j, 2) > f.p("chance", 0.7) * smooth(0.15, 0.6, m)) continue;
            double s0 = j * len + off, sl = len * Mth.lerp(Cells.rand(seed, kk, j, 3), 0.45, 0.85);
            double us = u - s0 - (len - sl) / 2;                           // 0..sl along the segment
            if (us < -2 || us > sl + 2) continue;
            double half = Mth.lerp(Cells.rand(seed, kk, j, 4), f.p("min_width", 3), f.p("max_width", 7)) * hs;
            double tall = Mth.lerp(Cells.rand(seed, kk, j, 5), f.p("min_height", 20), f.p("max_height", 80)) * v3;
            double ends = Math.min(us, sl - us) / Math.max(4, Math.min(tall, sl / 2));
            double top = h + tall * Math.sqrt(Mth.clamp(ends, 0, 1)) * (0.94 + 0.06 * n(f, x / 11, z / 11));
            if (y > top + 1 || y < h - 6) continue;
            double w = half * (1.0 + 0.15 * f.noise.getValue(x / 12, y / 5, z / 12));   // G4d: ledges, not vertical grooves
            double below = top - y;
            if (below < half) w *= Math.sqrt(Math.max(0, below / half));      // rounded crest
            double d = (w - Math.abs(v - v0)) / 2.5;                       // soft: the density is interpolated over 4-block cells
            if (Cells.rand(seed, kk, j, 6) < f.p("arch_chance", 0.35) && tall > 26 * v3) {
                double ua = sl * Mth.lerp(Cells.rand(seed, kk, j, 7), 0.35, 0.65);
                double ra = Math.min(sl * 0.3, tall * 0.7), ha = tall * Mth.lerp(Cells.rand(seed, kk, j, 8), 0.45, 0.65);
                double e = Math.pow((us - ua) / ra, 2) + Math.pow((y - h + 3) / ha, 2);
                d = Math.min(d, (e - 1) * 3);                              // cut the opening
            }
            best = Math.max(best, d);
        }
        return Mth.clamp(best, -1, 1);
    }

    // ---------------------------------------------------------------- sea floors (ocean biomes)
    /**
     * Pulls the sea floor into the depth band {@code floor_lo}..{@code floor_hi} (absolute Y, not scaled), with rolling
     * relief of wavelength {@code wavelength}. Options: {@code terrace} step height (flat reef plateaus),
     * {@code channels} depth of winding channels cut through them, {@code ridges} height of ridge lines,
     * {@code crags} height of rough crag fields, {@code trench} depth of a long narrow trench below the floor
     * (stepped walls of {@code trench_step}), {@code rift} depth of a rift valley along the biome's core.
     */
    static double seabed(Landform f, FunctionContext c, double h, double m) {
        if (m <= 0) return h;
        double x = c.blockX(), z = c.blockZ(), hs = hs();
        double lo = f.p("floor_lo", -100), hi = f.p("floor_hi", -60), wl = f.p("wavelength", 500) * hs;
        double t = Mth.clamp(0.5 + 0.9 * n(f, x / wl, z / wl) + 0.25 * n2(f, x / (wl * 0.3), z / (wl * 0.3)), 0, 1);
        double v = Mth.lerp(t, lo, hi);
        double step = f.p("terrace", 0);
        if (step > 0) v = terrace(v, step, 0.25);
        double ridges = f.p("ridges", 0);
        if (ridges > 0) {
            double rl = com.realterra.worldgen.density.TerrainHeight.ridgeLine(n2(f, x / (wl * 0.8) + 31, z / (wl * 0.8)), 0.12);
            v += ridges * rl * rl;
        }
        double crags = f.p("crags", 0);
        if (crags > 0) {
            double field = smooth(0.1, 0.35, n(f, x / (wl * 1.5) + 90, z / (wl * 1.5)));
            double rough = Math.abs(n2(f, x / 24, z / 24)) + 0.5 * Math.abs(n2(f, x / 9 + 50, z / 9));
            v += crags * field * rough;
        }
        double ch = f.p("channels", 0);
        if (ch > 0) {
            double cl = com.realterra.worldgen.density.TerrainHeight.ridgeLine(n(f, x / (wl * 0.6) + 17, z / (wl * 0.6) - 40), 0.07);
            v -= ch * smooth(0.0, 0.5, cl);
        }
        double trench = f.p("trench", 0);
        if (trench > 0) {
            // a long winding line; the depth below the floor rises in flat steps towards the rim
            double tw = f.p("trench_width", 0.09);
            double d = com.realterra.worldgen.density.TerrainHeight.ridgeLine(n2(f, x / (wl * 4) - 300, z / (wl * 4) + 120), tw);
            double depth = trench * Math.pow(d, 0.6);
            double ts = f.p("trench_step", 0);
            if (ts > 0) depth = terrace(depth, ts, 0.3);
            v -= depth * smooth(0.3, 0.7, m);
        }
        double rift = f.p("rift", 0);
        if (rift > 0) {
            // shoulders rise to floor_hi beside the core; the rift drops `rift` blocks below them where the mask is full
            double core = smooth(0.82, 0.93, m + 0.05 * n2(f, x / 60, z / 60));
            v = Mth.lerp(core, v, hi - rift + 6 * n(f, x / 40, z / 40));
        }
        return h + (v - h) * m;
    }

    // ---------------------------------------------------------------- blue hole shafts
    /** A round vertical shaft from the reef flat down to {@code floor} (see {@link BlueHoles}). */
    static double blueHole(Landform f, FunctionContext c, double h, double m) {
        if (m <= 0) return h;
        double x = c.blockX(), z = c.blockZ();
        BlueHoles.Hole hole = BlueHoles.near(x, z);
        if (hole == null) return h;
        double dx = x - hole.x(), dz = z - hole.z();
        double r = Math.sqrt(dx * dx + dz * dz) * (1.0 + 0.06 * n(f, x / 14, z / 14));
        if (r > hole.radius() + 12) return h;
        final double fx = hole.x(), fz = hole.z();
        double mc = f.cell(Math.floorDiv((long) x, BlueHoles.CELL), Math.floorDiv((long) z, BlueHoles.CELL), 0, () -> f.maskAt(fx, fz));
        if (mc < 0.6) return h;
        double floor = f.p("floor", -300), rim = f.p("rim", Landform.sea() - 13);
        if (r < hole.radius()) return floor;
        // a shallow lip around the mouth
        return Mth.lerp(smooth(hole.radius(), hole.radius() + 12, r), rim - 4, h);
    }
}
