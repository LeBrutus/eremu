package com.realterra.worldgen.density.archetype;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.config.RealTerraConfig;
import com.realterra.worldgen.TerrainConstants;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.EnumMap;
import java.util.Map;

/**
 * Landform archetypes (spec "Terrain shaping"). Each {@link Kind} is registered as its own density function type,
 * e.g. {@code realterra:dunes}. All share the fields:
 * <ul>
 * <li>{@code input}: the 2D height (blocks) they modify; the 2D kinds return a new height</li>
 * <li>{@code mask}: 0..1 cell mask of the biomes that use the archetype ({@code realterra:cell_mask})</li>
 * <li>{@code noise}, {@code noise2}: world-seeded noises for shape variation (also seed the cell hashes)</li>
 * <li>{@code params}: named numbers; heights above sea level are designed at verticalScale 2.5 and scaled with it</li>
 * </ul>
 * {@link Kind#PILLARS} and {@link Kind#FINS} are 3D: they return a density (+1 inside a pillar, -1 outside) to combine with max.
 */
public final class Landform implements DensityFunction, com.realterra.worldgen.density.Solid3D {

    public enum Kind {
        PLATEAU_CANYON("plateau_canyon", Shapes::plateauCanyon),
        DUNES("dunes", Shapes::dunes),
        U_VALLEY("u_valley", Shapes::uValley),
        CONES("cones", Shapes::cones),
        DOMES("domes", Shapes::domes),
        TOWERS("towers", Shapes::towers),
        CONTOUR_TERRACES("contour_terraces", Shapes::contourTerraces),
        GORGE("gorge", Shapes::gorge),
        ATOLL("atoll", Shapes::atoll),
        ICE_SHELF("ice_shelf", Shapes::iceShelf),
        PILLARS("pillars", Shapes::pillars),
        FINS("fins", Shapes::fins),
        FLATTEN("flatten", Shapes::flatten),
        SEABED("seabed", Shapes::seabed),
        BLUE_HOLE("blue_hole", Shapes::blueHole),
        // round 2 B7; appended so earlier kinds keep their ordinal (it seeds their cells)
        ROCK_HILLS("rock_hills", Shapes::rockHills),
        OASIS("oasis", Shapes::oasis),
        // G3: Malagasy lavaka gullies (appended: earlier kinds keep their ordinal)
        LAVAKA("lavaka", Shapes::lavaka);

        public boolean is3d() { return this == PILLARS || this == FINS; }

        public final String id;
        final Shape shape;
        Kind(String id, Shape shape) { this.id = id; this.shape = shape; }
    }

    @FunctionalInterface
    interface Shape { double apply(Landform f, FunctionContext ctx, double h, double m); }

    private static final Map<Kind, MapCodec<Landform>> MAP_CODECS = new EnumMap<>(Kind.class);
    private static final Map<Kind, KeyDispatchDataCodec<Landform>> CODECS = new EnumMap<>(Kind.class);

    /** The codec registered for a kind (same instance as {@link #codec()} returns). */
    public static MapCodec<Landform> mapCodec(Kind kind) { return MAP_CODECS.get(kind); }

    private static MapCodec<Landform> buildCodec(Kind kind) {
        return RecordCodecBuilder.mapCodec(i -> i.group(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("input").forGetter(f -> f.input),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("mask").forGetter(f -> f.mask),
                NoiseHolder.CODEC.fieldOf("noise").forGetter(f -> f.noise),
                NoiseHolder.CODEC.fieldOf("noise2").forGetter(f -> f.noise2),
                Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("params", Map.of()).forGetter(f -> f.params)
        ).apply(i, (in, mk, n, n2, p) -> new Landform(kind, in, mk, n, n2, p)));
    }

    static {
        for (Kind k : Kind.values()) {
            MAP_CODECS.put(k, buildCodec(k));
            CODECS.put(k, KeyDispatchDataCodec.of(MAP_CODECS.get(k)));
        }
    }

    final Kind kind;
    final DensityFunction input, mask;
    final NoiseHolder noise, noise2;
    final Map<String, Double> params;
    private long seed;
    private boolean seeded;
    /** Per-thread cache of per-cell values (centre mask, centre height) for the cell-based kinds. */
    private record CellEntry(long key, double value) {}
    /** Per-cell values (centre masks, centre heights), shared by the copies within one world; see ColumnCache. */
    private final java.util.concurrent.atomic.AtomicReferenceArray<CellEntry> cellCache;

    private static java.util.concurrent.atomic.AtomicReferenceArray<CellEntry> newCellCache() {
        return new java.util.concurrent.atomic.AtomicReferenceArray<>(4096);
    }

    public Landform(Kind kind, DensityFunction input, DensityFunction mask, NoiseHolder noise, NoiseHolder noise2, Map<String, Double> params) {
        this(kind, input, mask, noise, noise2, params, newCellCache());
    }

    private Landform(Kind kind, DensityFunction input, DensityFunction mask, NoiseHolder noise, NoiseHolder noise2, Map<String, Double> params,
                     java.util.concurrent.atomic.AtomicReferenceArray<CellEntry> cellCache) {
        this.kind = kind; this.input = input; this.mask = mask; this.noise = noise; this.noise2 = noise2; this.params = params;
        this.fastParams = new java.util.IdentityHashMap<>();
        params.forEach((k, val) -> fastParams.put(k.intern(), val));
        this.cellCache = cellCache;
    }

    public Kind kind() { return kind; }
    public DensityFunction input() { return input; }
    public DensityFunction mask() { return mask; }

