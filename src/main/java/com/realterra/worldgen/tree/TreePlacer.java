package com.realterra.worldgen.tree;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Map;

/** Puts a built or template tree into the world: ground checks, then the blocks (rotated / mirrored). */
public final class TreePlacer {
    private TreePlacer() {}

    /**
     * Ground under the trunk must be soil (sand too where allowed), and the footprint around the trunk no steeper than
     * maxSlope blocks between its highest and lowest point.
     */
    public static boolean groundOk(WorldGenLevel level, BlockPos base, int trunkR, int maxSlope, boolean sand, int maxWater) {
        BlockState below = level.getBlockState(base.below());
        boolean soil = below.is(BlockTags.DIRT) || sand && below.is(BlockTags.SAND);
        if (!soil) return false;
        int water = 0;
        for (BlockPos p = base; level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER); p = p.above()) if (++water > maxWater) return false;
        int k = trunkR + 1, lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int dx = -k; dx <= k; dx += k) for (int dz = -k; dz <= k; dz += k) {
            int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, base.getX() + dx, base.getZ() + dz);
            lo = Math.min(lo, y); hi = Math.max(hi, y);
        }
        return hi - lo <= maxSlope;
    }

    /** Places the blocks; y below 0 is the trunk sunk into the ground and replaces whatever is there. */
    public static void place(WorldGenLevel level, BlockPos base, Map<BlockPos, BlockState> blocks, Rotation rot, Mirror mirror) {
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (var e : blocks.entrySet()) {
            BlockPos r = e.getKey();
            int x = r.getX(), z = r.getZ();
            if (mirror == Mirror.FRONT_BACK) x = -x;
            else if (mirror == Mirror.LEFT_RIGHT) z = -z;
            int rx = x, rz = z;
            switch (rot) {
                case CLOCKWISE_90 -> { rx = -z; rz = x; }
                case CLOCKWISE_180 -> { rx = -x; rz = -z; }
                case COUNTERCLOCKWISE_90 -> { rx = z; rz = -x; }
                default -> {}
            }
            mp.set(base.getX() + rx, base.getY() + r.getY(), base.getZ() + rz);
            if (!level.ensureCanWrite(mp)) continue;
            BlockState s = e.getValue().mirror(mirror).rotate(rot);
            BlockState here = level.getBlockState(mp);
            if (r.getY() >= 0 && !(here.isAir() || here.canBeReplaced() || here.is(BlockTags.LEAVES) || here.is(Blocks.WATER))) continue;
            if (r.getY() < 0 && !s.is(BlockTags.LOGS)) continue;
            if (s.hasProperty(BlockStateProperties.WATERLOGGED)) s = s.setValue(BlockStateProperties.WATERLOGGED, level.getFluidState(mp).isSourceOfType(net.minecraft.world.level.material.Fluids.WATER));
            level.setBlock(mp, s, 19);
        }
    }
}
