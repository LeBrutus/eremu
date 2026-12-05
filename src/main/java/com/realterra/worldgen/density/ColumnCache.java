package com.realterra.worldgen.density;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * {@code realterra:column_cache}: direct-mapped cache of a 2D function by (x, z), for any context.
 * Vanilla's flat_cache / cache_2d only help inside the chunk being generated; samples from elsewhere (spawn search,
 * river planning, slope and cell lookups, neighbouring archetypes) would otherwise recompute the whole climate and
 * archetype chain. Each seed-wired instance has its own cache.
 */
public final class ColumnCache implements DensityFunction {
    public static final MapCodec<ColumnCache> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").forGetter(ColumnCache::argument)
    ).apply(i, ColumnCache::new));
    public static final KeyDispatchDataCodec<ColumnCache> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    private static final int BITS = 12, SIZE = 1 << BITS, MASK = SIZE - 1;
    /** How many seed wirings have made a fresh cache (diagnostics: should be about one per world). */
    public static final java.util.concurrent.atomic.AtomicInteger WIRINGS = new java.util.concurrent.atomic.AtomicInteger();

    private record Entry(long key, double value) {}

    private final DensityFunction argument;
    /**
     * Direct-mapped table of immutable entries, shared by every copy mapAll makes within one world (only seed wiring,
     * a noise rebinding, starts a new one). Entries are replaced whole, so threads never see a torn key / value.
     */
    private final AtomicReferenceArray<Entry> table;

    /**
     * True once the argument's noises are bound (made by a seed-wiring pass). Later mapAll passes (NoiseChunk builds one
     * per chunk and per single-column height query) do not rebind, so they stop here instead of walking the argument:
     * the argument keeps its plain markers, which compute directly, and this cache does the caching they would.
     */
    private final boolean wired;

    public ColumnCache(DensityFunction argument) { this(argument, new AtomicReferenceArray<>(SIZE), false); }

    private ColumnCache(DensityFunction argument, AtomicReferenceArray<Entry> table, boolean wired) {
        this.argument = argument; this.table = table; this.wired = wired;
    }

    public DensityFunction argument() { return argument; }

    /**
     * Visitor wrapper that notes whether a mapAll pass rebinds any noise. RandomState does (seed wiring); NoiseChunk,
     * which vanilla builds for every chunk and every single-column height query, does not.
     */
    public static final class RebindWatch implements Visitor {
        private final Visitor inner;
        public boolean rebound;
        public RebindWatch(Visitor inner) { this.inner = inner; }
        @Override public DensityFunction apply(DensityFunction f) { return inner.apply(f); }
        @Override public NoiseHolder visitNoise(NoiseHolder n) {
            NoiseHolder r = inner.visitNoise(n);
            if (r != n && !r.equals(n)) rebound = true;
            return r;
        }
    }

    /** Read-only visitor that also descends into wired caches (finding functions in a world's router). */
    public interface Walk extends Visitor {}

    private static boolean isWalk(Visitor v) {
        while (v instanceof RebindWatch w) v = w.inner;
        return v instanceof Walk;
    }

    /** Calls `each` on every function in the tree, wired cache arguments included. */
    public static void walk(DensityFunction root, java.util.function.Consumer<DensityFunction> each) {
        root.mapAll((Walk) f -> { each.accept(f); return f; });
    }

    @Override
    public double compute(FunctionContext ctx) {
        int x = ctx.blockX(), z = ctx.blockZ();
        long key = ((long) x << 32) | (z & 0xFFFFFFFFL);
        int idx = (int) ((key * 0x9E3779B97F4A7C15L) >>> (64 - BITS)) & MASK;
        Entry e = table.get(idx);
        if (e != null && e.key == key) return e.value;
        double v = argument.compute(ctx);
        table.set(idx, new Entry(key, v));
        return v;
    }

    @Override
    public DensityFunction mapAll(Visitor v) {
        if (wired && !isWalk(v)) return v.apply(this);
        RebindWatch w = new RebindWatch(v);
        DensityFunction a = argument.mapAll(w);
        if (w.rebound) WIRINGS.incrementAndGet();
        return v.apply(new ColumnCache(a, w.rebound ? new AtomicReferenceArray<>(SIZE) : table, w.rebound));
    }

    // Equal by argument, so vanilla's wiring and NoiseChunk visitors (which dedup by equals) share one instance, and
    // one cache, for every reference to the same function. The hash is cached: the trees are deep.
    private int hash;

    @Override public boolean equals(Object o) { return o == this || o instanceof ColumnCache c && c.argument.equals(argument); }

    @Override
    public int hashCode() {
        int h = hash;
        if (h == 0) hash = h = 31 * argument.hashCode() + 0x5C0C;
        return h;
    }

    @Override public void fillArray(double[] ds, ContextProvider p) { p.fillAllDirectly(ds, this); }
    @Override public double minValue() { return argument.minValue(); }
    @Override public double maxValue() { return argument.maxValue(); }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