    /**
     * G4d speed: every caller passes a string literal (interned), so the lookup is by identity on interned keys: no
     * String hashing or equals per call (the HashMap lookup was over 1% of chunk generation time).
     */
    double p(String key, double def) {
        Double v = fastParams.get(key);
        return v == null ? def : v;
    }

    private final java.util.IdentityHashMap<String, Double> fastParams;

    /** Vertical exaggeration relative to the design value 2.5. */
    static double vs() { return RealTerraConfig.get().verticalScale / 2.5; }

    static double sea() { return TerrainConstants.SEA_LEVEL; }

    long seed() {
        if (!seeded) { seed = Cells.seedFrom(noise, kind.ordinal() + 1); seeded = true; }
        return seed;
    }

    /** Cached per-cell value (channel 0..7) computed by fn when missing. */
    double cell(long ix, long iz, int channel, java.util.function.DoubleSupplier fn) {
        long key = (ix * 0x9E3779B1L + iz) * 8 + channel;
        int idx = (int) ((key * 0x9E3779B97F4A7C15L) >>> 52);
        CellEntry e = cellCache.get(idx);
        if (e != null && e.key == key) return e.value;
        double v = fn.getAsDouble();
        cellCache.set(idx, new CellEntry(key, v));
        return v;
    }

    double maskAt(double x, double z) { return mask.compute(new SinglePointContext((int) x, 0, (int) z)); }
    /** For {@link Kind#ROCK_HILLS}: the height the hills add at a column (0 away from them; the input height is not
     *  evaluated, so a hill shape under the sea also counts). */
    /** For {@link Kind#LAVAKA}: 0..1, how much this column is in a gully ({@code fan} false, walls and a 2-block rim
     *  included) or on the sediment fan below one ({@code fan} true). */
    /** For {@link Kind#CONTOUR_TERRACES}: the exact (not interpolated) terrace height at a column, or NaN outside
     *  the full-strength mask. The terrain density is interpolated over 4-block cells, which bends every 3-block step
     *  onto the cell grid; the paddy feature uses this to put each column back on its tread. */
    public double terraceTarget(FunctionContext c) {
        double m = mask.compute(c);
        if (m < 0.98) return Double.NaN;
        return Shapes.contourTerraces(this, c, input.compute(c), 1.0);
    }

    public double lavakaPart(FunctionContext c, boolean fan) {
        double m = mask.compute(c);
        if (m <= 0) return 0;
        double[] g = Shapes.lavakaAt(this, c.blockX(), c.blockZ());
        return m * (fan ? g[2] : g[1]);
    }

    public double rockHillBump(FunctionContext c) {
        return Shapes.rockHillBump(this, c, mask.compute(c));
    }

    /** For {@link Kind#OASIS}: the oasis mask (1 over a pool, 0 away from oases) at a column. */
    public double oasisMask(FunctionContext c) {
        return Shapes.oasis(this, c, input.compute(c), mask.compute(c), true);
    }

    /** B10: for 3D kinds, the highest Y their rock can reach at a column (-inf where none); NaN for 2D kinds. */
    @Override
    public double topBound(int x, int z) {
        var c = new SinglePointContext(x, 0, z);
        return switch (kind) {
            case PILLARS -> Shapes.pillarsTop(this, x, z, mask.compute(c));
            case FINS -> Shapes.finsTop(this, input.compute(c), mask.compute(c));
            default -> Double.NaN;
        };
    }

    /** B10: true for the karst tower / pillar kind (its topBound is the tower top inside the tower footprint). */
    @Override
    public boolean isPillars() { return kind == Kind.PILLARS; }

    double heightAt(double x, double z) { return input.compute(new SinglePointContext((int) x, 0, (int) z)); }

    @Override
    public double compute(FunctionContext ctx) {
        double m = mask.compute(ctx);
        double h = input.compute(ctx);
        return kind.shape.apply(this, ctx, h, m);
    }

    // Equal by content (see ColumnCache): vanilla's visitors dedup by equals. Hash cached: the chain is deep.
    private int hash;

    @Override
    public boolean equals(Object o) {
        return o == this || o instanceof Landform l && l.kind == kind && l.input.equals(input) && l.mask.equals(mask)
                && l.noise.equals(noise) && l.noise2.equals(noise2) && l.params.equals(params);
    }

    @Override
    public int hashCode() {
        int h = hash;
        if (h == 0) hash = h = java.util.Objects.hash(kind, input, mask, noise, noise2, params);
        return h;
    }

    @Override public void fillArray(double[] ds, ContextProvider p) { p.fillAllDirectly(ds, this); }

    @Override
    public DensityFunction mapAll(Visitor v) {
        var w = new com.realterra.worldgen.density.ColumnCache.RebindWatch(v);
        DensityFunction in = input.mapAll(w), mk = mask.mapAll(w);
        NoiseHolder n = w.visitNoise(noise), n2 = w.visitNoise(noise2);
        // per-cell values (centre masks and heights) stay valid for every copy within one world
        return v.apply(new Landform(kind, in, mk, n, n2, params, w.rebound ? newCellCache() : cellCache));
    }

    @Override public double minValue() { return kind.is3d() ? -1 : TerrainConstants.MIN_Y; }
    @Override public double maxValue() { return kind.is3d() ? 1 : TerrainConstants.MIN_Y + TerrainConstants.HEIGHT; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODECS.get(kind); }

    static double smooth(double e0, double e1, double v) {
        double t = Mth.clamp((v - e0) / (e1 - e0), 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }
}
