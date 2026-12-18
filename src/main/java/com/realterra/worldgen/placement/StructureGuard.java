package com.realterra.worldgen.placement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.RealTerra;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code realterra:outside_structures}: keeps a feature out of structures (villages above all, whose villagers a
 * boulder, tree or slab would bury). Passes only if the position is more than {@code margin} blocks outside the
 * bounding box of every structure start referenced by the 3x3 chunks around it. Boxes are 3D, so a mineshaft deep
 * below does not stop a tree on the surface. {@link #near} is the same test for features that cover a whole chunk.
 */
public class StructureGuard extends PlacementFilter {
    public static final MapCodec<StructureGuard> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("margin", 4).forGetter(f -> f.margin)
    ).apply(i, StructureGuard::new));
    public static final PlacementModifierType<StructureGuard> TYPE = () -> CODEC;

    private final int margin;

    public StructureGuard(int margin) { this.margin = margin; }

    @Override
    protected boolean shouldPlace(PlacementContext ctx, RandomSource random, BlockPos pos) {
        return !near(ctx.getLevel(), pos, margin);
    }

    @Override public PlacementModifierType<?> type() { return TYPE; }

    public static void register() {
        Registry.register(BuiltInRegistries.PLACEMENT_MODIFIER_TYPE, RealTerra.id("outside_structures"), TYPE);
    }

    private record Boxes(Object level, long chunk, List<BoundingBox> boxes) {}
    private static final ThreadLocal<Boxes> LAST = new ThreadLocal<>();

    /** Whether pos lies within margin blocks of a structure's bounding box. */
    public static boolean near(WorldGenLevel level, BlockPos pos, int margin) {
        for (BoundingBox b : boxes(level, new ChunkPos(pos)))
            if (pos.getX() >= b.minX() - margin && pos.getX() <= b.maxX() + margin && pos.getZ() >= b.minZ() - margin
                    && pos.getZ() <= b.maxZ() + margin && pos.getY() >= b.minY() - margin && pos.getY() <= b.maxY() + margin + 8)
                return true;
        return false;
    }

    /** Bounding boxes of the structures that reach the 3x3 chunks around c (cached for the last chunk asked). */
    public static List<BoundingBox> boxes(WorldGenLevel level, ChunkPos c) {
        Boxes last = LAST.get();
        if (last != null && last.level == level && last.chunk == c.toLong()) return last.boxes;
        List<BoundingBox> out = new ArrayList<>();
        LongOpenHashSet seen = new LongOpenHashSet();
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            ChunkAccess ch = level.getChunk(c.x + dx, c.z + dz, ChunkStatus.STRUCTURE_REFERENCES, false);
            if (ch == null) continue;
            for (var e : ch.getAllReferences().entrySet()) {
                for (long ref : e.getValue()) {
                    long key = ref * 31 + System.identityHashCode(e.getKey());
                    if (!seen.add(key)) continue;
                    ChunkAccess start;
                    try {
                        start = level.getChunk(ChunkPos.getX(ref), ChunkPos.getZ(ref), ChunkStatus.STRUCTURE_STARTS, false);
                    } catch (RuntimeException outsideRegion) {
                        continue;
                    }
                    if (start == null) continue;
                    StructureStart s = start.getStartForStructure(e.getKey());
                    // G4b: the pieces, not the structure's overall box: a mineshaft's or a village's overall box
                    // covers open ground above the tunnels and between the houses, where half-steps and plants
                    // were refused (a third of the steps in the Black Forest and on the South Iceland coast)
                    if (s != null && s.isValid()) for (var p : s.getPieces()) out.add(p.getBoundingBox());
                }
            }
        }
        LAST.set(new Boxes(level, c.toLong(), out));
        return out;
    }
}
