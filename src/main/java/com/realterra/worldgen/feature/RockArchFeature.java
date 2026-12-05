package com.realterra.worldgen.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

/**
 * A free-standing rock arch on the sea floor (Coral Triangle Shallows): a half-elliptic band of rock 8-24 blocks
 * across, its feet sunk into the floor. It stays under water: the crown is kept at least 2 blocks below sea level.
 */
public class RockArchFeature extends Feature<RockArchFeature.Config> {
    public record Config(BlockStateProvider rock, int minSpan, int maxSpan) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockStateProvider.CODEC.fieldOf("rock").forGetter(Config::rock),
                Codec.intRange(4, 40).optionalFieldOf("min_span", 8).forGetter(Config::minSpan),
                Codec.intRange(4, 40).optionalFieldOf("max_span", 24).forGetter(Config::maxSpan)
        ).apply(i, Config::new));
    }

    public RockArchFeature() { super(Config.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource r = ctx.random();
        Config c = ctx.config();
        BlockPos o = ctx.origin();
        int sea = level.getSeaLevel();
        double a = (c.minSpan() + r.nextInt(c.maxSpan() - c.minSpan() + 1)) / 2.0;
        double b = Math.min(a * (0.7 + 0.5 * r.nextDouble()), sea - 3 - o.getY());
        if (b < 4) return false;
        double thick = 1.6 + r.nextDouble() * 1.4, half = 1.5 + r.nextDouble() * 1.5;
        double ang = r.nextDouble() * Math.PI;
        double ux = Math.cos(ang), uz = Math.sin(ang);
        int R = (int) Math.ceil(a + thick + 1);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
            double u = dx * ux + dz * uz, w = -dx * uz + dz * ux;
            if (Math.abs(w) > half) continue;
            for (int dy = -4; dy <= b + thick; dy++) {
                double y = Math.max(dy, 0);
                // distance from the elliptic centre line, in blocks
                double e = Math.sqrt((u / a) * (u / a) + (y / b) * (y / b));
                double d = Math.abs(e - 1.0) * Math.min(a, b);
                if (d > thick / 2) continue;
                p.set(o.getX() + dx, o.getY() + dy, o.getZ() + dz);
                if (p.getY() >= sea - 1) continue;
                level.setBlock(p, c.rock().getState(r, p), 2);
            }
        }
        return true;
    }
}
