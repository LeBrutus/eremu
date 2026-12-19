package com.realterra.mixin;

import com.realterra.worldgen.feature.SlabSmoothingFeature;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkPyramid;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStatusTasks;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.CompletableFuture;

/**
 * G4b (owner review §4): the half-step pass runs at the start of the chunk's light step. Vanilla starts it only once
 * all eight neighbours have finished their features, so nothing a neighbour places (boulders, basalt columns, coastal
 * sand) can land on the chunk afterwards. The region is built with the features step, which allows writes to the
 * chunk; the light step's cache holds the neighbours the pass reads.
 */
@Mixin(ChunkStatusTasks.class)
public abstract class SlabPassMixin {
    @Inject(method = "light", at = @At("HEAD"))
    private static void realterra$slabPass(WorldGenContext ctx, ChunkStep step, StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk,
                                           CallbackInfoReturnable<CompletableFuture<ChunkAccess>> cir) {
        if (!(chunk instanceof ProtoChunk) || ctx.level().dimension() != Level.OVERWORLD) return;
        ChunkStep features = ChunkPyramid.GENERATION_PYRAMID.getStepTo(ChunkStatus.FEATURES);
        WorldGenRegion region = new WorldGenRegion(ctx.level(), cache, features, chunk);
        SlabSmoothingFeature.smoothChunk(region, chunk.getPos());
        // G4 §10: no still water standing as a wall (after the half-steps, which may lower a bank)
        if (!com.realterra.RealTerra.isBenchmark(region)) com.realterra.worldgen.feature.WaterSeal.sealChunk(region, chunk);
    }
}
