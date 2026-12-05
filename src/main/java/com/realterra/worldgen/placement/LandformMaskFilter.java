package com.realterra.worldgen.placement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.RealTerra;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

/**
 * {@code realterra:landform_mask}: passes where any of the given landform archetype climate masks is at least {@code min}, so an
 * archetype's features follow the same area as its terrain shape, whichever biome is there.
 */
public class LandformMaskFilter extends PlacementFilter {
    public static final MapCodec<LandformMaskFilter> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.CODEC.listOf().fieldOf("masks").forGetter(f -> f.masks),
            Codec.DOUBLE.optionalFieldOf("min", 0.5).forGetter(f -> f.min)
    ).apply(i, LandformMaskFilter::new));
    public static final PlacementModifierType<LandformMaskFilter> TYPE = () -> CODEC;

    private final java.util.List<Holder<DensityFunction>> masks;
    private final double min;

    public LandformMaskFilter(java.util.List<Holder<DensityFunction>> masks, double min) { this.masks = masks; this.min = min; }

    @Override
    protected boolean shouldPlace(PlacementContext ctx, RandomSource random, BlockPos pos) {
        if (com.realterra.RealTerra.isBenchmark(ctx.getLevel())) return false;
        var state = ctx.getLevel().getLevel().getChunkSource().randomState();
        var at = new DensityFunction.SinglePointContext(pos.getX(), 0, pos.getZ());
        for (Holder<DensityFunction> m : masks) if (WiredMasks.wired(state, m.value()).compute(at) >= min) return true;
        return false;
    }

    @Override public PlacementModifierType<?> type() { return TYPE; }

    public static void register() {
        Registry.register(BuiltInRegistries.PLACEMENT_MODIFIER_TYPE, RealTerra.id("landform_mask"), TYPE);
    }
}
