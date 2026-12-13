package com.realterra.worldgen.density;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.config.RealTerraConfig;
import com.realterra.worldgen.TerrainConstants;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.DensityFunction;

import static com.realterra.worldgen.TerrainConstants.*;

/**
 * The world-wide base landscape: turns continentalness, erosion and ridges (weirdness) into a
 * surface height in blocks. 2D; wrap it in flat_cache/cache_2d in JSON.
 *
 * output = height     surface Y of the base landscape
 * output = steepness  0..1 slope of that surface (1 = about 56 degrees or steeper)
 * output = base       G4: the continental profile alone (no hills, mountains or valleys), vertically scaled
 * output = inland     G4: 0..1 share of inland relief (0 at the coast and at sea)
 */
public record TerrainHeight(DensityFunction continents, DensityFunction erosion, DensityFunction ridges, DensityFunction spurs, Output output)
        implements DensityFunction {

    public enum Output implements StringRepresentable {
        HEIGHT("height"), STEEPNESS("steepness"), BASE("base"), INLAND("inland");
        public static final Codec<Output> CODEC = StringRepresentable.fromEnum(Output::values);
        private final String name;
        Output(String n) { this.name = n; }
        @Override public String getSerializedName() { return name; }
    }

    public static final MapCodec<TerrainHeight> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("continents").forGetter(TerrainHeight::continents),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("erosion").forGetter(TerrainHeight::erosion),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("ridges").forGetter(TerrainHeight::ridges),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("spurs").forGetter(TerrainHeight::spurs),
            Output.CODEC.fieldOf("output").forGetter(TerrainHeight::output)
    ).apply(i, TerrainHeight::new));
    public static final KeyDispatchDataCodec<TerrainHeight> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    @Override
    public double compute(FunctionContext ctx) {
        if (output == Output.HEIGHT) return heightAt(ctx);
        if (output == Output.BASE) return scaled(piecewise(continents.compute(ctx), CONT_KNOTS, CONT_HEIGHTS));
        if (output == Output.INLAND) return smoothstep(INLAND_START, INLAND_FULL, continents.compute(ctx));
        int x = ctx.blockX(), z = ctx.blockZ(), d = STEEPNESS_STEP;
        double e = heightAt(new SinglePointContext(x + d, 0, z)), w = heightAt(new SinglePointContext(x - d, 0, z));
        double n = heightAt(new SinglePointContext(x, 0, z - d)), s = heightAt(new SinglePointContext(x, 0, z + d));
        double slope = Math.max(Math.abs(e - w), Math.abs(s - n)) / (2.0 * d);
        return Mth.clamp(slope / 1.5, 0.0, 1.0);
    }

    private double heightAt(FunctionContext ctx) {
        return height(continents.compute(ctx), erosion.compute(ctx), ridges.compute(ctx), spurs.compute(ctx));
    }

    /** Ridged line shape: 1 on the zero contour of a noise, falling to 0 at |n| >= width. */
    public static double ridgeLine(double n, double width) {
        double t = Mth.clamp(1.0 - Math.abs(n) / width, 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }

    /**
     * @param c continentalness  @param e erosion  @param r ridge noise (also the biome weirdness)
     * @param sp spur noise: higher-frequency ridges that branch off the main chains
     */
    public static double height(double c, double e, double r, double sp) {
        double base = piecewise(c, CONT_KNOTS, CONT_HEIGHTS);
        double inland = smoothstep(INLAND_START, INLAND_FULL, c);

        double mountain = smoothstep(MOUNTAIN_EROSION_START, MOUNTAIN_EROSION_FULL, e);
        double hills = smoothstep(HILL_EROSION_START, HILL_EROSION_FULL, e) * (1.0 - mountain);
        double chain = ridgeLine(r, RIDGE_WIDTH);           // main ranges along winding lines
        double spur = ridgeLine(sp, SPUR_WIDTH);            // side ridges
        double ridge = Math.pow(chain, RIDGE_EXPONENT) * (0.62 + 0.38 * spur) + 0.22 * spur * chain * (1.0 - chain);

        double relief = 0;
        relief += mountain * (MOUNTAIN_BASE * (0.5 + 0.5 * spur) + MOUNTAIN_PEAK * ridge * (0.4 + 0.6 * mountain));
        relief += hills * HILL_HEIGHT * (0.35 * chain + 0.65 * spur);
        // valley floors away from ridge lines
        double valley = (1.0 - chain) * (1.0 - spur) * VALLEY_DEPTH * (1.0 - 0.6 * mountain);
        double land = base + inland * (relief - valley);
        if (inland > 0 && base > SEA_LEVEL) land = Math.max(land, SEA_LEVEL + 2.0 - (1.0 - inland) * 6.0);
        // gentle relief on the sea floor
        land += (1.0 - inland) * Mth.clamp((SEA_LEVEL - base) / 60.0, 0.0, 1.0) * SEAFLOOR_RELIEF * (spur - 0.5);

        return scaled(land);
    }

    static double scaled(double land) {
        double v = RealTerraConfig.get().verticalScale / 2.5;
        if (land > SEA_LEVEL) land = SEA_LEVEL + (land - SEA_LEVEL) * v;
        return Mth.clamp(land, MIN_Y + 16, MAX_Y - 32);
    }

    static double smoothstep(double edge0, double edge1, double x) {
        double t = Mth.clamp((x - edge0) / (edge1 - edge0), 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }

    static double piecewise(double x, double[] xs, double[] ys) {
        if (x <= xs[0]) return ys[0];
        for (int i = 1; i < xs.length; i++) {
            if (x <= xs[i]) {
                double t = (x - xs[i - 1]) / (xs[i] - xs[i - 1]);
                t = t * t * (3.0 - 2.0 * t);
                return ys[i - 1] + (ys[i] - ys[i - 1]) * t;
            }
        }
        return ys[ys.length - 1];
    }

    @Override public void fillArray(double[] ds, ContextProvider p) { p.fillAllDirectly(ds, this); }
    @Override public DensityFunction mapAll(Visitor v) {
        return v.apply(new TerrainHeight(continents.mapAll(v), erosion.mapAll(v), ridges.mapAll(v), spurs.mapAll(v), output));
    }
    @Override public double minValue() { return output == Output.HEIGHT || output == Output.BASE ? MIN_Y : 0; }
    @Override public double maxValue() { return output == Output.HEIGHT || output == Output.BASE ? MAX_Y : 1; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
