package com.realterra.worldgen.tree;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.*;

/**
 * Builds one tree as a block map around its trunk base (0,0,0); y below 0 is the part sunk into the ground.
 * Every species follows the spec's build rules: one wood block (bark on all faces) for trunk and branches, bark slabs
 * of the same wood only for tapering, ridges and smoothing curves, full leaf blocks only (main colour plus an optional
 * accent), and every leaf within 6 blocks of wood so leaves decay like vanilla (big crowns get hidden branches inside).
 * <p>
 * Parameters (species params, defaults in brackets): height_min/height_max [8/14], trunk [1] (width; signature
 * styles: trunk_min/trunk_max), lean [degrees, 4], crown_base [fraction of height where leaves start, 0.35],
 * crown_radius [3], flatten [vertical squash of leaf blobs, 0.75], density [leaf fill at blob edges, 0.8],
 * branches_min/branches_max [3/5], branch_angle [degrees above horizontal, 35], branch_length [4], wind [0..1 lean of
 * the whole crown, 0], dead_top [chance, 0], tier [conifer tier spacing, 3], accent_chance [0.2], form [baobab form
 * 0-3, -1 = random], curve [palm bend, 1], fronds_min/fronds_max [7/10], frond_length [8].
 */
public final class TreeBuilder {
    private final TreeSpecies sp;
    private final RandomSource rnd;
    private final long seed;
    private final Set<Long> wood = new HashSet<>();
    private final Map<Long, SlabType> slabs = new HashMap<>();
    private final Set<Long> leaves = new HashSet<>();
    private int top;

    /** The built tree: blocks relative to the trunk base, plus its height and horizontal reach. */
    public record Shape(Map<BlockPos, BlockState> blocks, int height, int reach, int trunkRadius) {}

    private TreeBuilder(TreeSpecies sp, long seed) {
        this.sp = sp;
        this.seed = seed;
        this.rnd = RandomSource.create(seed);
    }

    public static Shape build(TreeSpecies sp, long seed) {
        TreeBuilder b = new TreeBuilder(sp, seed);
        int trunkR = switch (sp.style()) {
            case "conifer" -> b.conifer();
            case "broadleaf" -> b.broadleaf();
            case "umbrella" -> b.umbrella();
            case "jungle" -> b.jungle();
            case "mangrove" -> b.mangrove();
            case "shrub" -> b.shrub();
            case "redwood" -> b.redwood();
            case "dragons_blood" -> b.dragonsBlood();
            case "baobab" -> b.baobab();
            case "palm" -> b.palm();
            case "red_pine" -> b.redPine();
            default -> throw new IllegalArgumentException("unknown tree style " + sp.style());
        };
        return b.finish(trunkR);
    }

    // ------------------------------------------------------------------------------------------------ primitives

    private double p(String k, double d) { return sp.p(k, d); }
    private int irange(String lo, String hi, int dlo, int dhi) {
        int a = (int) p(lo, dlo), b = Math.max(a, (int) p(hi, dhi));
        return a + rnd.nextInt(b - a + 1);
    }
    private double range(double a, double b) { return a + rnd.nextDouble() * (b - a); }

    private void wood(int x, int y, int z) {
        long k = BlockPos.asLong(x, y, z);
        wood.add(k);
        leaves.remove(k);
        slabs.remove(k);
        top = Math.max(top, y);
    }

    private void leaf(int x, int y, int z) {
        long k = BlockPos.asLong(x, y, z);
        if (!wood.contains(k) && !slabs.containsKey(k)) leaves.add(k);
        top = Math.max(top, y);
    }

    private void slab(int x, int y, int z, SlabType t) {
        long k = BlockPos.asLong(x, y, z);
        if (sp.slab().isPresent() && !wood.contains(k) && !slabs.containsKey(k)) { leaves.remove(k); slabs.put(k, t); }
    }

    private boolean isWood(int x, int y, int z) { return wood.contains(BlockPos.asLong(x, y, z)); }

    /** Wood ball of radius r (r below 0.75: one block). */
    private void woodBall(double cx, double cy, double cz, double r) {
        if (r < 0.75) { wood((int) Math.round(cx), (int) Math.round(cy), (int) Math.round(cz)); return; }
        int R = (int) Math.ceil(r);
        for (int dx = -R; dx <= R; dx++) for (int dy = -R; dy <= R; dy++) for (int dz = -R; dz <= R; dz++) {
            int x = (int) Math.round(cx) + dx, y = (int) Math.round(cy) + dy, z = (int) Math.round(cz) + dz;
            double ex = x - cx, ey = y - cy, ez = z - cz;
            if (ex * ex + ey * ey + ez * ez <= r * r + 0.3) wood(x, y, z);
        }
    }

