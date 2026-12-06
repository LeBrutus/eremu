package com.realterra.worldgen.density;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.worldgen.TerrainConstants;
import com.realterra.worldgen.biome.CellLayout;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.BitSet;
import java.util.List;

/**
 * {@code realterra:cell_mask}: 0..1 mask of the cells of some biomes ({@link CellLayout}), for landform archetypes.
 * 1 inside, falling to 0 at the border with any other biome's cell over {@code fade} blocks, so a landform fades out
 * by distance to its cell edge. Land biomes also fade out towards the sea: 0 where the base height is at
 * {@code land_lo}, 1 from {@code land_hi}. Ocean biomes fade in from the shore: full where the base terrain is
 * {@code ocean_ramp} blocks below sea level. 2D; cache in JSON.
 */
public final class CellMask implements DensityFunction {

    public static final MapCodec<CellMask> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            NoiseHolder.CODEC.fieldOf("noise").forGetter(m -> m.noise),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("height").forGetter(m -> m.height),
            Codec.STRING.listOf().fieldOf("biomes").forGetter(m -> m.biomes),
            Codec.DOUBLE.optionalFieldOf("fade", 80.0).forGetter(m -> m.fade),
            Codec.DOUBLE.optionalFieldOf("land_lo", 63.0).forGetter(m -> m.landLo),
            Codec.DOUBLE.optionalFieldOf("land_hi", 70.0).forGetter(m -> m.landHi),
            Codec.DOUBLE.optionalFieldOf("ocean_ramp", 0.0).forGetter(m -> m.oceanRamp)
    ).apply(i, CellMask::new));
    public static final KeyDispatchDataCodec<CellMask> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    final NoiseHolder noise;
    final DensityFunction height;
    final List<String> biomes;
    final double fade, landLo, landHi, oceanRamp;
    private final BitSet set = new BitSet();
    private final boolean ocean;

    public CellMask(NoiseHolder noise, DensityFunction height, List<String> biomes, double fade, double landLo, double landHi, double oceanRamp) {
        this.noise = noise; this.height = height; this.biomes = biomes; this.fade = fade;
        this.landLo = landLo; this.landHi = landHi; this.oceanRamp = oceanRamp;
        boolean oc = !biomes.isEmpty();
        for (String b : biomes) {
            int k = CellLayout.index(b);
            if (k < 0) throw new IllegalArgumentException("cell_mask: " + b + " is not in realterra_cells.json");
            set.set(k);
            oc &= CellLayout.entry(k).ocean;
        }
        this.ocean = oc;
    }

    /** Identity of the mask across wiring (the biome list and fades). */
    public Object key() { return List.of(biomes, fade, landLo, landHi, oceanRamp); }

    public List<String> biomes() { return biomes; }

    @Override
    public double compute(FunctionContext ctx) {
        if (noise.noise() == null) return 0;
        CellLayout l = CellLayout.of(BiomeCells.seed(noise), height);
        double h = height.compute(ctx);
        double side;
        if (ocean) side = oceanRamp <= 0 ? (h < TerrainConstants.SEA_LEVEL ? 1 : 0)
                : Math.max(0, Math.min(1, (TerrainConstants.SEA_LEVEL - h) / oceanRamp));
        else side = smooth((h - landLo) / (landHi - landLo));
        if (side <= 0) return 0;
        return side * l.membership(ctx.blockX(), ctx.blockZ(), h, set, fade);
    }

    static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    @Override
    public boolean equals(Object o) {
        return o == this || o instanceof CellMask m && m.noise.equals(noise) && m.height.equals(height) && m.key().equals(key());
    }

    @Override public int hashCode() { return java.util.Objects.hash(noise, height, biomes, fade); }
    @Override public void fillArray(double[] ds, ContextProvider p) { p.fillAllDirectly(ds, this); }
    @Override public DensityFunction mapAll(Visitor v) {
        return v.apply(new CellMask(v.visitNoise(noise), height.mapAll(v), biomes, fade, landLo, landHi, oceanRamp));
    }
    @Override public double minValue() { return 0; }
    @Override public double maxValue() { return 1; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
