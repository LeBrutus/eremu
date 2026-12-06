package com.realterra.worldgen.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * Floating sargassum (Sargasso Sea): a flat mat on the sea surface, placed where lily pads may go (open water with
 * air above), in drifting clumps and long windrows. Two world-seeded noises stretched along a drift direction give
 * the field: clumps where the first is high, lines along the zero contour of the second. Run once per chunk, it
 * covers the chunk's own 16x16 columns only, in the chunk's own biome cells (the placement's biome filter).
 */
public class SargassumFeature extends Feature<SargassumFeature.Config> {

    public record Config(ResourceLocation block, double clump, double line, double density, double drift) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("block").forGetter(Config::block),
                Codec.DOUBLE.optionalFieldOf("clump", 0.55).forGetter(Config::clump),
                Codec.DOUBLE.optionalFieldOf("line", 0.06).forGetter(Config::line),
                Codec.DOUBLE.optionalFieldOf("density", 0.85).forGetter(Config::density),
                Codec.DOUBLE.optionalFieldOf("drift", 0.6).forGetter(Config::drift)
        ).apply(i, Config::new));
    }

    public SargassumFeature() { super(Config.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        WorldGenLevel level = ctx.level();
        Config c = ctx.config();
        Block mat = BuiltInRegistries.BLOCK.get(c.block());
        if (mat == Blocks.AIR) return false;
        long seed = level.getSeed() ^ 0x5A26A55L;
        int sea = level.getSeaLevel() - 1;   // top water block (water fills the blocks below sea level)
        BlockPos o = ctx.origin();
        int x0 = o.getX() & ~15, z0 = o.getZ() & ~15;
        double ca = Math.cos(c.drift()), sa = Math.sin(c.drift());
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        boolean any = false;
        for (int dx = 0; dx < 16; dx++) for (int dz = 0; dz < 16; dz++) {
            int x = x0 + dx, z = z0 + dz;
            // drift frame: u along the drift (stretched), v across it
            double u = x * ca + z * sa, v = -x * sa + z * ca;
            double clumps = vnoise(seed, u / 90.0, v / 34.0) * 0.65 + vnoise(seed + 1, u / 23.0, v / 11.0) * 0.35;
            double line = Math.abs(vnoise(seed + 2, u / 260.0, v / 48.0) * 2 - 1);
            double wobble = vnoise(seed + 3, u / 14.0, v / 6.0);
            double want = 0;
            if (clumps > c.clump()) want = Math.min(1, (clumps - c.clump()) * 6);
            if (line < c.line() * (0.6 + 0.8 * wobble)) want = Math.max(want, 0.9);
            if (want <= 0 || hash01(seed + 4, x, z) > want * c.density()) continue;
            p.set(x, sea, z);
            if (!level.getBlockState(p).is(Blocks.WATER) || !level.getFluidState(p).isSource()) continue;
            p.setY(sea + 1);
            if (!level.getBlockState(p).isAir()) continue;
            level.setBlock(p, mat.defaultBlockState(), 2);
            any = true;
        }
        return any;
    }

    private static double hash01(long seed, long a, long b) {
        long h = seed ^ a * 0x9E3779B97F4A7C15L ^ b * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29; h *= 0x94D049BB133111EBL; h ^= h >>> 32;
        return (h >>> 11) * 0x1.0p-53;
    }

    private static double vnoise(long seed, double x, double z) {
        long ix = (long) Math.floor(x), iz = (long) Math.floor(z);
        double tx = x - ix, tz = z - iz;
        tx = tx * tx * (3 - 2 * tx); tz = tz * tz * (3 - 2 * tz);
        double a = hash01(seed, ix, iz), b = hash01(seed, ix + 1, iz), cc = hash01(seed, ix, iz + 1), d = hash01(seed, ix + 1, iz + 1);
        return a + (b - a) * tx + (cc - a) * tz + (a - b - cc + d) * tx * tz;
    }
}
