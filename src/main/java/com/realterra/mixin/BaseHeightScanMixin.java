package com.realterra.mixin;

import com.realterra.worldgen.placement.WiredMasks;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.state.BlockState;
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
 * starts {@link #MARGIN} blocks above the larger of the 2D terrain height and the sea level: everything above is air
 * (checked by the self test, which compares both scans). The block-array variant (getBaseColumn) is left alone.
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class BaseHeightScanMixin {
    /** Blocks above max(2D height, sea level) where the scan starts; the self test reports the largest overshoot seen. */
    public static final int MARGIN = 48;
    /** Self test: turn the fast start off on this thread to compare with the full scan. */
    public static final ThreadLocal<Boolean> FULL_SCAN = ThreadLocal.withInitial(() -> false);

    @Shadow @Final private Holder<NoiseGeneratorSettings> settings;

    @ModifyVariable(method = "iterateNoiseColumn", at = @At(value = "STORE", ordinal = 0), index = 25, require = 0)
    private int realterra$startNearSurface(int topCell, LevelHeightAccessor level, RandomState state, int x, int z,
                                            MutableObject<NoiseColumn> column, Predicate<BlockState> stop) {
        if (column != null || FULL_SCAN.get()) return topCell;
        DensityFunction h = WiredMasks.heightOrNull(state);
        if (h == null) return topCell;
        NoiseGeneratorSettings ns = settings.value();
        NoiseSettings noise = ns.noiseSettings().clampToHeightAccessor(level);
        int cellH = noise.getCellHeight();
        double est = Math.max(h.compute(new DensityFunction.SinglePointContext(x, 0, z)), ns.seaLevel());
        int cell = Mth.floorDiv((int) Math.ceil(est) + MARGIN, cellH) - Mth.floorDiv(noise.minY(), cellH);
        return Mth.clamp(cell, 0, topCell);
    }
}
