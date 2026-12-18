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
 *       + face * bed(q)                       G4d: horizontal beds 4-11 blocks thick, one shade offset each, on the
 *                                             geological coordinate q = y + gentle tilt + slow warp (owner §5)
 *       - ridge * ridgeMask(x, z) * nearTop   gully ridges lighter, creases darker (erosion filter, A4.6), only on
 *                                             the top few blocks: down a face it would paint one stripe per column
 *       + dither (at most +-0.45 step)
 * </pre>
 * G4d: the old "darker with depth below the column top" term is gone: neighbouring columns of a tower or a jagged
 * face have different tops, so it painted vertical stripes.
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

    /** Shade offset (-0.4..0.4 steps) of the bed that q falls in; beds are 4-11 blocks thick, from a hash of the bed index. */
    static double bed(double q) {
        // walk beds of varying thickness: bed k spans [start(k), start(k+1)); thickness from a hash of k (period 64)
        long k = (long) Math.floor(q / 7.5);
        double off = 0;
        for (long j = k - 1; j <= k + 1; j++) {
            long h = j * 0x9E3779B97F4A7C15L; h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29;
            double start = j * 7.5 + ((h & 0xFF) / 255.0 - 0.5) * 3.5;     // jittered bed boundaries (4-11 thick)
            if (q >= start) off = (((h >>> 8) & 0xFF) / 255.0 - 0.5) * 0.8;
        }
        return off;
    }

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
            double nearTop = 1.0 - Mth.clamp((top - 2 - y) / 4.0, 0.0, 1.0);
            double q = y + 0.03 * x - 0.02 * z + 6.0 * n.getValue(x * 0.004 + 500, 0, z * 0.004 - 500);
            double bed = bed(q);
            long h = (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL) ^ (z * 0x165667B19E3779F9L);
            h ^= h >>> 29; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 32;
            double d = ((h & 0xFFFF) / 65535.0 - 0.5) * 2 * dither;
            double idx = base + spread * n.getValue(x * xzScale, y * yScale, z * xzScale) - ridge * rm * nearTop + face * bed + d;
            return s[Mth.clamp((int) Math.round(idx), 0, last)];
        };
    }
}
