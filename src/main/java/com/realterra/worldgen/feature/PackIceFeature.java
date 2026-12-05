package com.realterra.worldgen.feature;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;

/**
 * Pack ice (Polar Ocean): floes of ice and packed ice on the sea surface with open leads between them, and low
 * pressure ridges of packed ice. Runs once per chunk over its 16x16 columns; only open sea at sea level is touched.
 */
public class PackIceFeature extends Feature<NoneFeatureConfiguration> {
    public PackIceFeature() { super(NoneFeatureConfiguration.CODEC); }

    private static volatile long noiseSeed = Long.MIN_VALUE;
    private static volatile ImprovedNoise a, b;

    private static void ensure(long seed) {
        if (noiseSeed == seed) return;
        synchronized (PackIceFeature.class) {
            if (noiseSeed == seed) return;
            a = new ImprovedNoise(new LegacyRandomSource(seed ^ 0x9AC1CEL));
            b = new ImprovedNoise(new LegacyRandomSource(seed ^ 0x51DE5L));
            noiseSeed = seed;
        }
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        ensure(level.getSeed());
        int cx = ctx.origin().getX() & ~15, cz = ctx.origin().getZ() & ~15, sea = level.getSeaLevel() - 1;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        BlockState ice = Blocks.ICE.defaultBlockState(), packed = Blocks.PACKED_ICE.defaultBlockState(), water = Blocks.WATER.defaultBlockState();
        boolean any = false;
        for (int x = cx; x < cx + 16; x++) for (int z = cz; z < cz + 16; z++) {
            BlockState top = level.getBlockState(p.set(x, sea, z));
            if (!top.is(Blocks.WATER) && !top.is(Blocks.ICE)) continue;
            if (!level.getBlockState(p.set(x, sea + 1, z)).isAir()) continue;
            if (!level.getBlockState(p.set(x, sea - 1, z)).is(Blocks.WATER)) continue;   // open sea only, not the shore
            double n = a.noise(x / 56.0, 0, z / 56.0) + 0.35 * a.noise(x / 14.0, 3.7, z / 14.0);
            BlockState s = n < -0.12 ? water : n < 0.18 ? ice : packed;
            level.setBlock(p.set(x, sea, z), s, 2);
            if (s == packed && n > 0.32) {
                level.setBlock(p.set(x, sea - 1, z), packed, 2);
                double ridge = Math.abs(b.noise(x / 22.0, 0, z / 22.0));
                if (ridge < 0.06) level.setBlock(p.set(x, sea + 1, z), packed, 2);
            }
            any = true;
        }
        return any;
    }
}
