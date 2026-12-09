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
 * {@code realterra:gradient} (spec A4.8): exposed rock from an ordered palette, lightest first. The block is an index
 * into the list taken from a smooth field, so neighbouring blocks differ by at most one step (no splattering), there
 * are no single-block flecks beyond a small dither, and no bands by world Y:
 * <pre>
 *   idx = base + spread * patch(x, y, z)      low-frequency patches stretched along the beds (8-40 blocks)
 *       - ridge * ridgeMask(x, z)             gully ridges lighter, creases darker (erosion filter, A4.6)
 *       + face * depth below the column top   tall faces lighter toward the top, darker toward the foot
 *       + dither (at most +-0.45 step)
 * </pre>
 */
public record GradientRule(List<BlockState> steps, double base, double spread, ResourceKey<NormalNoise.NoiseParameters> noise,
                           double xzScale, double yScale, double ridge, double face, double dither) implements SurfaceRules.RuleSource {

    public static final MapCodec<GradientRule> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BlockState.CODEC.listOf().fieldOf("steps").forGetter(GradientRule::steps),
            Codec.DOUBLE.fieldOf("base").forGetter(GradientRule::base),
            Codec.DOUBLE.optionalFieldOf("spread", 1.5).forGetter(GradientRule::spread),
            ResourceKey.codec(Registries.NOISE).fieldOf("noise").forGetter(GradientRule::noise),
            Codec.DOUBLE.optionalFieldOf("xz_scale", 0.4).forGetter(GradientRule::xzScale),
            Codec.DOUBLE.optionalFieldOf("y_scale", 0.7).forGetter(GradientRule::yScale),
            Codec.DOUBLE.optionalFieldOf("ridge", 1.0).forGetter(GradientRule::ridge),
            Codec.DOUBLE.optionalFieldOf("face", 1.0).forGetter(GradientRule::face),
            Codec.DOUBLE.optionalFieldOf("dither", 0.4).forGetter(GradientRule::dither)
    ).apply(i, GradientRule::new));

    @Override public KeyDispatchDataCodec<? extends SurfaceRules.RuleSource> codec() { return KeyDispatchDataCodec.of(CODEC); }

    /** Every gradient in use (for the self test's step-skip check, spec A9). */
    public static final java.util.Set<List<net.minecraft.world.level.block.Block>> KNOWN = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Depth over which a face goes one `face` step darker. */
    private static final double FACE_DEPTH = 24.0;

    @Override
    public SurfaceRules.SurfaceRule apply(SurfaceRules.Context ctx) {
        NormalNoise n = ctx.randomState.getOrCreateNoise(noise);
        var erosion = com.realterra.worldgen.placement.WiredMasks.erosion(ctx.randomState);
        BlockState[] s = steps.toArray(new BlockState[0]);
        KNOWN.add(steps.stream().map(BlockState::getBlock).toList());
        int last = s.length - 1;
        // ridge mask per column of this chunk (the rule is built per chunk)
        double[] ridgeOf = new double[256];
        boolean[] known = new boolean[256];
        int minX = ctx.chunk.getPos().getMinBlockX(), minZ = ctx.chunk.getPos().getMinBlockZ();
        return (x, y, z) -> {
            double rm = 0;
            int lx = x - minX, lz = z - minZ;
            if (erosion != null && ridge != 0) {
                if (lx >= 0 && lx < 16 && lz >= 0 && lz < 16) {
                    int k = lz * 16 + lx;
                    if (!known[k]) { ridgeOf[k] = erosion.sample(x, z)[1]; known[k] = true; }
                    rm = ridgeOf[k];
                } else rm = erosion.sample(x, z)[1];
            }
            int top = ColumnHeights.height(ctx.chunk, x, z);
            double depth = Mth.clamp((top - 1 - y) / FACE_DEPTH, 0.0, 1.5);
            long h = (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL) ^ (z * 0x165667B19E3779F9L);
            h ^= h >>> 29; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 32;
            double d = ((h & 0xFFFF) / 65535.0 - 0.5) * 2 * dither;
            double idx = base + spread * n.getValue(x * xzScale, y * yScale, z * xzScale) - ridge * rm + face * depth + d;
            return s[Mth.clamp((int) Math.round(idx), 0, last)];
        };
    }
}
