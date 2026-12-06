package com.realterra.worldgen.surface;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.RealTerra;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

import java.util.List;
import java.util.function.Predicate;

/**
 * Like minecraft:biome, but tests the biome at a position jittered by up to `radius` blocks with a small noise,
 * so ground cover blends across biome borders over a noisy band (32-64 blocks) instead of a hard line.
 */
public record DitheredBiomeCondition(List<ResourceKey<Biome>> biomes, int radius) implements SurfaceRules.ConditionSource {
    public static final ResourceKey<NormalNoise.NoiseParameters> NOISE = ResourceKey.create(Registries.NOISE, RealTerra.id("dither"));

    public static final MapCodec<DitheredBiomeCondition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ResourceKey.codec(Registries.BIOME).listOf().fieldOf("biome_is").forGetter(DitheredBiomeCondition::biomes),
            Codec.intRange(0, 128).optionalFieldOf("radius", 40).forGetter(DitheredBiomeCondition::radius)
    ).apply(i, DitheredBiomeCondition::new));

    @Override public KeyDispatchDataCodec<? extends SurfaceRules.ConditionSource> codec() { return KeyDispatchDataCodec.of(CODEC); }

    @Override
    public SurfaceRules.Condition apply(SurfaceRules.Context ctx) {
        NormalNoise n = ctx.randomState.getOrCreateNoise(NOISE);
        Predicate<ResourceKey<Biome>> match = biomes::contains;
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        net.minecraft.world.level.biome.BiomeSource source = SurfaceContextHolder.BIOME_SOURCE.get();
        net.minecraft.world.level.biome.Climate.Sampler sampler = ctx.randomState.sampler();
        return new SurfaceRules.Condition() {
            long lastXZ = Long.MIN_VALUE;
            boolean value;
            @Override public boolean test() {
                if (ctx.lastUpdateXZ != lastXZ) {
                    lastXZ = ctx.lastUpdateXZ;
                    value = columnBiome(ctx, n, source, sampler, radius).is(match);
                }
                return value;
            }
        };
    }

    private static double scatter(int x, int z, int ch) {
        long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ (ch + 1) * 0x632BE59BD9B4E019L;
        h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29;
        return ((h >>> 11) * 0x1.0p-53 - 0.5) * 6;
    }

    /** Per-thread cache: the jittered biome of the current column is shared by every biome rule that asks. */
    private static final ThreadLocal<long[]> CACHE_KEY = ThreadLocal.withInitial(() -> new long[]{Long.MIN_VALUE});
    private static final ThreadLocal<Object[]> CACHE_VAL = ThreadLocal.withInitial(() -> new Object[1]);

    @SuppressWarnings("unchecked")
    private static Holder<Biome> columnBiome(SurfaceRules.Context ctx, NormalNoise n, net.minecraft.world.level.biome.BiomeSource source,
                                             net.minecraft.world.level.biome.Climate.Sampler sampler, int radius) {
        long key = (((long) ctx.blockX) << 36) ^ (((long) ctx.blockZ) << 8) ^ radius ^ ((long) System.identityHashCode(ctx.chunk) << 1);
        long[] k = CACHE_KEY.get();
        Object[] v = CACHE_VAL.get();
        if (k[0] == key && v[0] != null) return (Holder<Biome>) v[0];
        // A patchy jitter: noise with 8-block features, stretched to fill most of +-0.7 radius, plus a little
        // per-column scatter. Across a border the two ground covers mix in clumps over about 1.4 radius.
        double a = 0.7 * radius;
        int jx = (int) Math.round(a * Math.max(-1, Math.min(1, 2.2 * n.getValue(ctx.blockX * 2.0, 0, ctx.blockZ * 2.0))) + scatter(ctx.blockX, ctx.blockZ, 0));
        int jz = (int) Math.round(a * Math.max(-1, Math.min(1, 2.2 * n.getValue(ctx.blockZ * 2.0 + 7919, 0, ctx.blockX * 2.0 - 7919))) + scatter(ctx.blockX, ctx.blockZ, 1));
        int y = ColumnHeights.height(ctx.chunk, ctx.blockX, ctx.blockZ);
        Holder<Biome> b;
        if (source instanceof com.realterra.worldgen.biome.SubBiomeSource sub) b = sub.blockBiome(ctx.blockX + jx, y, ctx.blockZ + jz, ctx.blockX, ctx.blockZ, sampler);
        else if (source != null) b = source.getNoiseBiome((ctx.blockX + jx) >> 2, y >> 2, (ctx.blockZ + jz) >> 2, sampler);
        else b = ctx.biome.get();
        k[0] = key;
        v[0] = b;
        return b;
    }
}