    /** Wood limb from a to b, radius tapering r0 to r1. */
    private void limb(double[] a, double[] b, double r0, double r1) {
        double len = Math.sqrt(sq(b[0] - a[0]) + sq(b[1] - a[1]) + sq(b[2] - a[2]));
        int n = Math.max(1, (int) Math.ceil(len * 2.5));
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            woodBall(Mth.lerp(t, a[0], b[0]), Mth.lerp(t, a[1], b[1]), Mth.lerp(t, a[2], b[2]), Mth.lerp(t, r0, r1));
        }
    }

    /** Ragged leaf ellipsoid. */
    private void blob(double cx, double cy, double cz, double rx, double ry, double rz, double density) {
        int X = (int) Math.ceil(rx) + 1, Y = (int) Math.ceil(ry) + 1, Z = (int) Math.ceil(rz) + 1;
        int bx = (int) Math.round(cx), by = (int) Math.round(cy), bz = (int) Math.round(cz);
        for (int dx = -X; dx <= X; dx++) for (int dy = -Y; dy <= Y; dy++) for (int dz = -Z; dz <= Z; dz++) {
            int x = bx + dx, y = by + dy, z = bz + dz;
            double d = sq((x - cx) / rx) + sq((y - cy) / ry) + sq((z - cz) / rz) + (hash(x, y, z, 1) - 0.5) * 0.45;
            if (d <= 1 && (d < 0.7 || hash(x, y, z, 2) < density)) leaf(x, y, z);
        }
    }

    /** Flat leaf pad: radius r, given thickness, upper layers slightly smaller. */
    private void pad(double cx, int y0, double cz, double r, int thickness, double density) {
        for (int k = 0; k < thickness; k++) {
            double rr = r - k * (thickness > 2 ? 0.8 : 1.2) + (k == 0 ? 0 : 0.2);
            int R = (int) Math.ceil(rr) + 1;
            for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
                int x = (int) Math.round(cx) + dx, z = (int) Math.round(cz) + dz;
                double d = Math.sqrt(sq(x - cx) + sq(z - cz)) / rr + (hash(x, y0 + k, z, 3) - 0.5) * 0.35;
                if (d <= 1 && (d < 0.75 || hash(x, y0 + k, z, 4) < density)) leaf(x, y0 + k, z);
            }
        }
    }

    /** Hidden spokes inside a leaf pad so every leaf stays within reach of wood. */
    private void spokes(double cx, int y, double cz, double r, int n) {
        if (r < 3.5) return;
        double a0 = rnd.nextDouble() * Math.PI * 2;
        for (int i = 0; i < n; i++) {
            double a = a0 + i * Math.PI * 2 / n;
            limb(new double[]{cx, y, cz}, new double[]{cx + Math.cos(a) * (r - 2.5), y, cz + Math.sin(a) * (r - 2.5)}, 0.5, 0.5);
        }
    }

    /** Round or square trunk cross-section of width w (even widths centred on a block corner). */
    private void ring(double cx, int y, double cz, double w) {
        double c = ((int) Math.round(w) % 2 == 0) ? 0.5 : 0.0;
        double r = w / 2;
        int R = (int) Math.ceil(r) + 1;
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
            double ex = dx - c - (cx - Math.floor(cx)), ez = dz - c - (cz - Math.floor(cz));
            if (r <= 0.6 ? (dx == 0 && dz == 0) : ex * ex + ez * ez <= r * r * 1.08 + 0.05)
                wood((int) Math.floor(cx) + dx, y, (int) Math.floor(cz) + dz);
        }
    }

    private static double sq(double v) { return v * v; }

    private double hash(int x, int y, int z, int ch) {
        long h = seed * 0x9E3779B97F4A7C15L + x * 0x632BE59BD9B4E019L + y * 0x85157AF5L + z * 0xC2B2AE3D27D4EB4FL + ch * 0x27D4EB2F165667C5L;
        h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29; h *= 0x94D049BB133111EBL; h ^= h >>> 32;
        return (h & 0xFFFFFF) / (double) 0x1000000;
    }

    private double[] leanOffset(double y, double h, double leanDeg, double az, double power) {
        double off = Math.tan(Math.toRadians(leanDeg)) * h * Math.pow(Math.max(0, y) / h, power);
        return new double[]{Math.cos(az) * off, Math.sin(az) * off};
    }

    /** Straight or leaning trunk from below ground to height h; returns the top centre. */
    private double[] trunk(int h, double w, double leanDeg, double az) {
        double[] o = {0, 0};
        for (int y = -2; y <= h; y++) {
            o = leanOffset(y, h, leanDeg, az, 1.6);
            ring(o[0], y, o[1], w);
        }
        return new double[]{o[0], h, o[1]};
    }

    // ------------------------------------------------------------------------------------------------ generated species

    private int conifer() {
        int h = irange("height_min", "height_max", 10, 18);
        double w = p("trunk", 1), R = p("crown_radius", 3), dens = p("density", 0.85);
        boolean dead = rnd.nextDouble() < p("dead_top", 0);
        double az = rnd.nextDouble() * Math.PI * 2;
        double lean = range(0, p("lean", 3));
        double[] t = trunk(h, w, lean, az);
        int y0 = (int) Math.round(h * p("crown_base", 0.3)), yTop = dead ? h - 3 : h + 1, tier = (int) p("tier", 3);
        for (int y = y0; y <= yTop; y++) {
            double f = (y - y0) / (double) Math.max(1, h + 1 - y0);
            double r = R * Math.pow(1 - f, p("cone_power", 1.0)) + 0.5;
            if (tier > 1 && Math.floorMod(h - y, tier) == tier - 1) r *= 0.68;
            double[] o = leanOffset(Math.min(y, h), h, lean, az, 1.6);
            double cx = o[0], cz = o[1];
            pad(cx, y, cz, Math.max(0.8, r), 1, dens);
            if (r > 3.2 && Math.floorMod(y - y0, 2) == 0) spokes(cx, y, cz, r, 4);
        }
        if (!dead) { leaf((int) Math.round(t[0]), h + 1, (int) Math.round(t[2])); leaf((int) Math.round(t[0]), h + 2, (int) Math.round(t[2])); }
        return (int) Math.ceil(w / 2);
    }

    private int broadleaf() {
        int h = irange("height_min", "height_max", 7, 12);
        double w = p("trunk", 1), R = p("crown_radius", 3), flat = p("flatten", 0.75), dens = p("density", 0.8);
        double az = rnd.nextDouble() * Math.PI * 2, wind = p("wind", 0);
        int fork = Math.max(2, (int) Math.round(h * p("crown_base", 0.45)));
        double[] t = trunk(fork, w, range(0, p("lean", 5)), az);
        double[] tip = {t[0] + Math.cos(az) * wind * 2, h, t[2] + Math.sin(az) * wind * 2};
        limb(t, tip, 0.5, 0.5);
        int n = irange("branches_min", "branches_max", 3, 5);
        double a0 = rnd.nextDouble() * Math.PI * 2;
        for (int i = 0; i < n; i++) {
            double a = a0 + i * Math.PI * 2 / n + range(-0.4, 0.4);
            double el = Math.toRadians(p("branch_angle", 35) + range(-12, 12));
            double L = p("branch_length", 4) * range(0.75, 1.2);
            double sy = Mth.lerp(rnd.nextDouble() * p("stack", 0.5), fork, h * 0.9);
            double f = (sy - fork) / Math.max(1, h - fork);
            double[] s = {Mth.lerp(f, t[0], tip[0]), sy, Mth.lerp(f, t[2], tip[2])};
            double[] e = {s[0] + Math.cos(el) * Math.cos(a) * L + Math.cos(az) * wind * L * 0.6, s[1] + Math.sin(el) * L,
                    s[2] + Math.cos(el) * Math.sin(a) * L + Math.sin(az) * wind * L * 0.6};
            limb(s, e, 0.5, 0.5);
            double rx = R * range(0.7, 1.1);
            blob(e[0], e[1] + rx * flat * 0.3, e[2], rx, Math.max(1.2, rx * flat), rx, dens);
        }
        blob(tip[0], tip[1] + 1, tip[2], R, Math.max(1.4, R * flat), R, dens);
        return (int) Math.ceil(w / 2);
    }

    private int umbrella() {
        int h = irange("height_min", "height_max", 7, 11);
        double R = p("crown_radius", 5), dens = p("density", 0.85), az = rnd.nextDouble() * Math.PI * 2;
        int fork = Math.max(2, (int) Math.round(h * p("crown_base", 0.45)));
        double[] t = trunk(fork, p("trunk", 1), range(0, p("lean", 8)), az);
        int n = irange("branches_min", "branches_max", 2, 3);
        double a0 = rnd.nextDouble() * Math.PI * 2;
        int padY = h;
        for (int i = 0; i < n; i++) {
            double a = a0 + i * Math.PI * 2 / n + range(-0.3, 0.3);
            double el = Math.toRadians(p("branch_angle", 55) + range(-8, 8));
            double L = (h - fork) / Math.sin(el);
            double[] e = {t[0] + Math.cos(el) * Math.cos(a) * L, h, t[2] + Math.cos(el) * Math.sin(a) * L};
            limb(t, e, 0.5, 0.5);
            double r = R * range(0.6, 0.85);
            pad(e[0], padY + 1, e[2], r, 2, dens);
            spokes(e[0], padY + 1, e[2], r, 3);
        }
        pad(t[0], padY + 1, t[2], R * 0.55, 2, dens);
        return 1;
    }

    private int jungle() {
        int h = irange("height_min", "height_max", 16, 28);
        double w = p("trunk", 1), R = p("crown_radius", 5), dens = p("density", 0.85);
        double az = rnd.nextDouble() * Math.PI * 2;
        double[] t = trunk(h, w, range(0, p("lean", 3)), az);
        blob(t[0], h + 1, t[2], R, Math.max(1.5, R * 0.35), R, dens);
        blob(t[0], h + 2.5, t[2], R * 0.7, 1.3, R * 0.7, dens);
        spokes(t[0], h + 1, t[2], R, 4);
        int n = irange("branches_min", "branches_max", 2, 4);
        for (int i = 0; i < n; i++) {
            double a = rnd.nextDouble() * Math.PI * 2, y = h * range(0.55, 0.85), L = range(3, 6);
            double[] s = {t[0] * Math.pow(y / h, 1.6), y, t[2] * Math.pow(y / h, 1.6)};
            double[] e = {s[0] + Math.cos(a) * L, y + L * 0.35, s[2] + Math.sin(a) * L};
            limb(s, e, 0.5, 0.5);
            double r = range(2.4, 3.4);
            blob(e[0], e[1] + 0.6, e[2], r, 1.2, r, dens);
        }
        return (int) Math.ceil(w / 2);
    }

    private int mangrove() {
        int h = irange("height_min", "height_max", 8, 12);
        int rootH = 2 + rnd.nextInt(3);
        double R = p("crown_radius", 3.5), dens = p("density", 0.85);
        for (int y = rootH; y <= h; y++) wood(0, y, 0);
        int n = 4 + rnd.nextInt(4);
        double a0 = rnd.nextDouble() * Math.PI * 2;
        for (int i = 0; i < n; i++) {
            double a = a0 + i * Math.PI * 2 / n + range(-0.3, 0.3), d = range(2.5, 4.5);
            double ys = rootH + rnd.nextInt(3);
            double[] prev = {0, ys, 0};
            for (int k = 1; k <= 10; k++) {           // arched prop root: out and down
                double u = k / 10.0;
                double hd = d * Math.sin(u * Math.PI / 2);
                double[] pt = {Math.cos(a) * hd, Mth.lerp(u * u, ys + 0.8 * (1 - u), -2), Math.sin(a) * hd};
                limb(prev, pt, 0.5, 0.5);
                prev = pt;
            }
        }
        blob(0, h, 0, R, Math.max(1.4, R * 0.5), R, dens);
        blob(range(-1.5, 1.5), h - 1.5, range(-1.5, 1.5), R * 0.75, 1.3, R * 0.75, dens);
        return 1;
    }

    private int shrub() {
        int h = irange("height_min", "height_max", 2, 5);
        double R = p("crown_radius", 2), dens = p("density", 0.85);
        double x = 0, z = 0;
        double ax = Math.cos(rnd.nextDouble() * 6.283), az = Math.sin(rnd.nextDouble() * 6.283);
        for (int y = -2; y <= h; y++) {
            if (y > 0 && rnd.nextDouble() < 0.4) { x += ax; z += az; }
            wood((int) Math.round(x), y, (int) Math.round(z));
        }
        blob(x, h + 0.5, z, R, R * 0.7, R, dens);
        int n = irange("branches_min", "branches_max", 2, 3);
        for (int i = 0; i < n; i++) {
            double a = rnd.nextDouble() * 6.283, L = range(1.5, 3), y = range(1, h);
            double[] e = {Math.cos(a) * L, y + range(0.5, 1.5), Math.sin(a) * L};
            limb(new double[]{0, y, 0}, e, 0.5, 0.5);
            double r = R * range(0.6, 0.9);
            blob(e[0], e[1] + 0.4, e[2], r, r * 0.7, r, dens);
        }
        return 1;
    }

    // ------------------------------------------------------------------------------------------------ signature species

    /** Tapering trunk from a width profile; slabs cap the cells where the trunk narrows. */
    private void profiledTrunk(int h, java.util.function.DoubleUnaryOperator widthAt, double leanDeg, double az, int ribs, double ribDepth) {
        Set<Long> prev = new HashSet<>();
        double a0 = rnd.nextDouble() * Math.PI * 2;
        for (int y = -2; y <= h; y++) {
            double[] o = leanOffset(y, h, leanDeg, az, 1.6);
            double w = widthAt.applyAsDouble(y);
            Set<Long> before = new HashSet<>(wood);
            ring(o[0], y, o[1], w);
            Set<Long> layer = new HashSet<>();
            for (long k : wood) if (BlockPos.getY(k) == y && !before.contains(k)) layer.add(k);
            // bark ridges: offset full blocks in vertical runs just outside the trunk
            if (ribs > 0 && w >= 3) {
                for (int r = 0; r < ribs; r++) {
                    double a = a0 + r * Math.PI * 2 / ribs + Math.sin(y * 0.15 + r) * 0.12;
                    if (hash(r, y / 4, 0, 7) < 0.25) continue;
                    double rr = w / 2 + ribDepth * 0.5;
                    wood((int) Math.floor(o[0] + Math.cos(a) * rr + 0.5), y, (int) Math.floor(o[1] + Math.sin(a) * rr + 0.5));
                }
            }
            // taper: where the last layer reached out further, cap those cells with a bottom slab
            if (y > 0) for (long k : prev) {
                int x = BlockPos.getX(k), z = BlockPos.getZ(k);
                if (!isWood(x, y, z)) slab(x, y, z, SlabType.BOTTOM);
            }
            prev = layer.isEmpty() ? prev : layer;
        }
    }

    private int redwood() {
        int h = irange("height_min", "height_max", 45, 110);
        double wb = range(p("trunk_min", 4), p("trunk_max", 7));
        double az = rnd.nextDouble() * Math.PI * 2, R = p("crown_radius", 4), dens = p("density", 0.85);
        profiledTrunk(h, y -> {
            double f = Math.pow(Math.max(0, y) / (double) h, 0.8);
            double w = Mth.lerp(f, wb, 2.0);
            if (y < 4) w += (4 - Math.max(y, 0)) * 0.9;            // buttress flare
            return w;
        }, range(0, p("lean", 2)), az, 6, 1.0);
        // buttress roots running out from the base
        double a0 = rnd.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 5; i++) {
            double a = a0 + i * Math.PI * 2 / 5 + range(-0.3, 0.3), L = wb / 2 + range(2, 4);
            limb(new double[]{0, 2, 0}, new double[]{Math.cos(a) * L, -1, Math.sin(a) * L}, 0.9, 0.5);
        }
        // bare for the lower 55-65 %, then short thick branches with flat pads 2-3 thick
        int y = (int) Math.round(h * range(0.55, 0.65));
        double cr = R;
        while (y < h - 3) {
            double f = (y - h * 0.55) / (h * 0.45);
            double L = Mth.lerp(f, range(4, 7), range(2, 3.5));
            double a = rnd.nextDouble() * Math.PI * 2;
            double[] s = {0, y, 0};
            double[] e = {Math.cos(a) * L, y + range(-0.5, 2), Math.sin(a) * L};
            limb(s, e, 0.9, 0.5);
            double r = cr * Mth.lerp(f, range(0.8, 1.1), range(0.5, 0.7));
            pad(e[0], (int) Math.round(e[1]), e[2], r, 2 + rnd.nextInt(2), dens);
            y += 2 + rnd.nextInt(3);
        }
        if (rnd.nextDouble() < 0.7) blob(0, h + 1, 0, 2.6, 2.4, 2.6, dens);     // rounded top, else broken
        else slab(0, h + 1, 0, SlabType.BOTTOM);
        return (int) Math.ceil(wb / 2) + 2;
    }

    private int dragonsBlood() {
        double w = range(p("trunk_min", 2), p("trunk_max", 3.4));
        int f = irange("fork_min", "fork_max", 4, 8);
        double az = rnd.nextDouble() * Math.PI * 2, dens = p("density", 0.92);
        profiledTrunk(f, y -> w, range(0, 3), az, 0, 0);
        List<double[]> tips = new ArrayList<>();
        double[] root = {0, f, 0};
        double scale = p("crown_scale", 1.0);
        fork(root, rnd.nextDouble() * Math.PI * 2, Math.PI, 3, w / 2, range(3.2, 4.2) * scale, tips);
        double yb = Double.MAX_VALUE, R = 0, cx = 0, cz = 0;
        for (double[] t : tips) { yb = Math.min(yb, t[1]); cx += t[0] / tips.size(); cz += t[2] / tips.size(); }
        for (double[] t : tips) R = Math.max(R, Math.sqrt(sq(t[0] - cx) + sq(t[2] - cz)));
        R += 2.5;
        int base = (int) Math.round(yb) + 1;
        double thick = range(3, 4.2), dome = range(1.5, 2.6);
        int RR = (int) Math.ceil(R) + 1;
        for (int dx = -RR; dx <= RR; dx++) for (int dz = -RR; dz <= RR; dz++) {
            int x = (int) Math.round(cx) + dx, z = (int) Math.round(cz) + dz;
            double d = Math.sqrt(sq(x - cx) + sq(z - cz)) / R + (hash(x, 0, z, 5) - 0.5) * 0.12;
            if (d > 1) continue;
            int topY = base + (int) Math.round(thick - 1 + dome * (1 - d * d) - (d > 0.85 ? 1 : 0));
            for (int yy = base; yy <= topY; yy++) leaf(x, yy, z);
        }
        // hidden branches inside the crown, from the middle out to every limb tip
        for (double[] t : tips) limb(new double[]{cx, base + 1, cz}, new double[]{t[0], base + 1, t[2]}, 0.5, 0.5);
        for (double[] t : tips) limb(t, new double[]{t[0], base + 1, t[2]}, 0.5, 0.5);
        return (int) Math.ceil(w / 2);
    }

    /** Dragon's blood forking: each limb splits in two at about 45 degrees upward, `depth` times. */
    private void fork(double[] at, double az, double spread, int depth, double r, double len, List<double[]> tips) {
        for (int k = 0; k < 2; k++) {
            double a = az + (k == 0 ? -spread / 2 : spread / 2) + range(-0.2, 0.2);
            double el = Math.toRadians(45 + range(-8, 8));
            double[] e = {at[0] + Math.cos(el) * Math.cos(a) * len, at[1] + Math.sin(el) * len, at[2] + Math.cos(el) * Math.sin(a) * len};
            double r1 = Math.max(0.5, r * 0.62);
            limb(at, e, Math.max(0.5, r * 0.85), r1);
            if (depth > 1) fork(e, a, spread / 2.2, depth - 1, r1, len * 0.8, tips);
            else tips.add(e);
        }
    }

    private int baobab() {
        int form = (int) p("form", -1);
        if (form < 0) form = rnd.nextInt(4);
        final int fm = form;
        int h = fm == 3 ? irange("height_min", "height_max", 18, 25) : irange("height_min", "height_max", 12, 20);
        double wb = range(p("trunk_min", 4), p("trunk_max", 8)) * (fm == 3 ? 0.75 : 1);
        int ht = (int) Math.round(h * (fm == 3 ? 0.88 : 0.78));
        double az = rnd.nextDouble() * Math.PI * 2, dens = p("density", 0.85);
        profiledTrunk(ht, y -> {
            double t = Math.max(0, y) / (double) ht;
            return switch (fm) {
                case 0 -> wb * (0.72 + 0.42 * Math.sin(Math.PI * Math.min(1, t / 0.85)));      // swollen bottle
                case 2 -> wb * (1 + 0.8 * Math.max(0, 1 - y / 4.0)) * (1 - 0.15 * t);          // flared base
                case 3 -> wb * (1 - 0.2 * t);                                                    // tall avenue
                default -> wb * (1 - 0.08 * t);                                                  // straight cylinder
            };
        }, range(0, 2), az, fm == 2 ? 8 : 5, fm == 2 ? 1.6 : 1.0);
        // short stubby limbs at the very top
        int n = 5 + rnd.nextInt(5);
        List<double[]> tips = new ArrayList<>();
        double topR = wb * 0.45;
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n + range(-0.3, 0.3), el = Math.toRadians(range(25, 60)), L = fm == 3 ? range(2, 4) : range(3.5, 7);
            double[] s = {Math.cos(a) * topR * 0.8, ht - 1, Math.sin(a) * topR * 0.8};
            double[] e = {s[0] + Math.cos(el) * Math.cos(a) * L, ht + Math.sin(el) * L, s[2] + Math.cos(el) * Math.sin(a) * L};
            limb(s, e, 0.9, 0.5);
            tips.add(e);
        }
        boolean full = fm != 3 && rnd.nextDouble() < p("full_crown", 0.6);
        double tipR = 0;
        for (double[] t : tips) tipR = Math.max(tipR, Math.sqrt(t[0] * t[0] + t[2] * t[2]));
        double R = full ? Mth.clamp(tipR + range(1.5, 3), 5, 9) : Mth.clamp(tipR + 1, 3, 4.5);
        double thick = full ? range(3, 5) : range(2, 3);
        double yb = Double.MAX_VALUE;
        for (double[] t : tips) yb = Math.min(yb, t[1]);
        int base = (int) Math.round(yb) + 1;
        int RR = (int) Math.ceil(R) + 1;
        for (int dx = -RR; dx <= RR; dx++) for (int dz = -RR; dz <= RR; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz) / R + (hash(dx, 1, dz, 6) - 0.5) * 0.15;
            if (d > 1) continue;
            int topY = base + (int) Math.round((thick - 1) * (1 - 0.6 * d * d));
            for (int y = base; y <= topY; y++) if (hash(dx, y, dz, 8) < (d < 0.8 ? 1 : dens)) leaf(dx, y, dz);
        }
        for (double[] t : tips) limb(t, new double[]{t[0], base + 1, t[2]}, 0.5, 0.5);
        if (full) spokes(0, base + 1, 0, R, 6);
        return (int) Math.ceil(wb * 1.5 / 2);
    }

    private int palm() {
        int h = irange("height_min", "height_max", 10, 20);
        double az = rnd.nextDouble() * Math.PI * 2, bend = range(0.15, 0.45) * p("curve", 1);
        int px = 0, pz = 0;
        for (int y = -2; y <= h; y++) {
            double t = Math.max(0, y) / (double) h;
            double off = bend * h * Math.pow(t, 1.8);
            int x = (int) Math.round(Math.cos(az) * off), z = (int) Math.round(Math.sin(az) * off);
            if (y > 0 && (x != px || z != pz)) {
                // a sideways step: smooth the curve with a bark slab on the lower block
                slab(px, y, pz, SlabType.BOTTOM);
                if (Math.abs(x - px) + Math.abs(z - pz) > 1) wood(x, y - 1, pz);
            }
            wood(x, y, z);
            px = x; pz = z;
        }
        int topX = px, topZ = pz;
        leaf(topX, h + 1, topZ);
        for (Direction d : Direction.Plane.HORIZONTAL) leaf(topX + d.getStepX(), h, topZ + d.getStepZ());
        int n = irange("fronds_min", "fronds_max", 7, 10);
        double a0 = rnd.nextDouble() * Math.PI * 2;
        for (int i = 0; i < n; i++) {
            double a = a0 + i * Math.PI * 2 / n + range(-0.25, 0.25);
            double L = p("frond_length", 8) * range(0.85, 1.2), rise = range(1, 2), droop = p("droop", 4.5);
            double ca = Math.cos(a), sa = Math.sin(a);
            int cx = topX, cy = h + 1, cz = topZ, steps = 0;
            for (int s = 1; s <= (int) Math.round(L); s++) {
                double t = s / L;
                double y = h + 1 + rise * Math.sin(Math.min(1, t * 2.4) * Math.PI / 2) - droop * t * t * (L / 8);
                int tx = topX + (int) Math.round(ca * s), tz = topZ + (int) Math.round(sa * s), ty = (int) Math.round(y);
                // face-connected path, so leaf decay distance runs along the frond
                while (cx != tx || cy != ty || cz != tz) {
                    if (cx != tx) cx += Integer.signum(tx - cx);
                    else if (cz != tz) cz += Integer.signum(tz - cz);
                    else cy += Integer.signum(ty - cy);
                    leaf(cx, cy, cz);
                    if (t < 0.45) leaf(cx + (int) Math.round(-sa), cy, cz + (int) Math.round(ca));    // 2 wide near the crown
                    if (++steps <= 5 && !isWood(cx, cy + 1, cz)) wood(cx, cy - 1, cz);             // hidden frond spine
                }
            }
        }
        return 1;
    }

    private int redPine() {
        int h = irange("height_min", "height_max", 12, 22);
        double w = rnd.nextDouble() < p("thick_chance", 0.35) ? 2 : 1, dens = p("density", 0.9), R = p("crown_radius", 3);
        double az = rnd.nextDouble() * Math.PI * 2, lean = Math.tan(Math.toRadians(range(8, p("lean", 22))));
        double x = 0, z = 0, twist = range(-0.12, 0.12);
        List<double[]> path = new ArrayList<>();
        for (int y = -2; y <= h; y++) {
            if (y > 0) { az += twist + range(-0.05, 0.05); x += Math.cos(az) * lean * 0.8; z += Math.sin(az) * lean * 0.8; }
            ring(x, y, z, w);
            path.add(new double[]{x, y, z});
        }
        int n = irange("branches_min", "branches_max", 3, 6);
        for (int i = 0; i < n; i++) {
            double[] s = path.get(2 + (int) Math.round(h * range(0.45, 0.92)));
            double a = rnd.nextDouble() * Math.PI * 2, L = range(4, 8), el = Math.toRadians(range(0, 15));
            double[] e = {s[0] + Math.cos(el) * Math.cos(a) * L, s[1] + Math.sin(el) * L, s[2] + Math.cos(el) * Math.sin(a) * L};
            limb(s, e, 0.5, 0.5);
            double r = R * range(0.7, 1.15);
            pad(e[0], (int) Math.round(e[1]) + 1, e[2], r, 2, dens);
            spokes(e[0], (int) Math.round(e[1]) + 1, e[2], r, 3);
        }
        double[] tp = path.get(path.size() - 1);
        pad(tp[0], h + 1, tp[2], R * 1.1, 2, dens);
        return (int) Math.ceil(w / 2);
    }

    // ------------------------------------------------------------------------------------------------ finish

    private Shape finish(int trunkR) {
        // smooth diagonal steps in limbs with bark slabs (on top of the lower block, beside the upper one)
        if (sp.slab().isPresent()) {
            List<long[]> add = new ArrayList<>();
            for (long k : wood) {
                int x = BlockPos.getX(k), y = BlockPos.getY(k), z = BlockPos.getZ(k);
                if (y < 3) continue;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    int ax = x + d.getStepX(), az = z + d.getStepZ();
                    if (isWood(ax, y + 1, az) && !isWood(ax, y, az) && !isWood(x, y + 1, z) && hash(x, y, z, 9) < 0.7)
                        add.add(new long[]{x, y + 1, z});
                }
            }
            for (long[] a : add) slab((int) a[0], (int) a[1], (int) a[2], SlabType.BOTTOM);
        }
        // leaf distance to wood through leaves (vanilla decay rule); anything beyond 6 is dropped
        Map<Long, Integer> dist = new HashMap<>();
        ArrayDeque<Long> q = new ArrayDeque<>();
        for (long k : wood) { dist.put(k, 0); q.add(k); }
        while (!q.isEmpty()) {
            long k = q.poll();
            int d = dist.get(k);
            if (d >= 6) continue;
            for (Direction dir : Direction.values()) {
                long m = BlockPos.offset(k, dir);
                if (leaves.contains(m) && !dist.containsKey(m)) { dist.put(m, d + 1); q.add(m); }
            }
        }
        Map<BlockPos, BlockState> out = new HashMap<>();
        BlockState w = sp.wood();
        if (w.hasProperty(net.minecraft.world.level.block.RotatedPillarBlock.AXIS)) w = w.setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.Y);
        int reach = 0, height = 0;
        for (long k : wood) { out.put(BlockPos.of(k), w); }
        double accent = sp.accent().isPresent() ? p("accent_chance", 0.2) : 0;
        for (long k : leaves) {
            Integer d = dist.get(k);
            if (d == null) continue;
            int x = BlockPos.getX(k), y = BlockPos.getY(k), z = BlockPos.getZ(k);
            BlockState l = accent > 0 && hash(x >> 1, y >> 1, z >> 1, 11) < accent ? sp.accent().get() : sp.leaves();
            if (l.hasProperty(LeavesBlock.DISTANCE)) l = l.setValue(LeavesBlock.DISTANCE, d).setValue(LeavesBlock.PERSISTENT, false);
            out.put(BlockPos.of(k), l);
        }
        if (sp.slab().isPresent()) for (var e : slabs.entrySet()) out.put(BlockPos.of(e.getKey()), sp.slab().get().setValue(SlabBlock.TYPE, e.getValue()));
        for (BlockPos p : out.keySet()) { reach = Math.max(reach, Math.max(Math.abs(p.getX()), Math.abs(p.getZ()))); height = Math.max(height, p.getY()); }
        return new Shape(out, height, reach, trunkR);
    }
}
