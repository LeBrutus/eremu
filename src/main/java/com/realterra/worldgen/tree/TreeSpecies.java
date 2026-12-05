package com.realterra.worldgen.tree;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

import java.util.Map;
import java.util.Optional;

/**
 * One tree species: a build style, its blocks and its shape parameters (spec "Trees and vegetation"). Lives in the
 * configured feature JSON (realterra:tree/&lt;species&gt;), so every value can be tuned without code. Parameter keys
 * and defaults are listed in {@link TreeBuilder}.
 *
 * @param style   conifer, broadleaf, umbrella, jungle, mangrove, shrub, or a signature style: redwood,
 *                dragons_blood, baobab, palm, red_pine
 * @param wood    the trunk and branch block (a wood block: bark on all faces)
 * @param slab    the bark slab of the same wood, for tapering and smoothing
 * @param leaves  main leaves
 * @param accent  second leaves for depth, mixed in clumps (fraction {@code accent_chance})
 */
public record TreeSpecies(String name, String style, BlockState wood, Optional<BlockState> slab, BlockState leaves,
                          Optional<BlockState> accent, Map<String, Float> params) implements FeatureConfiguration {
    public static final Codec<TreeSpecies> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("name").forGetter(TreeSpecies::name),
            Codec.STRING.fieldOf("style").forGetter(TreeSpecies::style),
            BlockState.CODEC.fieldOf("wood").forGetter(TreeSpecies::wood),
            BlockState.CODEC.optionalFieldOf("slab").forGetter(TreeSpecies::slab),
            BlockState.CODEC.fieldOf("leaves").forGetter(TreeSpecies::leaves),
            BlockState.CODEC.optionalFieldOf("accent").forGetter(TreeSpecies::accent),
            Codec.unboundedMap(Codec.STRING, Codec.FLOAT).optionalFieldOf("params", Map.of()).forGetter(TreeSpecies::params)
    ).apply(i, TreeSpecies::new));

    public double p(String key, double def) {
        Float v = params.get(key);
        return v == null ? def : v;
    }
}
