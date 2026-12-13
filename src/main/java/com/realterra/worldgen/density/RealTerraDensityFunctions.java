package com.realterra.worldgen.density;

import com.realterra.RealTerra;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public final class RealTerraDensityFunctions {
    private RealTerraDensityFunctions() {}

    public static void register() {
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id("warped_noise"), WarpedNoise.DATA_CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id("terrain_height"), TerrainHeight.DATA_CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id("climate_mask"), ClimateMask.DATA_CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id("cell_mask"), CellMask.DATA_CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id("biome_cells"), BiomeCells.DATA_CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id("shore_shelf"), ShoreShelf.DATA_CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id("slope_of"), SlopeOf.DATA_CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id("column_cache"), ColumnCache.DATA_CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id("soft_cap"), SoftCap.DATA_CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id("islands"), Islands.DATA_CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id("relief_envelope"), ReliefEnvelope.DATA_CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id("origin_land"), OriginLand.DATA_CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id("uniform"), Uniform.DATA_CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id("giant_caverns"), GiantCaverns.DATA_CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id("erosion_filter"), ErosionFilter.DATA_CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id("river_carve"), com.realterra.worldgen.water.RiverCarve.DATA_CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id("landmarks"), Landmarks.DATA_CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id("landmark_solids"), LandmarkSolids.DATA_CODEC);
        for (var k : com.realterra.worldgen.density.archetype.Landform.Kind.values())
            Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, RealTerra.id(k.id), com.realterra.worldgen.density.archetype.Landform.mapCodec(k));
    }
}
