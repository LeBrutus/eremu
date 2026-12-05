package com.realterra.worldgen.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

/**
 * Bioluminescent life on the sea floor (spec "Deep ocean systems"): a small patch of floor plants (glowing coral
 * fans, tube worms) and, with {@code wall_chance}, glowing coral blocks set into the faces of nearby walls (reef
 * cracks, channel sides). Only in water, at or below {@code max_y}.
 */
public class GlowLifeFeature extends Feature<GlowLifeFeature.Config> {
    public record Config(BlockStateProvider floor, BlockStateProvider wall, int tries, int spread, float wallChance, int maxY)
            implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockStateProvider.CODEC.fieldOf("floor").forGetter(Config::floor),
                BlockStateProvider.CODEC.fieldOf("wall").forGetter(Config::wall),
                Codec.intRange(1, 64).optionalFieldOf("tries", 12).forGetter(Config::tries),
                Codec.intRange(1, 12).optionalFieldOf("spread", 5).forGetter(Config::spread),
                Codec.floatRange(0, 1).optionalFieldOf("wall_chance", 0.3f).forGetter(Config::wallChance),
                Codec.INT.optionalFieldOf("max_y", -50).forGetter(Config::maxY)
        ).apply(i, Config::new));
    }

    public GlowLifeFeature() { super(Config.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource r = ctx.random();
        Config c = ctx.config();
        BlockPos o = ctx.origin();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        boolean any = false;
        for (int i = 0; i < c.tries(); i++) {
            int x = o.getX() + r.nextInt(2 * c.spread() + 1) - c.spread(), z = o.getZ() + r.nextInt(2 * c.spread() + 1) - c.spread();
            int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
            if (y > c.maxY()) continue;
            p.set(x, y, z);
            if (!level.getBlockState(p).is(Blocks.WATER)) continue;
            if (r.nextFloat() < c.wallChance()) {
                // a wall face within a few blocks up: the first solid neighbour of the water column
                for (int up = 0; up < 8 && !any; up++) {
                    BlockPos w = p.above(up);
                    if (!level.getBlockState(w).is(Blocks.WATER)) break;
                    for (Direction d : Direction.Plane.HORIZONTAL) {
                        BlockPos s = w.relative(d);
                        BlockState bs = level.getBlockState(s);
                        if (bs.isSolidRender(level, s) && !bs.is(Blocks.BEDROCK)) {
                            level.setBlock(s, c.wall().getState(r, s), 2);
                            any = true;
                            break;
                        }
                    }
                }
            } else {
                BlockState st = c.floor().getState(r, p);
                if (!level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) continue;
                if (st.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED))
                    st = st.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, true);
                level.setBlock(p, st, 2);
                any = true;
            }
        }
        return any;
    }
}
