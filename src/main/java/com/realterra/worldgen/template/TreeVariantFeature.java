package com.realterra.worldgen.template;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.worldgen.placement.StructureGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code realterra:tree_variant} (spec Part B 6.3): a tree of a section 3 species from the owner's templates, through
 * {@code tree_variants.json} (folder, sizes, swaps). Size weights per biome (default small 40, medium 50, big 10);
 * landmarks only when {@code landmark} is set (rare landmark features). Ground must be soil (or sand where allowed),
 * vary by at most 3 / 4 / 5 blocks over the footprint (small / medium / big and landmark), lie outside structures, and
 * the trunk must not run into another tree's trunk.
 */
public class TreeVariantFeature extends Feature<TreeVariantFeature.Config> {
    public record Config(String variant, double small, double medium, double big, boolean landmark, boolean sand, int maxWater, int raise)
            implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("variant").forGetter(Config::variant),
                Codec.DOUBLE.optionalFieldOf("small", 0.4).forGetter(Config::small),
                Codec.DOUBLE.optionalFieldOf("medium", 0.5).forGetter(Config::medium),
                Codec.DOUBLE.optionalFieldOf("big", 0.1).forGetter(Config::big),
                Codec.BOOL.optionalFieldOf("landmark", false).forGetter(Config::landmark),
                Codec.BOOL.optionalFieldOf("sand", false).forGetter(Config::sand),
                Codec.intRange(0, 16).optionalFieldOf("max_water", 0).forGetter(Config::maxWater),
                Codec.intRange(0, 3).optionalFieldOf("raise", 3).forGetter(Config::raise)
        ).apply(i, Config::new));
    }

    public TreeVariantFeature() { super(Config.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        Config c = ctx.config();
        WorldGenLevel level = ctx.level();
        TemplateLibrary lib = TemplateLibrary.get(level.getServer().getResourceManager());
        var v = lib.variants.get(c.variant());
        if (v == null) return false;
        RandomSource r = ctx.random();
        TemplateLibrary.Template t = pick(lib, v, c, r);
        if (t == null) return false;
        return place(level, ctx.origin(), t, v, r, c.sand(), c.maxWater(), c.raise(), true);
    }

    /** Picks a template: a size by the weights among the sizes this variant has, then one template of that size. */
    static TemplateLibrary.Template pick(TemplateLibrary lib, TreeVariants.Variant v, Config c, RandomSource r) {
        if (c.landmark()) {
            List<TemplateLibrary.Template> l = lib.trees(v.landmarkFolder() != null ? v.landmarkFolder() : v.folder(), List.of("landmark"));
            return l.isEmpty() ? null : l.get(r.nextInt(l.size()));
        }
        String[] sizes = {"small", "medium", "big"};
        double[] w = {c.small(), c.medium(), c.big()};
        List<List<TemplateLibrary.Template>> by = new ArrayList<>();
        double total = 0;
        for (int i = 0; i < 3; i++) {
            List<TemplateLibrary.Template> l = v.sizes().isEmpty() || v.sizes().contains(sizes[i]) ? lib.trees(v.folder(), List.of(sizes[i])) : List.of();
            by.add(l);
            if (l.isEmpty()) w[i] = 0;
            total += w[i];
        }
        if (total <= 0) {
            // a variant of landmarks only (coast_redwood_giant) or one size not in the weights: any allowed template
            List<TemplateLibrary.Template> l = lib.trees(v.folder(), v.sizes());
            return l.isEmpty() ? null : l.get(r.nextInt(l.size()));
        }
        double x = r.nextDouble() * total;
        for (int i = 0; i < 3; i++) {
            if (x < w[i]) return by.get(i).get(r.nextInt(by.get(i).size()));
            x -= w[i];
        }
        return by.get(1).isEmpty() ? null : by.get(1).get(r.nextInt(by.get(1).size()));
    }

    /** Ground checks and placement of one tree template with the variant's swaps; origin is the first block above ground. */
    public static boolean place(WorldGenLevel level, BlockPos origin, TemplateLibrary.Template t, TreeVariants.Variant v, RandomSource r,
                                boolean sand, int maxWater, int raise, boolean checks) {
        int radius = t.radius();
        if (!TemplatePlacer.fits(level, origin, radius)) return false;
        if (checks) {
            BlockState below = level.getBlockState(origin.below());
            boolean soil = below.is(BlockTags.DIRT) || below.is(Blocks.MUD) || sand && below.is(BlockTags.SAND);
            if (!soil) return false;
            if (TemplatePlacer.water(level, origin) > maxWater) return false;
            int limit = switch (t.size()) { case "small" -> 3; case "medium" -> 4; default -> 5; };
            if (TemplatePlacer.groundSpread(level, origin, Math.min(radius, Math.max(2, radius * 2 / 3))) > limit) return false;
            if (StructureGuard.near(level, origin, radius + 2)) return false;
        }
        Rotation rot = Rotation.values()[r.nextInt(4)];
        Mirror mirror = r.nextBoolean() ? Mirror.NONE : Mirror.FRONT_BACK;
        if (checks && TemplatePlacer.hitsTrunk(level, origin, t, rot, mirror)) return false;
        int pick = TreeVariants.leafPick(v, r.nextDouble(), r.nextDouble());
        int lift = t.size().equals("landmark") || raise <= 0 ? 0 : r.nextInt(raise + 1);
        TemplatePlacer.place(level, origin, t, rot, mirror, TemplatePlacer.Mode.TREE, lift, (s, x, y, z) -> TreeVariants.swap(v, pick, s));
        return true;
    }
}
