package com.realterra.worldgen.feature;

import com.realterra.block.RealTerraBlocks;
import com.realterra.worldgen.biome.HotSprings;
import com.realterra.worldgen.placement.WiredMasks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Brine pools (Gulf of Mexico): a basin sunk into the sea floor, its "lake" of water held by a raised ring of mussel
 * bed and tuff (spec: no new fluid; the sub-biome gives the brine its own water colour). Pools flagged special have
 * a lip overhanging the basin, which makes them cave-like. Glow lichen mats grow on the ring. Like the hot springs,
 * each chunk builds its own columns of every pool reaching it, from {@link HotSprings#BRINE} and the height function.
 */
public class BrinePoolFeature extends Feature<NoneFeatureConfiguration> {
    public BrinePoolFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        int cx = ctx.origin().getX() & ~15, cz = ctx.origin().getZ() & ~15;
        var pool = level.registryAccess().registryOrThrow(Registries.BIOME)
                .getHolder(ResourceKey.create(Registries.BIOME, com.realterra.RealTerra.id("gulf_of_mexico_brine_pool")));
        if (pool.isEmpty()) return false;
        var rs = level.getLevel().getChunkSource().randomState();
        DensityFunction height = WiredMasks.height(rs);
        HotSprings P = HotSprings.BRINE;
        boolean any = false;
        int reach = P.maxRadius + 3;
        for (int i = Math.floorDiv(cx - reach, P.cell); i <= Math.floorDiv(cx + 15 + reach, P.cell); i++)
            for (int j = Math.floorDiv(cz - reach, P.cell); j <= Math.floorDiv(cz + 15 + reach, P.cell); j++) {
                HotSprings.Spring s = P.poolInCell(i, j);
                if (s == null || s.x() + s.radius() + 3 < cx || s.x() - s.radius() - 3 > cx + 15
                        || s.z() + s.radius() + 3 < cz || s.z() - s.radius() - 3 > cz + 15) continue;
                int lv = seabed(rs, height, s);
                if (!level.getLevel().getChunkSource().getGenerator().getBiomeSource().getNoiseBiome(s.x() >> 2, (lv + 2) >> 2, s.z() >> 2,
                        rs.sampler()).is(pool.get().unwrapKey().get())) continue;
                any |= build(level, s, lv, cx, cz);
            }
        return any;
    }

    /**
     * Spec Part B 1.9: the real sea floor under the pool (the final density, so seabed landforms and 3D detail count,
     * not the 2D height): the lowest of the centre and 8 rim points, so the ring and basin are built into the floor
     * everywhere and never stand in open water. Every chunk the pool touches computes the same value.
     */
    static int seabed(net.minecraft.world.level.levelgen.RandomState rs, DensityFunction height, HotSprings.Spring s) {
        DensityFunction fd = rs.router().finalDensity();
        int lv = Integer.MAX_VALUE;
        for (int k = 0; k <= 8; k++) {
            double ang = k * Math.PI / 4, r = k == 0 ? 0 : s.radius();
            int x = s.x() + (int) Math.round(r * Math.cos(ang)), z = s.z() + (int) Math.round(r * Math.sin(ang));
            int y = (int) Math.floor(height.compute(new DensityFunction.SinglePointContext(x, 0, z))) + 24;
            int stop = y - 96;
            while (y > stop && fd.compute(new DensityFunction.SinglePointContext(x, y, z)) <= 0) y--;
            lv = Math.min(lv, y);
        }
        return lv;
    }

    private boolean build(WorldGenLevel level, HotSprings.Spring s, int lv, int cx, int cz) {
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        BlockState mussel = RealTerraBlocks.get("mussel_bed").defaultBlockState(), tuff = Blocks.TUFF.defaultBlockState(),
                water = Blocks.WATER.defaultBlockState();
        BlockState lichen = Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true)
                .setValue(BlockStateProperties.WATERLOGGED, true);
        double R = s.radius() + 3;
        boolean placed = false;
        for (int x = Math.max(cx, s.x() - (int) R); x <= Math.min(cx + 15, s.x() + (int) R); x++)
            for (int z = Math.max(cz, s.z() - (int) R); z <= Math.min(cz + 15, s.z() + (int) R); z++) {
                double dx = x - s.x(), dz = z - s.z();
                double ang = Math.atan2(dz, dx);
                double wob = 1.0 + 0.14 * Math.sin(ang * 3 + (s.hash() & 7)) + 0.07 * Math.sin(ang * 5 + (s.hash() >> 3 & 7));
                double t = Math.sqrt(dx * dx + dz * dz) / (s.radius() * wob);
                if (t > 1.25) continue;
                long hh = (x * 31L + z * 17L) ^ s.hash();
                boolean pick = (hh >>> 7 & 3) == 0;
                if (t < 0.78) {
                    // the basin: the brine stands 1 block below the rim top, the floor 3-6 below the old floor
                    int bottom = lv - 3 - (int) Math.round(3 * (1 - t / 0.78));
                    for (int y = lv + 3; y > bottom; y--) level.setBlock(mp.set(x, y, z), water, 2);
                    level.setBlock(mp.set(x, bottom, z), tuff, 2);
                    level.setBlock(mp.set(x, bottom - 1, z), tuff, 2);
                    footing(level, mp, x, bottom - 2, z, tuff);
                    if (s.geyser() && t > 0.6) {   // overhanging lip: cave-like rim
                        level.setBlock(mp.set(x, lv + 1, z), pick ? tuff : mussel, 2);
                        level.setBlock(mp.set(x, lv + 2, z), mussel, 2);
                    }
                } else if (t < 1.0) {
                    // the ring: 1-2 blocks proud of the floor
                    int top = lv + (t < 0.9 ? 2 : 1);
                    for (int y = lv - 2; y <= top; y++) level.setBlock(mp.set(x, y, z), y == top || pick ? mussel : tuff, 2);
                    footing(level, mp, x, lv - 3, z, tuff);
                    if ((hh >>> 11 & 7) == 0) level.setBlock(mp.set(x, top + 1, z), lichen, 2);
                } else {
                    // glowing mats on the floor just outside
                    int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                    if ((hh >>> 9 & 3) != 0 && level.getBlockState(mp.set(x, y, z)).is(Blocks.WATER)) level.setBlock(mp, lichen, 2);
                    continue;
                }
                placed = true;
            }
        return placed;
    }

    /** Spec Part B 1.9: never in open water. Fills water or air under the basin and ring down to real ground (at most 48). */
    private static void footing(net.minecraft.world.level.WorldGenLevel level, BlockPos.MutableBlockPos mp, int x, int y, int z, BlockState fill) {
        for (int k = 0; k < 48; k++, y--) {
            BlockState b = level.getBlockState(mp.set(x, y, z));
            if (!b.isAir() && b.getFluidState().isEmpty() && !b.canBeReplaced()) return;
            level.setBlock(mp, fill, 2);
        }
    }
}
