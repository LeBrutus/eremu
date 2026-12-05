package com.realterra.worldgen.surface;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

import java.util.List;

/**
 * Cliff palette: picks one of 3-6 weighted blocks with a noise stretched vertically (y_scale ~ xz_scale / 8),
 * so rock faces show vertical weathering streaks.
 */
public record PaletteRule(List<Entry> entries, ResourceKey<NormalNoise.NoiseParameters> noise, double xzScale, double yScale)
        implements SurfaceRules.RuleSource {

    public record Entry(BlockState state, int weight) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockState.CODEC.fieldOf("state").forGetter(Entry::state),
                Codec.intRange(1, 1000).optionalFieldOf("weight", 1).forGetter(Entry::weight)
        ).apply(i, Entry::new));
    }

    public static final MapCodec<PaletteRule> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Entry.CODEC.listOf().fieldOf("entries").forGetter(PaletteRule::entries),
            ResourceKey.codec(Registries.NOISE).fieldOf("noise").forGetter(PaletteRule::noise),
            Codec.DOUBLE.optionalFieldOf("xz_scale", 1.0).forGetter(PaletteRule::xzScale),
            Codec.DOUBLE.optionalFieldOf("y_scale", 0.125).forGetter(PaletteRule::yScale)
    ).apply(i, PaletteRule::new));

    @Override public KeyDispatchDataCodec<? extends SurfaceRules.RuleSource> codec() { return KeyDispatchDataCodec.of(CODEC); }

    @Override
    public SurfaceRules.SurfaceRule apply(SurfaceRules.Context ctx) {
        NormalNoise n = ctx.randomState.getOrCreateNoise(noise);
        int total = entries.stream().mapToInt(Entry::weight).sum();
        BlockState[] lookup = new BlockState[total];
        int k = 0;
        for (Entry e : entries) for (int w = 0; w < e.weight(); w++) lookup[k++] = e.state();
        return (x, y, z) -> {
            double v = n.getValue(x * xzScale, y * yScale, z * xzScale);
            double u = Mth.clamp(0.5 + v * 0.75, 0.0, 0.99999);
            return lookup[(int) (u * total)];
        };
    }
}
