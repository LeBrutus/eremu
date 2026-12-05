package com.realterra.worldgen.tree;

import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;

/** realterra:tree — a generated species, built fresh for every tree from its own seed so forests never repeat. */
public class GeneratedTreeFeature extends Feature<TreeSpecies> {
    public GeneratedTreeFeature() { super(TreeSpecies.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<TreeSpecies> ctx) {
        TreeSpecies sp = ctx.config();
        long seed = ctx.random().nextLong();
        TreeBuilder.Shape shape = TreeBuilder.build(sp, seed);
        if (!TreePlacer.groundOk(ctx.level(), ctx.origin(), shape.trunkRadius(), (int) sp.p("max_slope", 3), sp.p("sand", 0) > 0,
                (int) sp.p("max_water", 0))) return false;
        TreePlacer.place(ctx.level(), ctx.origin(), shape.blocks(), Rotation.NONE, Mirror.NONE);
        return true;
    }
}
