package com.realterra.worldgen.biome;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.worldgen.density.BiomeCells;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.Optional;
import java.util.stream.Stream;

/**
 * {@code realterra:cells}: the Overworld's surface biomes from the cell layout ({@link CellLayout}), plus vanilla's
 * cave biomes deep underground. The layout is reached through the climate sampler: its temperature function is a
 * {@code realterra:biome_cells}, which carries the world-seeded layout.
 * <p>
 * Borders are dithered: each 4x4 biome cell reads the layout at a point jittered by up to {@code dither} blocks, so
 * across a border the two biomes interleave over about twice that width, and sky, fog, water and grass colours
 * (which vanilla averages over nearby biome cells) change gradually.
 */
public class CellBiomeSource extends BiomeSource {

    public static final MapCodec<CellBiomeSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            RegistryCodecs.homogeneousList(Registries.BIOME).fieldOf("biomes").forGetter(s -> s.biomes),
            Biome.CODEC.optionalFieldOf("deep_dark").forGetter(s -> s.deepDark),
            Biome.CODEC.optionalFieldOf("dripstone_caves").forGetter(s -> s.dripstone),
            Biome.CODEC.optionalFieldOf("lush_caves").forGetter(s -> s.lush),
            Codec.INT.optionalFieldOf("dither", 24).forGetter(s -> s.dither)
    ).apply(i, CellBiomeSource::new));

    private final HolderSet<Biome> biomes;
    private final Optional<Holder<Biome>> deepDark, dripstone, lush;
    private final int dither;
    private volatile Holder<Biome>[] byIndex;
    private volatile Climate.Sampler lastSampler;
    private volatile CellLayout lastLayout;

    public CellBiomeSource(HolderSet<Biome> biomes, Optional<Holder<Biome>> deepDark, Optional<Holder<Biome>> dripstone,
                           Optional<Holder<Biome>> lush, int dither) {
        this.biomes = biomes; this.deepDark = deepDark; this.dripstone = dripstone; this.lush = lush; this.dither = dither;
    }

    @Override protected MapCodec<? extends BiomeSource> codec() { return CODEC; }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.concat(biomes.stream(), Stream.of(deepDark, dripstone, lush).flatMap(Optional::stream)).distinct();
    }

    @SuppressWarnings("unchecked")
    private Holder<Biome>[] table() {
        Holder<Biome>[] t = byIndex;
        if (t != null) return t;
        var list = CellLayout.CONFIG.biomes;
        t = new Holder[list.size()];
        for (Holder<Biome> h : biomes) {
            String id = h.unwrapKey().map(k -> k.location().toString()).orElse("");
            int k = CellLayout.index(id);
            if (k >= 0) t[k] = h;
        }
        for (int k = 0; k < t.length; k++)
            if (t[k] == null) throw new IllegalStateException("realterra:cells biome list lacks " + list.get(k).id);
        return byIndex = t;
    }

    /** The seeded layout behind this sampler (cached; other samplers, such as a substituted one, fall back to the last). */
    public CellLayout layout(Climate.Sampler sampler) {
        if (sampler == lastSampler && lastLayout != null) return lastLayout;
        // B10: with one world seed loaded there is one layout; C2ME and NoiseChunk make a new sampler per chunk, and
        // walking the climate tree for each of them was a large share of chunk time
        CellLayout only = CellLayout.last();
        if (only != null) return only;
        CellLayout[] found = new CellLayout[1];
        com.realterra.worldgen.density.ColumnCache.walk(sampler.temperature(), f -> {
            if (found[0] == null && f instanceof BiomeCells c) found[0] = c.layout();
        });
        CellLayout l = found[0] != null ? found[0] : CellLayout.last();
        if (l != null) { lastLayout = l; lastSampler = sampler; }
        return l;
    }

    private static double rnd(long a, long b, long salt) {
        long h = a * 0x9E3779B97F4A7C15L ^ b * 0xC2B2AE3D27D4EB4FL ^ salt;
        h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 27; h *= 0x94D049BB133111EBL; h ^= h >>> 31;
        return (h >>> 11) * 0x1.0p-53;
    }

    @Override
    public Holder<Biome> getNoiseBiome(int qx, int qy, int qz, Climate.Sampler sampler) {
        int x = (qx << 2) + 2, y = qy << 2, z = (qz << 2) + 2;
        Holder<Biome> cave = cave(x, y, z, sampler);
        return cave != null ? cave : surfaceBiome(x, z, sampler);
    }

    /** The biome at a block, without the 4x4 border dither (for surface rules, which dither finer themselves). */
    public Holder<Biome> blockBiome(int x, int y, int z, Climate.Sampler sampler) {
        return blockBiome(x, y, z, x, z, sampler);
    }

    /**
     * The biome of the cell at (x, z), with land or sea decided at (hx, hz): a surface rule jittering its lookup
     * across a coast must not take the ocean's biome for a land column (or the reverse).
     */
    public Holder<Biome> blockBiome(int x, int y, int z, int hx, int hz, Climate.Sampler sampler) {
        Holder<Biome> cave = cave(hx, y, hz, sampler);
        if (cave != null) return cave;
        CellLayout l = layout(sampler);
        Holder<Biome>[] t = table();
        if (l == null) return t[0];
        double h = l.height.compute(new DensityFunction.SinglePointContext(hx, 0, hz));
        int b = l.biome(x, z, h, 0, new CellLayout.Hit()).biome;
        return t[b < 0 ? 0 : b];
    }

    /**
     * Vanilla's cave biomes, 25 blocks or more under the final terrain (G4: was the base height, which put them on
     * the surface where landforms or the relief envelope lower the ground). Null above them.
     */
    private Holder<Biome> cave(int x, int y, int z, Climate.Sampler sampler) {
        CellLayout l = layout(sampler);
        if (l == null) return null;
        DensityFunction.SinglePointContext at = new DensityFunction.SinglePointContext(x, y, z);
        // G4: depth under the final terrain (the router's depth, from SurfaceLattice), not the base height: the
        // relief envelope, terraces and flattened biomes sit well below the base height, and cave biomes measured
        // from it reached the surface there (deep dark on the Thai and Mu Cang Chai terraces)
        // the climate tests first (cheap): most places allow no cave biome at all, and the height is the whole
        // chain, cold where structure checks and Streams Reflowing ask far from generated chunks (G4a speed)
        double e = sampler.erosion().compute(at);
        boolean dark = e < -0.375 && deepDark.isPresent(), wet = e > 0.62 && lush.isPresent();
        double c = dark || wet || !dripstone.isPresent() ? Double.NaN : sampler.continentalness().compute(at);
        boolean drip = c > 0.8;
        if (!dark && !wet && !drip) return null;
        double depth = (SurfaceLattice.surface(l, x, z, sampler) - y) / 128.0;   // the router's depth = (height - y) / 128
        if (depth <= 0.2) return null;
        if (depth > 1.05 && dark) return deepDark.get();
        if (depth < 0.9) {
            if (Double.isNaN(c)) c = sampler.continentalness().compute(at);
            if (c > 0.8 && dripstone.isPresent()) return dripstone.get();
            if (wet) return lush.get();
        }
        return null;
    }

    /**
     * Fast /locate (Round 2: biomes are 2,000-4,000 blocks across, so vanilla's 6,400-block grid search misses most of
     * them): walk the cells nearest first and test points in and around each matching one. Up to 40,000 blocks.
     * Null if none found (the caller then runs vanilla's search).
     */
    public com.mojang.datafixers.util.Pair<net.minecraft.core.BlockPos, Holder<Biome>> locate(net.minecraft.core.BlockPos origin,
            java.util.function.Predicate<Holder<Biome>> want, Climate.Sampler sampler) {
        CellLayout l = layout(sampler);
        if (l == null) return null;
        Holder<Biome>[] t = table();
        var cands = l.locateCandidates(origin.getX(), origin.getZ(), 40000, b -> want.test(t[b]));
        double step = l.landSpacing() * 0.12;
        for (double[] c : cands) {
            for (int k = 0; k < 25; k++) {
                // a spiral of points around the candidate (a land cell's site may lie in the sea, and the reverse)
                double a = k * 2.39996, r = step * Math.sqrt(k);
                int x = (int) Math.floor(c[0] + r * Math.cos(a)), z = (int) Math.floor(c[1] + r * Math.sin(a));
                Holder<Biome> b = surfaceBiome(x, z, sampler);
                if (want.test(b)) {
                    int y = (int) Math.max(63, l.height.compute(new DensityFunction.SinglePointContext(x, 0, z)));
                    return com.mojang.datafixers.util.Pair.of(new net.minecraft.core.BlockPos(x, y, z), b);
                }
            }
        }
        return null;
    }

    @Override
    public com.mojang.datafixers.util.Pair<net.minecraft.core.BlockPos, Holder<Biome>> findClosestBiome3d(net.minecraft.core.BlockPos origin,
            int radius, int hStep, int vStep, java.util.function.Predicate<Holder<Biome>> want, Climate.Sampler sampler, net.minecraft.world.level.LevelReader level) {
        var f = locate(origin, want, sampler);
        return f != null ? f : super.findClosestBiome3d(origin, radius, hStep, vStep, want, sampler, level);
    }

    private record Col(long key, Holder<Biome> biome) {}
    /** Surface biome per 4x4 column: a column is asked once per 4 blocks of height (and /locate asks 24 heights). */
    private final java.util.concurrent.atomic.AtomicReferenceArray<Col> cols = new java.util.concurrent.atomic.AtomicReferenceArray<>(1 << 14);

    /** The surface biome of column (x, z), dithered. */
    public Holder<Biome> surfaceBiome(int x, int z, Climate.Sampler sampler) {
        CellLayout l = layout(sampler);
        Holder<Biome>[] t = table();
        if (l == null) return t[0];
        long key = ((long) (x >> 2) << 32) ^ ((z >> 2) & 0xFFFFFFFFL) ^ l.seed;
        int idx = (int) ((key * 0x9E3779B97F4A7C15L) >>> 50);
        Col c = cols.get(idx);
        if (c != null && c.key == key) return c.biome;
        Holder<Biome> b = compute(l, t, x, z);
        cols.set(idx, new Col(key, b));
        return b;
    }

    private Holder<Biome> compute(CellLayout l, Holder<Biome>[] t, int x, int z) {
        double h = l.height.compute(new DensityFunction.SinglePointContext(x, 0, z));
        long qx = x >> 2, qz = z >> 2;
        double jx = (rnd(qx, qz, 0x5DEECE66DL) * 2 - 1) * dither, jz = (rnd(qx, qz, 0x2545F491L) * 2 - 1) * dither;
        // land or sea is decided at the column itself, the cell at the jittered point
        int b = l.biome(x + jx, z + jz, h, 0, new CellLayout.Hit()).biome;
        return t[b < 0 ? 0 : b];
    }
}
