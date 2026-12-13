package com.realterra.worldgen.density;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * {@code realterra:origin_land} (G4 §2): a bump of {@code amount} continentalness around the world origin, full
 * inside {@code inner} blocks and gone beyond {@code outer}, so the spawn search (which looks near 0, 0) always
 * finds land. Smooth and wide, so it only moves a coastline, it does not draw a round island.
 */
public record OriginLand(double amount, double inner, double outer) implements DensityFunction.SimpleFunction {
    public static final MapCodec<OriginLand> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.DOUBLE.fieldOf("amount").forGetter(OriginLand::amount),
            Codec.DOUBLE.fieldOf("inner").forGetter(OriginLand::inner),
            Codec.DOUBLE.fieldOf("outer").forGetter(OriginLand::outer)
    ).apply(i, OriginLand::new));
    public static final KeyDispatchDataCodec<OriginLand> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    @Override
    public double compute(FunctionContext ctx) {
        double d = Math.sqrt((double) ctx.blockX() * ctx.blockX() + (double) ctx.blockZ() * ctx.blockZ());
        double t = Math.max(0, Math.min(1, (outer - d) / (outer - inner)));
        return amount * t * t * (3 - 2 * t);
    }

    @Override public double minValue() { return Math.min(0, amount); }
    @Override public double maxValue() { return Math.max(0, amount); }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
