package com.realterra.worldgen.density;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.worldgen.biome.CellLayout;
import com.realterra.worldgen.density.archetype.Cells;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * {@code realterra:biome_cells}: the climate the cell layout ({@link CellLayout}) reports at a point, for the noise
 * router's temperature and vegetation slots (Streams Reflowing reads wetness and stream width from them). Each biome
 * has fixed values; they blend across a cell border over {@link #BLEND} blocks. {@code noise} only seeds the layout;
 * {@code height} is the base terrain height the layout classifies cells by. Also the handle the biome source uses to
 * reach the seeded layout.
 */
public record BiomeCells(NoiseHolder noise, DensityFunction height, Output output) implements DensityFunction {

    public static final double BLEND = 64;

    public enum Output implements StringRepresentable {
        TEMPERATURE("temperature"), HUMIDITY("humidity");
        public static final Codec<Output> CODEC = StringRepresentable.fromEnum(Output::values);
        private final String name;
        Output(String n) { this.name = n; }
        @Override public String getSerializedName() { return name; }
    }

    public static final MapCodec<BiomeCells> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            NoiseHolder.CODEC.fieldOf("noise").forGetter(BiomeCells::noise),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("height").forGetter(BiomeCells::height),
            Output.CODEC.fieldOf("output").forGetter(BiomeCells::output)
    ).apply(i, BiomeCells::new));
    public static final KeyDispatchDataCodec<BiomeCells> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    /** Seed of the layout from a world-seeded noise (density functions do not see the world seed). */
    public static long seed(NoiseHolder n) { return Cells.seedFrom(n, 4242); }

    /** The seeded layout, or null while the noise is not yet bound to a world. */
    public CellLayout layout() {
        if (noise.noise() == null) return null;
        return CellLayout.of(seed(noise), height);
    }

    private double value(int b) {
        if (b < 0) return 0;
        var e = CellLayout.entry(b);
        return output == Output.TEMPERATURE ? e.temperature : e.humidity;
    }

    @Override
    public double compute(FunctionContext ctx) {
        CellLayout l = layout();
        if (l == null) return 0;
        double h = height.compute(ctx);
        var hit = l.biome(ctx.blockX(), ctx.blockZ(), h, BLEND, new CellLayout.Hit());
        double own = value(hit.biome);
        if (hit.other < 0 || hit.edge >= BLEND) return own;
        double t = 0.5 + 0.5 * hit.edge / BLEND;
        return own * t + value(hit.other) * (1 - t);
    }

    @Override public void fillArray(double[] ds, ContextProvider p) { p.fillAllDirectly(ds, this); }
    @Override public DensityFunction mapAll(Visitor v) { return v.apply(new BiomeCells(v.visitNoise(noise), height.mapAll(v), output)); }
    @Override public double minValue() { return -1; }
    @Override public double maxValue() { return 1; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
