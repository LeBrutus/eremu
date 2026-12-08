package com.realterra.worldgen.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.worldgen.placement.WiredMasks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * The river on a canyon floor (Colorado Plateau). The plateau_canyon landform holds its canyon floors at one level
 * and cuts a channel down their middle; this fills the channel with still water up to {@code level}.
 * <p>
 * A column is channel if its 2D terrain height is under {@code level} and the terrain {@code reach} blocks away on
 * both sides (along x or along z, within {@code reach}) is above it. That is decided from the seed-wired 2D height alone, so every chunk
 * agrees on it, and water is only placed against solid ground or other channel columns: it cannot run out.
 */
public class CanyonRiverFeature extends Feature<CanyonRiverFeature.Config> {
    public record Config(int level, int reach) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("level").forGetter(Config::level),
                Codec.intRange(2, 32).optionalFieldOf("reach", 24).forGetter(Config::reach)
        ).apply(i, Config::new));
    }

    public CanyonRiverFeature() { super(Config.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        WorldGenLevel level = ctx.level();
        int x0 = ctx.origin().getX() & ~15, z0 = ctx.origin().getZ() & ~15, lv = ctx.config().level(), k = ctx.config().reach();
        DensityFunction height = WiredMasks.height(level.getLevel().getChunkSource().randomState());
        // channel columns over the chunk and a border of B (the banks are greened B blocks out)
        final int B = 3, N = 16 + 2 * B;
        boolean[][] chan = new boolean[N][N];
        boolean anyChan = false;
        for (int i = 0; i < N; i++) for (int j = 0; j < N; j++) {
            int x = x0 + i - B, z = z0 + j - B;
            chan[i][j] = channel(height, x, z, lv, k);
            anyChan |= chan[i][j];
        }
        if (!anyChan) return false;
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        boolean any = false;
        for (int i = B; i < 16 + B; i++) for (int j = B; j < 16 + B; j++) {
            int x = x0 + i - B, z = z0 + j - B;
            if (!chan[i][j]) {
                // the bank: green ground on the canyon floor next to the river (a strip 2-3 blocks wide)
                int dmin = 99;
                for (int a = -B; a <= B; a++) for (int b = -B; b <= B; b++) if (chan[i + a][j + b]) dmin = Math.min(dmin, Math.max(Math.abs(a), Math.abs(b)));
                if (dmin > B || dmin == B && ((x * 31 + z * 17) & 1) == 0) continue;
                int g = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
                if (g < lv || g > lv + 2) continue;
                var st = level.getBlockState(mp.set(x, g, z));
                if (st.is(Blocks.RED_SAND) || st.is(Blocks.SAND) || st.is(Blocks.COARSE_DIRT) || st.is(Blocks.RED_SANDSTONE)
                        || st.is(net.minecraft.tags.BlockTags.TERRACOTTA)) {
                    level.setBlock(mp, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                    if (level.getBlockState(mp.set(x, g - 1, z)).is(Blocks.RED_SAND)) level.setBlock(mp, Blocks.DIRT.defaultBlockState(), 2);
                }
                continue;
            }
            int top = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
            for (int y = top; y <= lv; y++) {
                mp.set(x, y, z);
                if (!level.getBlockState(mp).isAir()) continue;
                boolean held = true;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    int ni = i + d.getStepX(), nj = j + d.getStepZ();
                    if (chan[ni][nj]) continue;
                    var st = level.getBlockState(mp.set(x + d.getStepX(), y, z + d.getStepZ()));
                    if (!st.isSolid() && !st.getFluidState().isSource()) { held = false; break; }
                }
                if (!held) break;   // a leak at this height leaks at every height above it too
                level.setBlock(mp.set(x, y, z), Blocks.WATER.defaultBlockState(), 2);
                any = true;
            }
        }
        return any;
    }

    /** Under the river level, with ground above it within reach on both sides along x or along z. */
    private static boolean channel(DensityFunction height, int x, int z, int lv, int k) {
        double h = at(height, x, z);   // cheap reject first: most of the land is above the river
        if (h > lv - 0.5) return false;
        return bank(height, x, z, 1, 0, lv, k) && bank(height, x, z, -1, 0, lv, k)
                || bank(height, x, z, 0, 1, lv, k) && bank(height, x, z, 0, -1, lv, k);
    }

    private static boolean bank(DensityFunction height, int x, int z, int dx, int dz, int lv, int k) {
        for (int d = 2; d <= k; d += 2) if (at(height, x + dx * d, z + dz * d) > lv + 0.5) return true;
        return false;
    }

    private static double at(DensityFunction f, int x, int z) {
        return f.compute(new DensityFunction.SinglePointContext(x, 0, z));
    }
}
