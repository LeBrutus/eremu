package com.realterra.worldgen.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.config.RealTerraConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

/**
 * Noise-deformed boulder, `min_size`..`max_size` blocks across, sunk `sink` (fraction of height) into the ground,
 * mixed from the rock palette. With `moss`, the north-facing top half gets moss. Also used for large rocks (10-20).
 * Global density multiplier: config boulderDensity (applied as a chance per attempt).
 */
public class BoulderFeature extends Feature<BoulderFeature.Config> {
    public record Config(BlockStateProvider rock, int minSize, int maxSize, float minSink, float maxSink, boolean moss, float flatten)
            implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockStateProvider.CODEC.fieldOf("rock").forGetter(Config::rock),
                Codec.intRange(1, 32).fieldOf("min_size").forGetter(Config::minSize),
                Codec.intRange(1, 32).fieldOf("max_size").forGetter(Config::maxSize),
                Codec.floatRange(0, 1).optionalFieldOf("min_sink", 0.3f).forGetter(Config::minSink),
                Codec.floatRange(0, 1).optionalFieldOf("max_sink", 0.5f).forGetter(Config::maxSink),
                Codec.BOOL.optionalFieldOf("moss", false).forGetter(Config::moss),
                Codec.floatRange(0.3f, 1.5f).optionalFieldOf("flatten", 0.75f).forGetter(Config::flatten)
        ).apply(i, Config::new));
    }

    public BoulderFeature() { super(Config.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        RandomSource random = ctx.random();
        double density = RealTerraConfig.get().boulderDensity;
        if (density <= 0 || random.nextDouble() >= Math.min(1.0, density)) return false;
        Config c = ctx.config();
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        int gx = origin.getX(), gz = origin.getZ();
        int gy = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, gx, gz);
        BlockState below = level.getBlockState(new BlockPos(gx, gy - 1, gz));
        if (!below.isSolid() || below.is(BlockTags.LEAVES) || below.is(BlockTags.LOGS)) return false;

        double size = c.minSize() + random.nextDouble() * (c.maxSize() - c.minSize());
        double rx = size / 2.0 * (0.8 + 0.4 * random.nextDouble()), rz = size / 2.0 * (0.8 + 0.4 * random.nextDouble());
        double ry = size / 2.0 * c.flatten() * (0.85 + 0.3 * random.nextDouble());
        double sink = c.minSink() + random.nextDouble() * (c.maxSink() - c.minSink());
        double cy = gy - 1 + ry * (1.0 - 2.0 * sink); // centre so that `sink` of the height is below ground
        ImprovedNoise noise = new ImprovedNoise(new LegacyRandomSource(random.nextLong()));
        double angle = random.nextDouble() * Math.PI;
        double ca = Math.cos(angle), sa = Math.sin(angle);
        int R = (int) Math.ceil(Math.max(rx, Math.max(ry, rz)) * 1.35) + 1;
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        boolean placed = false;
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) for (int dy = -R; dy <= R; dy++) {
            double lx = dx * ca - dz * sa, lz = dx * sa + dz * ca;
            double ly = (gy + dy) - cy;
            double dist = Math.sqrt((lx / rx) * (lx / rx) + (ly / ry) * (ly / ry) + (lz / rz) * (lz / rz));
            double warp = 0.28 * noise.noise(dx * 0.35, dy * 0.35, dz * 0.35);
            if (dist > 1.0 + warp) continue;
            mp.set(gx + dx, gy + dy, gz + dz);
            BlockState cur = level.getBlockState(mp);
            if (cur.is(Blocks.BEDROCK) || cur.is(BlockTags.LOGS) || cur.is(BlockTags.FEATURES_CANNOT_REPLACE)) continue;
            BlockState rock = c.rock().getState(random, mp);
            if (c.moss() && ly > ry * 0.15 && lz < 0 && Mth.abs((float) lx) < rx && noise.noise(dx * 0.6, 3.1, dz * 0.6) > -0.2
                    && dist > 0.55) {
                rock = Blocks.MOSS_BLOCK.defaultBlockState();
            }
            level.setBlock(mp, rock, 2);
            placed = true;
        }
        // clear plants left floating on top
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
            int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, gx + dx, gz + dz);
            BlockState s = level.getBlockState(mp.set(gx + dx, top, gz + dz));
            if (s.is(BlockTags.REPLACEABLE_BY_TREES) && !level.getBlockState(mp.below()).is(Blocks.GRASS_BLOCK)) level.removeBlock(mp, false);
        }
        return placed;
    }
}
