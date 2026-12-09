package com.realterra.worldgen;

import net.minecraft.world.level.levelgen.RandomState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * B10: memo of {@code getBaseHeight} answers for RealTerra's router. Streams Reflowing plans its watersheds over
 * overlapping plates and asks for the same columns many times; structures and spawn search repeat queries too. The
 * answer is a pure function of (random state, heightmap type, x, z), so it is kept in 32 x 32 tiles of ints per
 * heightmap type. The store is dropped as a whole past MAX tiles (like ColumnCache's tiles).
 */
public final class BaseHeightCache {
    private BaseHeightCache() {}
    static final int T = 32, MAX = 8192;                 // 8192 tiles x 4 KB = 32 MB per heightmap type at most
    public static final int EMPTY = Integer.MIN_VALUE;
    private static volatile RandomState owner;
    private static final Map<Long, int[]>[] STORES = newStores();
    public static final AtomicLong CALLS = new AtomicLong(), HITS = new AtomicLong();

    @SuppressWarnings("unchecked")
    private static Map<Long, int[]>[] newStores() {
        Map<Long, int[]>[] s = new Map[16];
        for (int i = 0; i < s.length; i++) s[i] = new ConcurrentHashMap<>();
        return s;
    }

    private static Map<Long, int[]> store(RandomState state, int type) {
        if (owner != state) synchronized (BaseHeightCache.class) {
            if (owner != state) { for (Map<Long, int[]> m : STORES) m.clear(); owner = state; }
        }
        return STORES[type & 15];
    }

    private static long key(int x, int z) { return ((long) (x >> 5) << 32) ^ ((z >> 5) & 0xffffffffL); }

    /** The cached answer, or {@link #EMPTY}. */
    public static int get(RandomState state, int type, int x, int z) {
        long c = CALLS.incrementAndGet();
        if ((c & ((1 << 22) - 1)) == 0)
            com.realterra.RealTerra.LOGGER.info("RealTerra: getBaseHeight memo {} calls, {} hits", c, HITS.get());
        int[] t = store(state, type).get(key(x, z));
        if (t == null) return EMPTY;
        int v = t[(x & 31) << 5 | (z & 31)];
        if (v != EMPTY) HITS.incrementAndGet();
        return v;
    }

    public static void put(RandomState state, int type, int x, int z, int value) {
        Map<Long, int[]> m = store(state, type);
        if (m.size() > MAX) m.clear();
        int[] t = m.computeIfAbsent(key(x, z), k -> { int[] a = new int[T * T]; java.util.Arrays.fill(a, EMPTY); return a; });
        t[(x & 31) << 5 | (z & 31)] = value;              // int writes are atomic; racing writers store the same value
    }
}
