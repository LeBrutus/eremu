package com.realterra.worldgen.biome;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.RealTerra;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

import java.util.stream.Stream;

/**
 * {@code realterra:hot_springs}: wraps the Overworld biome source and turns the area around each hot spring pool
 * ({@link HotSprings}) inside the host biome into the spring sub-biome, which gives the pool its vivid water colour.
 */
public class HotSpringBiomeSource extends BiomeSource {
    public static final MapCodec<HotSpringBiomeSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("parent").forGetter(s -> s.parent),
            Biome.CODEC.fieldOf("host").forGetter(s -> s.host),
            Biome.CODEC.fieldOf("spring").forGetter(s -> s.spring),
            com.mojang.serialization.Codec.STRING.optionalFieldOf("pools", "hot_springs").forGetter(s -> s.pools.name)
    ).apply(i, HotSpringBiomeSource::new));

    private final BiomeSource parent;
    private final Holder<Biome> host, spring;
    private final HotSprings pools;

    public HotSpringBiomeSource(BiomeSource parent, Holder<Biome> host, Holder<Biome> spring, String pools) {
        this.parent = parent; this.host = host; this.spring = spring; this.pools = HotSprings.byName(pools);
    }

    public BiomeSource parent() { return parent; }

    @Override protected MapCodec<? extends BiomeSource> codec() { return CODEC; }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.concat(parent.possibleBiomes().stream(), Stream.of(spring));
    }

    @Override
    public Holder<Biome> getNoiseBiome(int qx, int qy, int qz, Climate.Sampler sampler) {
        Holder<Biome> b = parent.getNoiseBiome(qx, qy, qz, sampler);
        if (b == host && pools.poolCovering((qx << 2) + 2, (qz << 2) + 2) != null) return spring;
        return b;
    }

    @Override
    public void addDebugInfo(java.util.List<String> info, net.minecraft.core.BlockPos pos, Climate.Sampler sampler) {
        parent.addDebugInfo(info, pos, sampler);
    }

    public static void register() {
        Registry.register(BuiltInRegistries.BIOME_SOURCE, RealTerra.id("hot_springs"), CODEC);
    }
}
