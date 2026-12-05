package com.realterra.worldgen.surface;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

import java.util.List;

/**
 * Strata: a repeating Y band table, offset by a low-frequency 2D noise (bands wander) and a gentle planar tilt.
 * band(y) = bands[(y + amplitude * noise(x, z) + tilt_x * x + tilt_z * z) mod total thickness]
 */
public record StrataRule(List<Band> bands, ResourceKey<NormalNoise.NoiseParameters> noise, double amplitude, double xzScale,
                         double tiltX, double tiltZ) implements SurfaceRules.RuleSource {

    public record Band(BlockState state, int thickness) {
        public static final Codec<Band> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockState.CODEC.fieldOf("state").forGetter(Band::state),
                Codec.intRange(1, 64).fieldOf("thickness").forGetter(Band::thickness)
        ).apply(i, Band::new));
    }

    public static final MapCodec<StrataRule> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Band.CODEC.listOf().fieldOf("bands").forGetter(StrataRule::bands),
            ResourceKey.codec(Registries.NOISE).fieldOf("noise").forGetter(StrataRule::noise),
            Codec.DOUBLE.optionalFieldOf("amplitude", 12.0).forGetter(StrataRule::amplitude),
            Codec.DOUBLE.optionalFieldOf("xz_scale", 1.0).forGetter(StrataRule::xzScale),
            Codec.DOUBLE.optionalFieldOf("tilt_x", 0.0).forGetter(StrataRule::tiltX),
            Codec.DOUBLE.optionalFieldOf("tilt_z", 0.0).forGetter(StrataRule::tiltZ)
    ).apply(i, StrataRule::new));

    @Override public KeyDispatchDataCodec<? extends SurfaceRules.RuleSource> codec() { return KeyDispatchDataCodec.of(CODEC); }

    @Override
    public SurfaceRules.SurfaceRule apply(SurfaceRules.Context ctx) {
        NormalNoise n = ctx.randomState.getOrCreateNoise(noise);
        int total = bands.stream().mapToInt(Band::thickness).sum();
        BlockState[] lookup = new BlockState[total];
        int k = 0;
        for (Band b : bands) for (int t = 0; t < b.thickness(); t++) lookup[k++] = b.state();
        return (x, y, z) -> {
            double off = amplitude * n.getValue(x * xzScale, 0, z * xzScale) + tiltX * x + tiltZ * z;
            int idx = Math.floorMod((int) Math.floor(y + off), total);
            return lookup[idx];
        };
    }
}
