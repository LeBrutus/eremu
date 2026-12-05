package com.realterra.mixin;

import com.realterra.worldgen.surface.SurfaceContextHolder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Exposes the generator's biome source to surface rules on the generating thread (for realterra:dithered_biome). */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class SurfaceBiomeSourceMixin {
    @Inject(method = "buildSurface(Lnet/minecraft/server/level/WorldGenRegion;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/chunk/ChunkAccess;)V", at = @At("HEAD"))
    private void realterra$enter(WorldGenRegion region, StructureManager sm, RandomState rs, ChunkAccess chunk, CallbackInfo ci) {
        SurfaceContextHolder.BIOME_SOURCE.set(((ChunkGenerator) (Object) this).getBiomeSource());
    }

    @Inject(method = "buildSurface(Lnet/minecraft/server/level/WorldGenRegion;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/chunk/ChunkAccess;)V", at = @At("RETURN"))
    private void realterra$exit(WorldGenRegion region, StructureManager sm, RandomState rs, ChunkAccess chunk, CallbackInfo ci) {
        SurfaceContextHolder.BIOME_SOURCE.remove();
    }
}
