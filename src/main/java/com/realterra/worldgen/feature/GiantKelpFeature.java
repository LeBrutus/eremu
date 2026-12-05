package com.realterra.worldgen.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.material.Fluids;

/**
 * Giant kelp (spec "Deep ocean systems"): a kelp column of any height from the sea floor, most reaching up to sea
 * level (vanilla kelp stops at about 25 blocks). {@code kelp} names the head block (vanilla kelp or glow kelp); its
 * body block is the one the head grows. The head is placed fully grown, so the column does not keep growing.
 */
public class GiantKelpFeature extends Feature<GiantKelpFeature.Config> {
    public record Config(ResourceLocation kelp, int minHeight, float toSurface, int maxFloor) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.optionalFieldOf("kelp", ResourceLocation.withDefaultNamespace("kelp")).forGetter(Config::kelp),
                Codec.intRange(1, 512).optionalFieldOf("min_height", 12).forGetter(Config::minHeight),
                Codec.floatRange(0, 1).optionalFieldOf("to_surface", 0.75f).forGetter(Config::toSurface),
                Codec.INT.optionalFieldOf("max_floor", 1024).forGetter(Config::maxFloor)
        ).apply(i, Config::new));
    }

    public GiantKelpFeature() { super(Config.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource r = ctx.random();
        Config c = ctx.config();
        BlockPos o = ctx.origin();
        if (o.getY() - 1 > c.maxFloor()) return false;
        if (!level.getBlockState(o).is(Blocks.WATER) || !level.getBlockState(o.below()).isFaceSturdy(level, o.below(), net.minecraft.core.Direction.UP)) return false;
        Block head = BuiltInRegistries.BLOCK.get(c.kelp());
        if (!(head instanceof GrowingPlantHeadBlock)) return false;
        Block body = BuiltInRegistries.BLOCK.get(c.kelp().withSuffix("_plant"));
        if (body == Blocks.AIR) body = Blocks.KELP_PLANT;
        // free water column above the floor
        BlockPos.MutableBlockPos p = o.mutable();
        int top = o.getY();
        while (top + 1 < level.getMaxBuildHeight() && level.getBlockState(p.setY(top + 1)).is(Blocks.WATER)
                && level.getFluidState(p).is(Fluids.WATER) && level.getBlockState(p.above()).getFluidState().is(Fluids.WATER)) top++;
        int room = top - o.getY();          // highest head stays one block under the water surface
        if (room < c.minHeight()) return false;
        int len = r.nextFloat() < c.toSurface() ? room : c.minHeight() + r.nextInt(Math.max(1, room - c.minHeight()));
        BlockState bodyState = body.defaultBlockState();
        for (int y = o.getY(); y < o.getY() + len; y++) level.setBlock(p.setY(y), bodyState, 2);
        level.setBlock(p.setY(o.getY() + len), head.defaultBlockState().setValue(GrowingPlantHeadBlock.AGE, 25), 2);
        return true;
    }
}
