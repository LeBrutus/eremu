package com.realterra.worldgen.feature;

import com.mojang.serialization.Codec;
import com.realterra.worldgen.placement.WiredMasks;
import com.realterra.worldgen.water.RiverNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.Fluids;

/**
 * Water of the rivers and lakes of {@link com.realterra.worldgen.water.RiverNetwork}: still water from the channel
 * bed up to the planned level, in this chunk only. Every decision comes from the network (a pure function of seed
 * and position), so neighbouring chunks agree on which columns hold water and at what level.
 * <p>
 * Containment: a column of this chunk that holds no water but touches (4 sides, in any chunk) a column that does
 * has every air block from that water level down to {@link #DEPTH} under it filled ({@code bank} block): open ground
 * the 2D shaping missed and cave or overhang pockets under the surface (3D detail, a cave mouth). Pockets under the
 * bed of a water column are filled the same way.
 */
public class RiverWaterFeature extends Feature<NoneFeatureConfiguration> {
    /** How far under the water level pockets beside and under the water are closed. */
    static final int DEPTH = 16;
    /** Most blocks of water, or of bank wall, one column gets above its ground. */
    static final int WALL = 48;

    public RiverWaterFeature() { super(NoneFeatureConfiguration.CODEC); }

    /** Water level of the column (block Y of the top water block), or Integer.MIN_VALUE for none. */
    static int waterLevel(RiverNetwork net, int x, int z) {
        RiverNetwork.Hit r = net.query(x, z);
        int lv = Integer.MIN_VALUE;
        if (r.dist < r.half && !Double.isNaN(r.level)) lv = (int) Math.floor(r.level) - 1;
        if (r.lakeR < 1 && !Double.isNaN(r.lakeLevel)) lv = Math.max(lv, (int) r.lakeLevel - 1);
        return lv;
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RiverNetwork net = WiredMasks.rivers(level.getLevel().getChunkSource().randomState());
        if (net == null) return false;
        int x0 = ctx.origin().getX() & ~15, z0 = ctx.origin().getZ() & ~15;
        // levels over the chunk plus a 1-column border
        int[] lv = new int[18 * 18];
        boolean any = false;
        for (int i = 0; i < 18; i++) for (int j = 0; j < 18; j++) {
            lv[i * 18 + j] = waterLevel(net, x0 - 1 + i, z0 - 1 + j);
            any |= lv[i * 18 + j] != Integer.MIN_VALUE;
        }
        if (!any) return false;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        BlockState water = Blocks.WATER.defaultBlockState();
        int placed = 0;
        for (int i = 1; i <= 16; i++) for (int j = 1; j <= 16; j++) {
            int x = x0 - 1 + i, z = z0 - 1 + j;
            int own = lv[i * 18 + j];
            if (own != Integer.MIN_VALUE) {
                // from the water level down to the first solid block: not the heightmap, which stops on an overhang
                // (a fin, an arch) above the water
                int y = own;
                for (; y > own - WALL; y--) {
                    p.set(x, y, z);
                    BlockState s = level.getBlockState(p);
                    if (s.getFluidState().is(Fluids.WATER)) continue;
                    if (!(s.isAir() || s.canBeReplaced())) break;
                    level.setBlock(p, water, 2); placed++;
                }
                // a cave or overhang pocket under the bed: closed, so the water does not drain into it
                BlockState bed = bankBlock(level, x, y, z);
                // higher water beside (a lake over the river leaving it): a bank wall from this water up to that level
                int hi = Math.max(Math.max(lv[(i + 1) * 18 + j], lv[(i - 1) * 18 + j]), Math.max(lv[i * 18 + j + 1], lv[i * 18 + j - 1]));
                for (int yy = own + 1; yy <= Math.min(hi, own + WALL); yy++) {
                    p.set(x, yy, z);
                    if (level.getBlockState(p).isAir()) level.setBlock(p, bed, 2);
                }
                for (int yy = y - 1; yy >= y - DEPTH; yy--) {
                    p.set(x, yy, z);
                    if (level.getBlockState(p).isAir()) level.setBlock(p, bed, 2);
                }
                continue;
            }
            // not a water column: hold in the water of any neighbour
            int need = Integer.MIN_VALUE;
            need = Math.max(need, lv[(i + 1) * 18 + j]); need = Math.max(need, lv[(i - 1) * 18 + j]);
            need = Math.max(need, lv[i * 18 + j + 1]); need = Math.max(need, lv[i * 18 + j - 1]);
            if (need == Integer.MIN_VALUE) continue;
            // every air block of this column from the neighbour's water level down to the ground (at most WALL), then
            // DEPTH more: open ground in front of the water and cave or overhang pockets under the surface alike
            int y = need;
            while (y > need - WALL && level.getBlockState(p.set(x, y, z)).isAir()) y--;
            BlockState bank = bankBlock(level, x, y, z);
            for (int yy = need; yy >= Math.min(y, need) - DEPTH; yy--) {
                p.set(x, yy, z);
                if (level.getBlockState(p).isAir()) level.setBlock(p, bank, 2);
            }
        }
        return placed > 0;
    }

    private static BlockState bankBlock(WorldGenLevel level, int x, int y, int z) {
        BlockState under = level.getBlockState(new BlockPos(x, y, z));
        if (under.is(Blocks.GRASS_BLOCK) || under.is(Blocks.PODZOL) || under.is(Blocks.MYCELIUM)) return Blocks.DIRT.defaultBlockState();
        if (under.isAir() || !under.getFluidState().isEmpty()) return Blocks.DIRT.defaultBlockState();
        return under;
    }
}
