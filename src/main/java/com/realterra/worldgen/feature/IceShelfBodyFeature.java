package com.realterra.worldgen.feature;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;

/**
 * G3: the body of an ice shelf is ice, not rock. The surface rules colour only the top few blocks of each column, so a
 * shelf front of stepped columns showed vertical stripes of stone, dirt and ice. In the shelf's own columns this turns
 * the rock from the surface down to {@link #DRAFT} blocks below sea level into packed ice, with thin, slightly wavy
 * horizontal beds of blue ice (the spec's "horizontal blue compression beds"). Runs once per chunk on its 16x16 columns.
 */
public class IceShelfBodyFeature extends Feature<NoneFeatureConfiguration> {
    static final int DRAFT = 24;
    public IceShelfBodyFeature() { super(NoneFeatureConfiguration.CODEC); }

    private static volatile long noiseSeed = Long.MIN_VALUE;
    private static volatile ImprovedNoise wave;

    private static void ensure(long seed) {
        if (noiseSeed == seed) return;
        synchronized (IceShelfBodyFeature.class) {
            if (noiseSeed == seed) return;
            wave = new ImprovedNoise(new LegacyRandomSource(seed ^ 0x1CE5E1FL));
            noiseSeed = seed;
        }
    }

    private static boolean rock(BlockState s) {
        if (s.isAir() || !s.getFluidState().isEmpty()) return false;
        if (s.is(Blocks.PACKED_ICE) || s.is(Blocks.BLUE_ICE) || s.is(Blocks.ICE) || s.is(BlockTags.SNOW)) return false;
        return s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.DIRT) || s.is(Blocks.GRAVEL) || s.is(BlockTags.SAND)
                || s.is(BlockTags.COAL_ORES) || s.is(BlockTags.IRON_ORES) || s.is(BlockTags.COPPER_ORES) || s.is(BlockTags.GOLD_ORES)
                || s.is(BlockTags.REDSTONE_ORES) || s.is(BlockTags.LAPIS_ORES) || s.is(BlockTags.DIAMOND_ORES) || s.is(BlockTags.EMERALD_ORES);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        ensure(level.getSeed());
        int cx = ctx.origin().getX() & ~15, cz = ctx.origin().getZ() & ~15, sea = level.getSeaLevel();
        Holder<Biome> shelf = level.getBiome(ctx.origin());
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        BlockState packed = Blocks.PACKED_ICE.defaultBlockState(), blue = Blocks.BLUE_ICE.defaultBlockState();
        boolean any = false;
        for (int x = cx; x < cx + 16; x++) for (int z = cz; z < cz + 16; z++) {
            int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
            if (top <= sea - DRAFT) continue;
            if (!level.getBiome(p.set(x, Math.max(top, sea), z)).equals(shelf)) continue;
            double off = 2.5 * wave.noise(x / 37.0, 0, z / 37.0);
            for (int y = top - 1; y >= sea - DRAFT; y--) {
                BlockState s = level.getBlockState(p.set(x, y, z));
                if (!rock(s)) continue;
                int bed = Math.floorMod((int) Math.floor(y + off), 9);
                boolean b = bed == 0 && wave.noise(x / 23.0, y / 9.0, z / 23.0) > -0.25;
                level.setBlock(p, b ? blue : packed, 2);
                any = true;
            }
        }
        return any;
    }
}
