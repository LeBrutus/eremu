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
 * Containment: a column of this chunk that holds no water but touches (4 sides, in any chunk) a column that does,
 * gets solid ground up to that water level ({@code bank} block), so water never runs out through a gap the 2D
 * shaping missed (3D detail, a cave mouth).
 */
public class RiverWaterFeature extends Feature<NoneFeatureConfiguration> {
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
                int top = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                for (int y = top; y <= own; y++) {
                    p.set(x, y, z);
                    BlockState s = level.getBlockState(p);
                    if (s.isAir() || s.canBeReplaced() && !s.getFluidState().is(Fluids.WATER)) { level.setBlock(p, water, 2); placed++; }
                }
                continue;
            }
            // not a water column: hold in the water of any neighbour
            int need = Integer.MIN_VALUE;
            need = Math.max(need, lv[(i + 1) * 18 + j]); need = Math.max(need, lv[(i - 1) * 18 + j]);
            need = Math.max(need, lv[i * 18 + j + 1]); need = Math.max(need, lv[i * 18 + j - 1]);
            if (need == Integer.MIN_VALUE) continue;
            int top = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
            if (top > need) continue;
            BlockState bank = bankBlock(level, x, top - 1, z);
            for (int y = top; y <= need; y++) {
                p.set(x, y, z);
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
