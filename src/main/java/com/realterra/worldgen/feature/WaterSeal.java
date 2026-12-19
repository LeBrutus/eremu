package com.realterra.worldgen.feature;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.Fluids;

/**
 * G4 §10 (owner: "0 water columns with an unsupported vertical water face"): still water at or above the sea surface
 * with air beside it or under it would stand as a wall (the fjord "water wall", the lip of a pool or a river step).
 * Such a block becomes solid ground: its own bed if that is solid, else a solid neighbour. Turning water into rock can
 * never expose another water block, so one pass is enough, and only the chunk itself is written.
 * <p>
 * Runs with the half-step pass at the start of the light step ({@link com.realterra.mixin.SlabPassMixin}), when all
 * eight neighbours have their features. Only chunk sections whose palette holds water are scanned.
 */
public final class WaterSeal {
    private WaterSeal() {}

    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

    /** Number of water blocks turned to ground in the chunk. */
    public static int sealChunk(WorldGenLevel level, ChunkAccess chunk) {
        int surface = level.getSeaLevel() - 1;
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(), q = new BlockPos.MutableBlockPos();
        int sealed = 0;
        // every section from the sea surface up whose palette holds water (water under trees, overhangs and in rock
        // pockets too: heightmaps only see the top)
        for (int si = chunk.getSectionIndex(surface); si < chunk.getSectionsCount(); si++) {
            LevelChunkSection sec = chunk.getSection(si);
            if (sec.hasOnlyAir() || !sec.getStates().maybeHas(st -> st.is(Blocks.WATER))) continue;
            int y0 = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(si));
            for (int ly = 0; ly < 16; ly++) {
                int y = y0 + ly;
                if (y < surface) continue;
                for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
                    BlockState s = sec.getBlockState(lx, ly, lz);
                    if (!s.is(Blocks.WATER) || !s.getFluidState().isSource()) continue;
                    int x = x0 + lx, z = z0 + lz;
                    p.set(x, y, z);
                    boolean open = level.getBlockState(q.set(x, y - 1, z)).isAir();
                    for (int k = 0; k < 4 && !open; k++) open = level.getBlockState(q.setWithOffset(p, SIDES[k])).isAir();
                    if (!open) continue;
                    BlockState ground = solid(level, q.set(x, y - 1, z));
                    for (int k = 0; k < 4 && ground == null; k++) ground = solid(level, q.setWithOffset(p, SIDES[k]));
                    if (ground == null) ground = Blocks.STONE.defaultBlockState();
                    chunk.setBlockState(p, ground, false);
                    sealed++;
                }
            }
        }
        // a neighbour sealed earlier cannot see what this chunk's half-step pass removed along the shared edge: an air
        // block on this side of the border with still water beyond it is filled with the ground under it instead
        for (int side = 0; side < 4; side++) {
            int ox = side == 0 ? -1 : side == 1 ? 1 : 0, oz = side == 2 ? -1 : side == 3 ? 1 : 0;
            ChunkAccess nb = level.getChunk(chunk.getPos().x + ox, chunk.getPos().z + oz);
            // only the neighbour's sections that hold water (most chunk edges on land have none above the sea)
            for (int si = nb.getSectionIndex(surface); si < nb.getSectionsCount(); si++) {
                LevelChunkSection ns = nb.getSection(si);
                if (ns.hasOnlyAir() || !ns.getStates().maybeHas(st -> st.is(Blocks.WATER))) continue;
                int y0 = SectionPos.sectionToBlockCoord(nb.getSectionYFromSectionIndex(si));
                for (int i = 0; i < 16; i++) {
                    int lx = side == 0 ? 0 : side == 1 ? 15 : i, lz = side == 2 ? 0 : side == 3 ? 15 : i;
                    int nlx = (lx + ox) & 15, nlz = (lz + oz) & 15;
                    int x = x0 + lx, z = z0 + lz;
                    for (int ly = 0; ly < 16; ly++) {
                        int y = y0 + ly;
                        if (y < surface) continue;
                        BlockState o = ns.getBlockState(nlx, ly, nlz);
                        if (!o.is(Blocks.WATER) || !o.getFluidState().isSource()) continue;
                        p.set(x, y, z);
                        if (!chunk.getBlockState(p).isAir()) continue;
                        // the bed under the water beyond (a paddy's mud, a lake's bank), else the ground under this block
                        BlockState ground = solid(level, q.set(x + ox, y - 1, z + oz));
                        if (ground == null) ground = solid(level, q.set(x, y - 1, z));
                        chunk.setBlockState(p, ground == null ? Blocks.STONE.defaultBlockState() : ground, false);
                        sealed++;
                    }
                }
            }
        }
        return sealed;
    }

    /** The state at q if it is a full solid block without fluid (a bank material), else null. */
    private static BlockState solid(WorldGenLevel level, BlockPos q) {
        BlockState s = level.getBlockState(q);
        if (s.isAir() || !s.getFluidState().is(Fluids.EMPTY) || !s.isCollisionShapeFullBlock(level, q)) return null;
        if (s.hasBlockEntity()) return null;
        return s;
    }
}
