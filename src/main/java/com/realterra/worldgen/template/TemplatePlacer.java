package com.realterra.worldgen.template;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;

/**
 * Puts a template into the world (spec Part B 6.3): one of 8 rotations and mirrors, buried layers (dy &lt; 0) sunk
 * into the ground, air never written. A template is placed whole or not at all: it must fit in the area the feature
 * may write to (footprints are at most 31, inside the 3x3 chunks a feature owns), so trees are never cut at chunk
 * borders and no far-chunk writes happen.
 */
public final class TemplatePlacer {
    private TemplatePlacer() {}

    public enum Mode {
        /** Trees: buried layers replace terrain; above ground only into air, plants, water; leaves merge (never replace wood). */
        TREE,
        /** Rocks and logs: buried layers replace terrain; above ground into air, plants and water only. */
        SOLID
    }

    public interface Transform { BlockState apply(BlockState s, int x, int y, int z); }

    public static int rx(int x, int z, Rotation rot, Mirror m) {
        if (m == Mirror.FRONT_BACK) x = -x;
        return switch (rot) { case CLOCKWISE_90 -> -z; case CLOCKWISE_180 -> -x; case COUNTERCLOCKWISE_90 -> z; default -> x; };
    }

    public static int rz(int x, int z, Rotation rot, Mirror m) {
        if (m == Mirror.FRONT_BACK) x = -x;
        return switch (rot) { case CLOCKWISE_90 -> x; case CLOCKWISE_180 -> -z; case COUNTERCLOCKWISE_90 -> -x; default -> z; };
    }

    /** Whether every column of the template's footprint around origin may be written by this feature. */
    public static boolean fits(WorldGenLevel level, BlockPos origin, int radius) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx += Math.max(1, radius)) for (int dz = -radius; dz <= radius; dz += Math.max(1, radius))
            if (!level.ensureCanWrite(p.set(origin.getX() + dx, origin.getY(), origin.getZ() + dz))) return false;
        return true;
    }

    /** Highest minus lowest ground (ocean floor heightmap) over the footprint: corners, edge midpoints, centre. */
    public static int groundSpread(WorldGenLevel level, BlockPos origin, int radius) {
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int dx = -radius; dx <= radius; dx += Math.max(1, radius)) for (int dz = -radius; dz <= radius; dz += Math.max(1, radius)) {
            int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, origin.getX() + dx, origin.getZ() + dz);
            lo = Math.min(lo, y); hi = Math.max(hi, y);
        }
        return hi - lo;
    }

    /** Places the template; raise lifts every block above the first layer by that many blocks and extends wood below. */
    public static void place(WorldGenLevel level, BlockPos origin, TemplateLibrary.Template t, Rotation rot, Mirror mirror,
                             Mode mode, int raise, Transform tf) {
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int i = 0; i < t.blocks(); i++) {
            int dy = t.dy()[i];
            BlockState s = t.states()[i].mirror(mirror).rotate(rot);
            int x = origin.getX() + rx(t.dx()[i], t.dz()[i], rot, mirror), z = origin.getZ() + rz(t.dx()[i], t.dz()[i], rot, mirror);
            if (raise > 0 && dy == 0 && s.is(BlockTags.LOGS)) {
                // trunk height variation: the first layer's wood repeated upwards
                for (int k = 0; k < raise; k++) put(level, mp.set(x, origin.getY() + k, z), tf.apply(s, x, origin.getY() + k, z), 0, mode);
                put(level, mp.set(x, origin.getY() + raise, z), tf.apply(s, x, origin.getY() + raise, z), 0, mode);
                continue;
            }
            int y = origin.getY() + dy + (dy > 0 ? raise : 0);
            BlockState out = tf.apply(s, x, y, z);
            if (TemplateLibrary.isAir(out)) continue;
            put(level, mp.set(x, y, z), out, dy, mode);
        }
    }

    private static void put(WorldGenLevel level, BlockPos.MutableBlockPos p, BlockState s, int dy, Mode mode) {
        if (!level.ensureCanWrite(p)) return;
        BlockState here = level.getBlockState(p);
        if (dy >= 0) {
            boolean free = here.isAir() || here.canBeReplaced() || here.is(Blocks.WATER);
            if (!free) {
                // leaves of different trees merge; wood may push through leaves but never through wood
                if (!(mode == Mode.TREE && here.is(BlockTags.LEAVES) && s.is(BlockTags.LOGS))) return;
            }
        } else if (here.is(BlockTags.LOGS) || here.is(Blocks.BEDROCK)) return;
        if (s.hasProperty(BlockStateProperties.WATERLOGGED))
            s = s.setValue(BlockStateProperties.WATERLOGGED, level.getFluidState(p).isSourceOfType(Fluids.WATER) && !s.is(BlockTags.LEAVES));
        level.setBlock(p, s, 2);
    }

    /** Whether template wood near the ground would run into an existing trunk. */
    public static boolean hitsTrunk(WorldGenLevel level, BlockPos origin, TemplateLibrary.Template t, Rotation rot, Mirror mirror) {
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int i = 0; i < t.blocks(); i++) {
            int dy = t.dy()[i];
            if (dy < 0 || dy > 4 || !t.states()[i].is(BlockTags.LOGS)) continue;
            mp.set(origin.getX() + rx(t.dx()[i], t.dz()[i], rot, mirror), origin.getY() + dy, origin.getZ() + rz(t.dx()[i], t.dz()[i], rot, mirror));
            if (level.getBlockState(mp).is(BlockTags.LOGS)) return true;
        }
        return false;
    }

    /** Water depth at the origin (blocks of water from the origin up). */
    public static int water(WorldGenLevel level, BlockPos origin) {
        int n = 0;
        for (BlockPos p = origin; level.getFluidState(p).is(FluidTags.WATER) && n < 64; p = p.above()) n++;
        return n;
    }
}
