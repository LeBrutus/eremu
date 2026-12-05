package com.realterra.worldgen.feature;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Giant stalactites and stalagmites for the giant cavern layer. From an open point in a chamber it finds the roof
 * and the floor (up to 220 blocks apart); in a tall chamber it hangs a cone from the roof (8-40 blocks long) and
 * often raises a shorter one from the floor below it. Dripstone with a stone core, so they read as rock, not ice.
 */
public class CavernSpikesFeature extends Feature<NoneFeatureConfiguration> {
    public CavernSpikesFeature() { super(NoneFeatureConfiguration.CODEC); }

    private static boolean open(BlockState s) { return s.isAir() || s.is(Blocks.WATER); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource r = ctx.random();
        BlockPos o = ctx.origin();
        if (!open(level.getBlockState(o))) return false;
        BlockPos.MutableBlockPos p = o.mutable();
        int roof = o.getY(), floor = o.getY();
        while (roof - o.getY() < 220 && open(level.getBlockState(p.setY(roof + 1)))) roof++;
        while (o.getY() - floor < 220 && open(level.getBlockState(p.setY(floor - 1)))) floor--;
        int gap = roof - floor;
        if (gap < 24 || roof - o.getY() >= 220 || o.getY() - floor >= 220) return false;
        boolean any = false;
        int len = Math.min(gap / 2, 8 + r.nextInt(Math.max(1, Math.min(32, gap / 3))));
        any |= cone(level, r, o.getX(), roof, o.getZ(), -1, len, 1.5 + len / 6.0);
        if (r.nextFloat() < 0.6) {
            int up = Math.min(gap - len - 4, 6 + r.nextInt(Math.max(1, len)));
            if (up > 4) any |= cone(level, r, o.getX() + r.nextInt(5) - 2, floor, o.getZ() + r.nextInt(5) - 2, 1, up, 1.8 + up / 5.0);
        }
        return any;
    }

    /** A cone from (x, base, z) going in direction dir (-1 down from a roof, +1 up from a floor). */
    private boolean cone(WorldGenLevel level, RandomSource r, int x, int base, int z, int dir, int len, double rad) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        BlockState drip = Blocks.DRIPSTONE_BLOCK.defaultBlockState(), stone = Blocks.STONE.defaultBlockState();
        int ri = (int) Math.ceil(rad) + 1;
        double ox = r.nextDouble() * 2 - 1, oz = r.nextDouble() * 2 - 1;     // slight lean
        for (int k = -2; k <= len; k++) {
            double t = Math.max(0, k) / (double) len;
            double rr = rad * Math.pow(1 - t, 1.3) + 0.4;
            double cx = x + ox * t * 2, cz = z + oz * t * 2;
            for (int dx = -ri; dx <= ri; dx++) for (int dz = -ri; dz <= ri; dz++) {
                double d = Math.sqrt((x + dx - cx) * (x + dx - cx) + (z + dz - cz) * (z + dz - cz));
                if (d > rr) continue;
                p.set(x + dx, base + dir * k, z + dz);
                BlockState here = level.getBlockState(p);
                if (k > 0 && !open(here)) continue;
                level.setBlock(p, d < rr - 1.5 ? stone : drip, 2);
            }
        }
        return true;
    }
}
