package com.realterra.worldgen.biome;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.RealTerra;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * {@code realterra:sub_biomes}: wraps the Overworld biome source and swaps in small sub-biomes by rule, first match wins.
 * <ul>
 * <li>{@code pools}: inside a host biome, the patch around each pool of a {@link HotSprings} set (hot springs, brine pools)</li>
 * <li>{@code shallow}: inside a host biome, where the terrain surface is at least {@code min_surface} (atoll lagoons)</li>
 * <li>{@code drowned}: inside a host biome, where the terrain surface is below {@code min_surface} (land biomes under the sea)</li>
 * <li>{@code cells}: inside a host biome, every warped hexagonal cell of colour {@code colour} (1 or 2; colour 0 keeps
 * the host). With three colours no two cells of one colour touch, so each patch is one cell, about {@code cell} blocks
 * across. Splits regions where every climate parameter sits near its extreme (the deep-polar land).</li>
 * <li>{@code river}: inside a host biome, over the rivers and lakes of the river network (river biomes)</li>
 * <li>{@code layer}: anywhere between {@code min_y} and {@code max_y} at least {@code min_depth} blocks below the surface
 * (the giant cavern layer's cave biome)</li>
 * </ul>
 * The surface height is read back from the sampler's depth parameter (realterra:overworld/depth = (height - y) / 128).
 */
public class SubBiomeSource extends BiomeSource {

    public record Rule(String kind, Optional<HolderSet<Biome>> host, Holder<Biome> biome, String pools, int minSurface,
                       int minY, int maxY, int minDepth, int cell, int colour) {
        public static final Codec<Rule> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("kind").forGetter(Rule::kind),
                RegistryCodecs.homogeneousList(Registries.BIOME).optionalFieldOf("host").forGetter(Rule::host),
                Biome.CODEC.fieldOf("biome").forGetter(Rule::biome),
                Codec.STRING.optionalFieldOf("pools", "hot_springs").forGetter(Rule::pools),
                Codec.INT.optionalFieldOf("min_surface", 0).forGetter(Rule::minSurface),
                Codec.INT.optionalFieldOf("min_y", 0).forGetter(Rule::minY),
                Codec.INT.optionalFieldOf("max_y", 0).forGetter(Rule::maxY),
                Codec.INT.optionalFieldOf("min_depth", 0).forGetter(Rule::minDepth),
                Codec.INT.optionalFieldOf("cell", 2400).forGetter(Rule::cell),
                Codec.INT.optionalFieldOf("colour", 1).forGetter(Rule::colour)
        ).apply(i, Rule::new));

        boolean hosts(Holder<Biome> b) { return host.isEmpty() || host.get().contains(b); }
    }

    public static final MapCodec<SubBiomeSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("parent").forGetter(s -> s.parent),
            Rule.CODEC.listOf().fieldOf("rules").forGetter(s -> s.rules)
    ).apply(i, SubBiomeSource::new));

    private final BiomeSource parent;
    private final List<Rule> rules;

    public SubBiomeSource(BiomeSource parent, List<Rule> rules) { this.parent = parent; this.rules = rules; }

    public BiomeSource parent() { return parent; }

    /** /locate: the cell layout's fast search for the parent's biomes, vanilla's search for the sub-biomes. */
    @Override
    public com.mojang.datafixers.util.Pair<net.minecraft.core.BlockPos, Holder<Biome>> findClosestBiome3d(net.minecraft.core.BlockPos origin,
            int radius, int hStep, int vStep, java.util.function.Predicate<Holder<Biome>> want, Climate.Sampler sampler, net.minecraft.world.level.LevelReader level) {
        if (parent instanceof CellBiomeSource cells) {
            var f = cells.locate(origin, want, sampler);
            if (f != null) return f;
        }
        return super.findClosestBiome3d(origin, radius, hStep, vStep, want, sampler, level);
    }

    @Override protected MapCodec<? extends BiomeSource> codec() { return CODEC; }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.concat(parent.possibleBiomes().stream(), rules.stream().map(Rule::biome)).distinct();
    }

    /** The world key for {@link SurfaceLattice}: the parent's cell layout, else the sampler (no sharing). */
    private Object world(Climate.Sampler sampler) {
        Object w = parent instanceof CellBiomeSource c ? c.layout(sampler) : null;
        return w != null ? w : sampler;
    }

    /** Final surface height near column (qx, qz) for deep layers (G4a: the shared lattice, see SurfaceLattice). */
    private double surface(int qx, int qz, Climate.Sampler sampler) {
        return SurfaceLattice.surface(world(sampler), (qx << 2) + 2, (qz << 2) + 2, sampler);
    }

    /** Whether the final surface of column (qx, qz) is at least {@code level} (exact where the lattice is unsure). */
    private boolean surfaceAtLeast(int qx, int qz, double level, Climate.Sampler sampler) {
        return SurfaceLattice.atLeast(world(sampler), (qx << 2) + 2, (qz << 2) + 2, level, sampler);
    }

    @Override
    public Holder<Biome> getNoiseBiome(int qx, int qy, int qz, Climate.Sampler sampler) {
        return resolve(qx, qy, qz, (qx << 2) + 2, (qz << 2) + 2, false, sampler);
    }

    /**
     * The biome at a block rather than a 4x4 biome cell, without the cell source's border dither: surface rules
     * dither ground cover themselves, finer than 4x4 squares.
     */
    public Holder<Biome> blockBiome(int x, int y, int z, Climate.Sampler sampler) {
        return resolve(x >> 2, y >> 2, z >> 2, x, z, true, x, z, sampler);
    }

    /** blockBiome at (x, z) with land or sea decided at (hx, hz) (see CellBiomeSource). */
    public Holder<Biome> blockBiome(int x, int y, int z, int hx, int hz, Climate.Sampler sampler) {
        return resolve(x >> 2, y >> 2, z >> 2, x, z, true, hx, hz, sampler);
    }

    private Holder<Biome> resolve(int qx, int qy, int qz, int x, int z, boolean exact, Climate.Sampler sampler) {
        return resolve(qx, qy, qz, x, z, exact, x, z, sampler);
    }

    private Holder<Biome> resolve(int qx, int qy, int qz, int x, int z, boolean exact, int hx, int hz, Climate.Sampler sampler) {
        int y = qy << 2;
        for (Rule r : rules) {
            if (r.kind.equals("layer") && y >= r.minY && y <= r.maxY && surface(qx, qz, sampler) - y >= r.minDepth) return r.biome;
        }
        Holder<Biome> b = exact && parent instanceof CellBiomeSource c ? c.blockBiome(x, y, z, hx, hz, sampler) : parent.getNoiseBiome(qx, qy, qz, sampler);
        for (Rule r : rules) {
            switch (r.kind) {
                case "pools" -> {
                    if (r.hosts(b) && HotSprings.byName(r.pools).poolCovering(x, z) != null) return r.biome;
                }
                case "cells" -> {
                    if (r.hosts(b) && HexCells.colour(x, z, r.cell) == r.colour) return r.biome;
                }
                case "river" -> {
                    if (r.hosts(b) && riverAt(x, y, z, sampler)) return r.biome;
                }
                case "shallow" -> {
                    if (r.hosts(b) && surfaceAtLeast(qx, qz, r.minSurface, sampler)) return r.biome;
                }
                // G4: a land biome whose ground lies below min_surface (under the sea) becomes its band's sea biome;
                // the cells are chosen on the coarse base height and the final terrain can drift below sea level
                case "drowned" -> {
                    if (r.hosts(b) && !surfaceAtLeast(qx, qz, r.minSurface, sampler)) return r.biome;
                }
                default -> {}
            }
        }
        return b;
    }

    private volatile Climate.Sampler riverSampler;
    private volatile com.realterra.worldgen.water.RiverNetwork riverNet;

    /** The river network behind this sampler: its depth function runs through realterra:river_carve. */
    private com.realterra.worldgen.water.RiverNetwork rivers(Climate.Sampler sampler) {
        if (sampler == riverSampler) return riverNet;
        com.realterra.worldgen.water.RiverNetwork only = com.realterra.worldgen.water.RiverNetwork.only();   // B10: see CellBiomeSource.layout
        if (only != null) return only;
        com.realterra.worldgen.water.RiverCarve[] c = new com.realterra.worldgen.water.RiverCarve[1];
        com.realterra.worldgen.density.ColumnCache.walk(sampler.depth(), f -> {
            if (c[0] == null && f instanceof com.realterra.worldgen.water.RiverCarve r) c[0] = r;
        });
        com.realterra.worldgen.water.RiverNetwork n = c[0] == null ? null : c[0].network();
        riverNet = n; riverSampler = sampler;
        return n;
    }

    /**
     * A river or lake of the network covers (x, z) (its water, or the 3 blocks of bank), and y is no more than 16
     * blocks under its water: the river biome tags the channel for other mods (Streams Reflowing ends its streams in
     * #minecraft:is_river) and gives the water its colour.
     */
    private static final class RiverColumn { Object net; int x = Integer.MIN_VALUE, z; double level; }
    /** One slot per block column of a chunk: biome fills walk x, y, then z, so a single slot would always miss, and
     *  surface rules ask block by block (G4 speed: 16 quart slots thrashed for those). */
    private static final ThreadLocal<RiverColumn[]> RIVER_COLUMN = ThreadLocal.withInitial(() -> {
        RiverColumn[] a = new RiverColumn[256];
        for (int k = 0; k < 256; k++) a[k] = new RiverColumn();
        return a;
    });

    private boolean riverAt(int x, int y, int z, Climate.Sampler sampler) {
        com.realterra.worldgen.water.RiverNetwork net = rivers(sampler);
        if (net == null) return false;
        // biome samples come as whole columns (every quart in Y): one network query per column and thread
        RiverColumn c = RIVER_COLUMN.get()[(x & 15) * 16 + (z & 15)];
        if (c.net != net || c.x != x || c.z != z) {
            com.realterra.worldgen.water.RiverNetwork.Hit h = net.query(x, z);
            double lv = Double.NaN;
            if (h.dist < h.half + 3 && !Double.isNaN(h.level)) lv = h.level;
            if (h.lakeR < 1 && !Double.isNaN(h.lakeLevel)) lv = Double.isNaN(lv) ? h.lakeLevel : Math.max(lv, h.lakeLevel);
            c.net = net; c.x = x; c.z = z; c.level = lv;
        }
        return !Double.isNaN(c.level) && y >= c.level - 16;
    }

    @Override
    public void addDebugInfo(List<String> info, net.minecraft.core.BlockPos pos, Climate.Sampler sampler) {
        parent.addDebugInfo(info, pos, sampler);
    }

    public static void register() {
        Registry.register(BuiltInRegistries.BIOME_SOURCE, RealTerra.id("sub_biomes"), CODEC);
        Registry.register(BuiltInRegistries.BIOME_SOURCE, RealTerra.id("cells"), CellBiomeSource.CODEC);
    }
}
