package com.realterra.worldgen.placement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.RealTerra;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

/**
 * {@code realterra:altitude}: altitude zones for features. Always passes below {@code full_below}, never above
 * {@code none_above}, and with a chance falling linearly in between (montane trees thin out towards the treeline).
 * Nothing passes below {@code min_y}.
 */
public class AltitudeFilter extends PlacementFilter {
    public static final MapCodec<AltitudeFilter> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("min_y", Integer.MIN_VALUE).forGetter(f -> f.minY),
            Codec.INT.fieldOf("full_below").forGetter(f -> f.fullBelow),
            Codec.INT.fieldOf("none_above").forGetter(f -> f.noneAbove)
    ).apply(i, AltitudeFilter::new));
    public static final PlacementModifierType<AltitudeFilter> TYPE = () -> CODEC;

    private final int minY, fullBelow, noneAbove;

    public AltitudeFilter(int minY, int fullBelow, int noneAbove) { this.minY = minY; this.fullBelow = fullBelow; this.noneAbove = noneAbove; }

    @Override
    protected boolean shouldPlace(PlacementContext ctx, RandomSource random, BlockPos pos) {
        int y = pos.getY();
        if (y < minY || y >= noneAbove) return false;
        if (y < fullBelow) return true;
        return random.nextFloat() < (noneAbove - y) / (float) (noneAbove - fullBelow);
    }

    @Override public PlacementModifierType<?> type() { return TYPE; }

    public static void register() {
        Registry.register(BuiltInRegistries.PLACEMENT_MODIFIER_TYPE, RealTerra.id("altitude"), TYPE);
    }
}
