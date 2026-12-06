package com.realterra.worldgen.feature;

import com.mojang.serialization.Codec;
import com.realterra.worldgen.biome.HotSprings;
import com.realterra.worldgen.placement.WiredMasks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Hot spring pools (Rocky Mountain Geyser Basin): water in the centre, then rings of light blue, yellow, orange and
 * brown terracotta stepping up to calcite flats. Each chunk builds only its own columns of every pool that reaches it,
 * from the same deterministic pool list ({@link HotSprings}) and the pool's level taken from the terrain height
 * function (not from blocks), so a pool split across chunks matches. Geyser pools get a magma vent at the bottom.
 */
public class HotSpringFeature extends Feature<NoneFeatureConfiguration> {
    public HotSpringFeature() { super(NoneFeatureConfiguration.CODEC); }

    private static final BlockState[] RINGS = {Blocks.LIGHT_BLUE_TERRACOTTA.defaultBlockState(), Blocks.YELLOW_TERRACOTTA.defaultBlockState(),
            Blocks.ORANGE_TERRACOTTA.defaultBlockState(), Blocks.BROWN_TERRACOTTA.defaultBlockState()};

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        int cx = ctx.origin().getX() & ~15, cz = ctx.origin().getZ() & ~15;
        var spring = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME)
                .getHolder(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, com.realterra.RealTerra.id("rocky_mountain_hot_spring")));
        if (spring.isEmpty()) return false;
        DensityFunction height = WiredMasks.height(level.getLevel().getChunkSource().randomState());
        boolean any = false;
        int reach = HotSprings.MAX_RADIUS + 2;
        for (int i = Math.floorDiv(cx - reach, HotSprings.CELL); i <= Math.floorDiv(cx + 15 + reach, HotSprings.CELL); i++)
            for (int j = Math.floorDiv(cz - reach, HotSprings.CELL); j <= Math.floorDiv(cz + 15 + reach, HotSprings.CELL); j++) {
                HotSprings.Spring s = HotSprings.inCell(i, j);
                if (s == null || s.x() + s.radius() + 2 < cx || s.x() - s.radius() - 2 > cx + 15
                        || s.z() + s.radius() + 2 < cz || s.z() - s.radius() - 2 > cz + 15) continue;
                int lv = sitedLevel(level, height, s, spring.get());
                if (lv == Integer.MIN_VALUE) continue;
                any |= build(level, s, lv, cx, cz);
            }
        return any;
    }

    /**
     * Water level of a spring, or MIN_VALUE where it must not be built. Decided from the 2D terrain height and the
     * biome source only, so every chunk the pool spans agrees. A spring needs its own biome (hot spring or geyser
     * basin) at the centre and all round, beyond the outer rim; flat ground (the 2D height varies by at most 4 blocks
     * under the pool); and its water level no higher than the ground at its rim, so the terracotta rings and the
     * surrounding ground hold the water on every side.
     */
    private static int sitedLevel(WorldGenLevel level, DensityFunction height, HotSprings.Spring s, net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> spring) {
        return sitedLevel(level.getLevel(), height, s, spring);
    }

    /** As above, for a server level (the self test asks which springs get built). */
    public static int sitedLevel(net.minecraft.server.level.ServerLevel server, DensityFunction height, HotSprings.Spring s, net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> spring) {
        var src = server.getChunkSource().getGenerator().getBiomeSource();
        var sampler = server.getChunkSource().randomState().sampler();
        var basin = com.realterra.RealTerra.id("rocky_mountain_geyser_basin");
        java.util.function.IntBinaryOperator h = (x, z) -> (int) Math.floor(height.compute(new DensityFunction.SinglePointContext(x, 0, z)));
        int centre = h.applyAsInt(s.x(), s.z());
        if (centre <= com.realterra.worldgen.TerrainConstants.SEA_LEVEL + 1) return Integer.MIN_VALUE;
        if (!src.getNoiseBiome(s.x() >> 2, centre >> 2, s.z() >> 2, sampler).is(spring.unwrapKey().get())) return Integer.MIN_VALUE;
        int lo = centre, hi = centre, rim = Integer.MAX_VALUE;
        for (int k = 0; k < 16; k++) {
            double a = k * Math.PI / 8;
            for (double f : new double[]{0.5, 1.0}) {
                int y = h.applyAsInt(s.x() + (int) Math.round(Math.cos(a) * s.radius() * f), s.z() + (int) Math.round(Math.sin(a) * s.radius() * f));
                lo = Math.min(lo, y); hi = Math.max(hi, y);
                if (f == 0.5) rim = Math.min(rim, y);
            }
            int bx = s.x() + (int) Math.round(Math.cos(a) * (s.radius() + 4)), bz = s.z() + (int) Math.round(Math.sin(a) * (s.radius() + 4));
            var b = src.getNoiseBiome(bx >> 2, h.applyAsInt(bx, bz) >> 2, bz >> 2, sampler);
            if (!b.is(spring.unwrapKey().get()) && !b.is(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, basin)))
                return Integer.MIN_VALUE;
        }
        if (hi - lo > 4) return Integer.MIN_VALUE;
        return Math.min(centre, rim);
    }

    private boolean build(WorldGenLevel level, HotSprings.Spring s, int lv, int cx, int cz) {
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        double R = s.radius();
        boolean placed = false;
        for (int x = Math.max(cx, s.x() - s.radius() - 2); x <= Math.min(cx + 15, s.x() + s.radius() + 2); x++)
            for (int z = Math.max(cz, s.z() - s.radius() - 2); z <= Math.min(cz + 15, s.z() + s.radius() + 2); z++) {
                double dx = x - s.x(), dz = z - s.z();
                double ang = Math.atan2(dz, dx);
                double wob = 1.0 + 0.12 * Math.sin(ang * 3 + (s.hash() & 7)) + 0.06 * Math.sin(ang * 7 + (s.hash() >> 3 & 7));
                double t = Math.sqrt(dx * dx + dz * dz) / (R * wob);           // 0 centre .. 1 pool edge
                if (t > 1.0) continue;
                int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
                int topY;
                BlockState topBlock;
                boolean water = t < 0.42;
                if (water) { topY = lv - 1 - (int) Math.round(3.5 * (1 - t / 0.42)); topBlock = RINGS[0]; }
                else if (t < 0.55) { topY = lv; topBlock = RINGS[1]; }
                else if (t < 0.68) { topY = lv; topBlock = RINGS[2]; }
                else if (t < 0.82) { topY = lv + 1; topBlock = RINGS[3]; }
                else { topY = lv + 1; topBlock = Blocks.CALCITE.defaultBlockState(); }
                if (t > 0.9 && ground > topY) continue;                        // the outer flats meet higher ground as it is
                if (water && s.geyser() && t < 0.06) topBlock = Blocks.MAGMA_BLOCK.defaultBlockState();
                // clear above (to the pool's water level or the step top), then lay the step
                for (int y = Math.max(ground, lv + 1) + 2; y > topY; y--) {
                    BlockState b = water && y <= lv ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    level.setBlock(mp.set(x, y, z), b, 2);
                }
                level.setBlock(mp.set(x, topY, z), topBlock, 2);
                for (int y = topY - 1; y >= Math.min(ground, topY - 2); y--) level.setBlock(mp.set(x, y, z), Blocks.CALCITE.defaultBlockState(), 2);
                placed = true;
            }
        return placed;
    }
}
