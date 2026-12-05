package com.realterra.worldgen.placement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.RealTerra;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/**
 * {@code realterra:noise_mask}: passes where a world-seeded noise, sampled at {@code scale} blocks per unit with an
 * offset {@code salt} (so different plants clump in different places), lies between {@code min} and {@code max}.
 * Plant patches use it to come in clumps and fields with clearings between, instead of an even spread.
 */
public class NoiseMaskFilter extends PlacementFilter {
    public static final MapCodec<NoiseMaskFilter> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ResourceKey.codec(Registries.NOISE).fieldOf("noise").forGetter(f -> f.noise),
            Codec.DOUBLE.optionalFieldOf("scale", 64.0).forGetter(f -> f.scale),
            Codec.DOUBLE.optionalFieldOf("salt", 0.0).forGetter(f -> f.salt),
            Codec.DOUBLE.optionalFieldOf("min", 0.0).forGetter(f -> f.min),
            Codec.DOUBLE.optionalFieldOf("max", 1e9).forGetter(f -> f.max)
    ).apply(i, NoiseMaskFilter::new));
    public static final PlacementModifierType<NoiseMaskFilter> TYPE = () -> CODEC;

    private final ResourceKey<NormalNoise.NoiseParameters> noise;
    private final double scale, salt, min, max;

    public NoiseMaskFilter(ResourceKey<NormalNoise.NoiseParameters> noise, double scale, double salt, double min, double max) {
        this.noise = noise; this.scale = scale; this.salt = salt; this.min = min; this.max = max;
    }

    @Override
    protected boolean shouldPlace(PlacementContext ctx, RandomSource random, BlockPos pos) {
        NormalNoise n = ctx.getLevel().getLevel().getChunkSource().randomState().getOrCreateNoise(noise);
        double v = n.getValue(pos.getX() / scale + salt, salt * 0.37, pos.getZ() / scale - salt);
        return v >= min && v <= max;
    }

    @Override public PlacementModifierType<?> type() { return TYPE; }

    public static void register() {
        Registry.register(BuiltInRegistries.PLACEMENT_MODIFIER_TYPE, RealTerra.id("noise_mask"), TYPE);
    }
}
