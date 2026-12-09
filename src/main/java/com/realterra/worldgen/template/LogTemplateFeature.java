package com.realterra.worldgen.template;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.worldgen.placement.StructureGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

import java.util.List;

/**
 * {@code realterra:log_template} (spec Part B 6.5): a fallen log, stump or broken trunk from the templates.
 * Markers: stripped oak wood becomes the wood of the biome's main tree (axis kept), cut red sandstone slab its bark
 * slab (type kept); moss and mushrooms stay. Skipped on slopes steeper than {@code max_slope} over the template.
 */
public class LogTemplateFeature extends Feature<LogTemplateFeature.Config> {
    public record Config(String kind, String wood, int maxSlope) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("kind").forGetter(Config::kind),
                Codec.STRING.fieldOf("wood").forGetter(Config::wood),
                Codec.intRange(0, 16).optionalFieldOf("max_slope", 2).forGetter(Config::maxSlope)
        ).apply(i, Config::new));
    }

    public LogTemplateFeature() { super(Config.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        Config c = ctx.config();
        WorldGenLevel level = ctx.level();
        TemplateLibrary lib = TemplateLibrary.get(level.getServer().getResourceManager());
        List<TemplateLibrary.Template> l = lib.logs.get(c.kind());
        if (l == null || l.isEmpty()) return false;
        RandomSource r = ctx.random();
        TemplateLibrary.Template t = l.get(r.nextInt(l.size()));
        BlockPos o = ctx.origin();
        BlockState below = level.getBlockState(o.below());
        if (!(below.is(BlockTags.DIRT) || below.is(BlockTags.SAND) || below.is(Blocks.GRAVEL)) || !level.getFluidState(o).isEmpty()) return false;
        if (!TemplatePlacer.fits(level, o, t.radius())) return false;
        if (TemplatePlacer.groundSpread(level, o, t.radius()) > c.maxSlope()) return false;
        if (StructureGuard.near(level, o, t.radius() + 2)) return false;
        place(level, o, t, c.wood(), r);
        return true;
    }

    public static void place(WorldGenLevel level, BlockPos o, TemplateLibrary.Template t, String wood, RandomSource r) {
        Block w = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(wood + "_wood"));
        Block slab = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("realterra", ResourceLocation.parse(wood).getPath() + "_bark_slab"));
        if (w == Blocks.AIR) w = Blocks.OAK_WOOD;
        if (slab == Blocks.AIR) slab = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("realterra", "oak_bark_slab"));
        Block fw = w, fs = slab;
        Rotation rot = Rotation.values()[r.nextInt(4)];
        Mirror mirror = r.nextBoolean() ? Mirror.NONE : Mirror.FRONT_BACK;
        TemplatePlacer.place(level, o, t, rot, mirror, TemplatePlacer.Mode.SOLID, 0, (s, x, y, z) -> {
            if (s.is(Blocks.STRIPPED_OAK_WOOD)) return fw.defaultBlockState().setValue(RotatedPillarBlock.AXIS, s.getValue(RotatedPillarBlock.AXIS));
            if (s.is(Blocks.CUT_RED_SANDSTONE_SLAB) && fs instanceof SlabBlock) return fs.defaultBlockState().setValue(SlabBlock.TYPE, s.getValue(SlabBlock.TYPE));
            return s;
        });
    }
}
