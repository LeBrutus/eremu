package com.realterra.worldgen.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.config.RealTerraConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.material.Fluids;

/**
 * Waterfalls on cliff and gorge walls (Streams Reflowing removes vanilla Overworld springs). From the origin, looks for
 * a wall at least {@code min_drop} blocks high in one of the four directions, then sets a water source into the face
 * a few blocks below its top: rock on the three hidden sides and above, open air in front. The source is ticked so the
 * water runs down the face. Density is scaled by the config key {@code waterfallDensity}.
 */
public class WaterfallFeature extends Feature<WaterfallFeature.Config> {
    public record Config(int minDrop, int reach) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(4, 200).optionalFieldOf("min_drop", 12).forGetter(Config::minDrop),
                Codec.intRange(2, 12).optionalFieldOf("reach", 6).forGetter(Config::reach)
        ).apply(i, Config::new));
    }

    public WaterfallFeature() { super(Config.CODEC); }

    private static boolean rock(BlockState s) {
        return s.isSolid() && s.getFluidState().isEmpty() && !s.is(net.minecraft.tags.BlockTags.LOGS) && !s.is(net.minecraft.tags.BlockTags.LEAVES);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource r = ctx.random();
        Config c = ctx.config();
        double density = RealTerraConfig.get().waterfallDensity;
        int tries = (int) density + (r.nextDouble() < density - (int) density ? 1 : 0);
        boolean any = false;
        for (int t = 0; t < tries; t++) {
            BlockPos o = t == 0 ? ctx.origin() : ctx.origin().offset(r.nextInt(15) - 7, 0, r.nextInt(15) - 7);
            any |= tryAt(level, r, c, o);
        }
        return any;
    }

    private boolean tryAt(WorldGenLevel level, RandomSource r, Config c, BlockPos o) {
        int floor = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, o.getX(), o.getZ());
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int k = 1; k <= c.reach(); k++) {
                int x = o.getX() + d.getStepX() * k, z = o.getZ() + d.getStepZ() * k;
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
                if (top - floor < c.minDrop()) continue;
                // the face: the first rock column, walking back from the high column towards the origin
                int fx = x, fz = z;
                int y = top - 2 - r.nextInt(Math.max(1, Math.min(8, (top - floor) / 3)));
                BlockPos src = new BlockPos(fx, y, fz);
                BlockPos front = src.relative(d.getOpposite());
                for (int back = 0; back < k && !level.getBlockState(front).isAir(); back++) { src = front; front = src.relative(d.getOpposite()); }
                if (!level.getBlockState(front).isAir() || !rock(level.getBlockState(src))) continue;
                boolean enclosed = rock(level.getBlockState(src.above())) && rock(level.getBlockState(src.below())) && rock(level.getBlockState(src.relative(d)));
                for (Direction s : new Direction[]{d.getClockWise(), d.getCounterClockWise()}) enclosed &= rock(level.getBlockState(src.relative(s)));
                if (!enclosed) continue;
                // a real fall: open air in front for most of the drop, landing on a floor that is not itself a steep
                // slope (on a stepped 1:1 mountainside the water would spread over every step as a sheet)
                if (!freeFall(level, src, d, c.minDrop())) continue;
                // own biome only: the source must be in the biome the feature was placed for
                if (!level.getBiome(src).equals(level.getBiome(o))) continue;
                level.setBlock(src, Blocks.WATER.defaultBlockState(), 2);
                level.scheduleTick(src, Fluids.WATER, 0);
                return true;
            }
        }
        return false;
    }

    /** True when the water leaving {@code src} towards {@code d.getOpposite()} drops at least two thirds of
     *  {@code minDrop} straight down and lands in standing water, or on a floor that stays within 2 blocks of the
     *  landing height 4 blocks out and within 4 blocks 8 out (a fall onto a long slope spreads into a sheet). */
    static boolean freeFall(WorldGenLevel level, BlockPos src, Direction d, int minDrop) {
        Direction out = d.getOpposite();
        int lx = src.getX() + out.getStepX(), lz = src.getZ() + out.getStepZ();
        int land = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, lx, lz);
        if (src.getY() - land < Math.max(8, minDrop * 2 / 3)) return false;
        if (!level.getFluidState(new BlockPos(lx, land - 1, lz)).isEmpty()) return true;
        int f4 = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, src.getX() + out.getStepX() * 5, src.getZ() + out.getStepZ() * 5);
        int f8 = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, src.getX() + out.getStepX() * 9, src.getZ() + out.getStepZ() * 9);
        return land - f4 <= 2 && land - f8 <= 4;
    }
}
