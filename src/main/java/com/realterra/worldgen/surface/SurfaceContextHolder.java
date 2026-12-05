package com.realterra.worldgen.surface;

import net.minecraft.world.level.biome.BiomeSource;

public final class SurfaceContextHolder {
    private SurfaceContextHolder() {}
    /** Set while NoiseBasedChunkGenerator.buildSurface runs on this thread. */
    public static final ThreadLocal<BiomeSource> BIOME_SOURCE = new ThreadLocal<>();
}
