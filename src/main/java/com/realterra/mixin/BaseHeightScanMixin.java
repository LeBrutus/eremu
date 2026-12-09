package com.realterra.mixin;

import com.realterra.worldgen.placement.WiredMasks;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import org.apache.commons.lang3.mutable.MutableObject;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Predicate;

/**
 * B10 (real-world speed): {@code getBaseHeight} scans a column top-down cell by cell until the heightmap predicate
 * matches. Our world reaches Y 1024, so a query for ground at Y 80 evaluated about 115 cells of full 3D density first.
 * Streams Reflowing, structures and spawn search call it millions of times. For RealTerra's router the scan now
 * starts {@code BaseHeightScan.MARGIN} blocks above the larger of the 2D terrain height and the sea level: everything above is air
 * (checked by the self test, which compares both scans). The block-array variant (getBaseColumn) is left alone.
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class BaseHeightScanMixin {

    @Shadow @Final private Holder<NoiseGeneratorSettings> settings;

    @ModifyVariable(method = "iterateNoiseColumn", at = @At(value = "STORE", ordinal = 0), index = 25, require = 0)
    private int realterra$startNearSurface(int topCell, LevelHeightAccessor level, RandomState state, int x, int z,
                                            MutableObject<NoiseColumn> column, Predicate<BlockState> stop) {
        if (column != null || com.realterra.worldgen.BaseHeightScan.FULL_SCAN.get()) return topCell;
        NoiseGeneratorSettings ns = settings.value();
        NoiseSettings noise = ns.noiseSettings().clampToHeightAccessor(level);
        double top = WiredMasks.groundTop(state, x, z, noise.getCellWidth());
        if (Double.isNaN(top)) return topCell;
        int cellH = noise.getCellHeight();
        double est = Math.max(top, ns.seaLevel());
        int cell = Mth.floorDiv((int) Math.ceil(est) + com.realterra.worldgen.BaseHeightScan.MARGIN, cellH) + 1 - Mth.floorDiv(noise.minY(), cellH);
        com.realterra.worldgen.BaseHeightScan.FAST.incrementAndGet();
        return Mth.clamp(cell, 0, topCell);
    }

    /**
     * B10: noise filling ({@code fillFromNoise}) evaluates every cell from the world bottom to Y 1024, four times the
     * volume of a vanilla world, though the ground rarely rises above Y 250. For RealTerra's router the filled cells
     * now end {@code BaseHeightScan.MARGIN} blocks above the highest possible ground of the chunk (2D height and 3D
     * landform tops over the chunk's noise cell corners) or the sea level; everything above is air in any case.
     */
    @ModifyVariable(method = "fillFromNoise", at = @At(value = "STORE", ordinal = 0), index = 8, require = 0)
    private int realterra$fillOnlyToGround(int cellCountY, Blender blender, RandomState state, StructureManager structures, ChunkAccess chunk) {
        if (cellCountY <= 0 || !blender.equals(Blender.empty())) return cellCountY;
        NoiseGeneratorSettings ns = settings.value();
        NoiseSettings noise = ns.noiseSettings().clampToHeightAccessor(chunk.getHeightAccessorForGeneration());
        int cellW = noise.getCellWidth(), cellH = noise.getCellHeight();
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        double top = Double.NEGATIVE_INFINITY;
        for (int i = 0; i <= 16; i += cellW) for (int j = 0; j <= 16; j += cellW) {
            double t = WiredMasks.groundTop(state, x0 + i, z0 + j, cellW);
            if (Double.isNaN(t)) return cellCountY;
            top = Math.max(top, t);
        }
        double est = Math.max(top, ns.seaLevel());
        int cells = Mth.floorDiv((int) Math.ceil(est) + com.realterra.worldgen.BaseHeightScan.MARGIN - noise.minY(), cellH) + 2;
        int out = Mth.clamp(cells, 1, cellCountY);
        if (com.realterra.worldgen.BaseHeightScan.FILL_CELLS.getAndAdd(out) == 0)
            com.realterra.RealTerra.LOGGER.info("RealTerra: noise fill limited to the ground ({} of {} cells in the first chunk)", out, cellCountY);
        com.realterra.worldgen.BaseHeightScan.FILL_CELLS_FULL.addAndGet(cellCountY);
        return out;
    }
}
