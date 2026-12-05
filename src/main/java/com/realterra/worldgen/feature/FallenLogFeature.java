package com.realterra.worldgen.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * Fallen logs (spec "Ground cover"): a horizontal trunk of the local log, 4-12 blocks, lying on the ground with moss
 * carpet on top. It follows the ground down small steps and stops at a drop, a wall or water.
 */
public class FallenLogFeature extends Feature<FallenLogFeature.Config> {
    public record Config(BlockState log, int minLength, int maxLength, float moss) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockState.CODEC.fieldOf("log").forGetter(Config::log),
                Codec.intRange(2, 16).optionalFieldOf("min_length", 4).forGetter(Config::minLength),
                Codec.intRange(2, 16).optionalFieldOf("max_length", 12).forGetter(Config::maxLength),
                Codec.floatRange(0, 1).optionalFieldOf("moss", 0.7f).forGetter(Config::moss)
        ).apply(i, Config::new));
    }

    public FallenLogFeature() { super(Config.CODEC); }

    private static boolean ground(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.MOSS_BLOCK) || s.is(Blocks.PODZOL) || s.is(Blocks.COARSE_DIRT)
                || s.is(Blocks.GRAVEL) || s.is(BlockTags.SAND);
    }

    private static boolean free(BlockState s) {
        return s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty();
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource r = ctx.random();
        Config c = ctx.config();
        BlockPos start = ctx.origin();
        if (!ground(level.getBlockState(start.below())) || !free(level.getBlockState(start))) return false;
        Direction dir = Direction.Plane.HORIZONTAL.getRandomDirection(r);
        int len = c.minLength() + r.nextInt(Math.max(1, c.maxLength() - c.minLength() + 1));
        BlockPos.MutableBlockPos p = start.mutable();
        java.util.List<BlockPos> cells = new java.util.ArrayList<>();
        for (int i = 0; i < len; i++) {
            if (!free(level.getBlockState(p))) break;
            if (free(level.getBlockState(p.below()))) {
                // one block down at most; a log does not hang over a drop
                if (!ground(level.getBlockState(p.below(2))) || cells.size() < 2) break;
                p.move(Direction.DOWN);
            } else if (!ground(level.getBlockState(p.below()))) break;
            cells.add(p.immutable());
            p.move(dir);
        }
        if (cells.size() < c.minLength()) return false;
        BlockState log = c.log().hasProperty(RotatedPillarBlock.AXIS) ? c.log().setValue(RotatedPillarBlock.AXIS, dir.getAxis()) : c.log();
        for (BlockPos q : cells) {
            level.setBlock(q, log, 2);
            BlockPos up = q.above();
            if (r.nextFloat() < c.moss() && level.getBlockState(up).isAir()) level.setBlock(up, Blocks.MOSS_CARPET.defaultBlockState(), 2);
            else if (level.getBlockState(up).canBeReplaced() && !level.getBlockState(up).isAir() && level.getBlockState(up).getFluidState().isEmpty())
                level.setBlock(up, Blocks.AIR.defaultBlockState(), 2);   // no grass sticking through the log
        }
        return true;
    }
}
