package com.realterra.worldgen.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * Water channel on gorge floors: a column whose ground lies at least {@code min_depth} below the ground
 * {@code reach} blocks away on both sides (along x or z) is a gorge floor; its top block becomes still water when
 * every neighbour at that level is solid or is another floor column at the same height, so nothing flows.
 */
public class GorgeWaterFeature extends Feature<GorgeWaterFeature.Config> {
    public record Config(int reach, int minDepth) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(2, 16).optionalFieldOf("reach", 10).forGetter(Config::reach),
                Codec.intRange(4, 200).optionalFieldOf("min_depth", 18).forGetter(Config::minDepth)
        ).apply(i, Config::new));
    }

    public GorgeWaterFeature() { super(Config.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        WorldGenLevel level = ctx.level();
        int x0 = ctx.origin().getX() & ~15, z0 = ctx.origin().getZ() & ~15, k = ctx.config().reach(), dmin = ctx.config().minDepth();
        int n = 16 + 2 * k;
        int[][] h = new int[n][n];
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) h[i][j] = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x0 + i - k, z0 + j - k) - 1;
        boolean[][] floor = new boolean[18][18];
        for (int i = -1; i <= 16; i++) for (int j = -1; j <= 16; j++) {
            int a = i + k, b = j + k;
            if (a - k < 0 || b - k < 0 || a + k >= n || b + k >= n) continue;
            int y = h[a][b];
            floor[i + 1][j + 1] = y > level.getSeaLevel() && (h[a - k][b] - y >= dmin && h[a + k][b] - y >= dmin || h[a][b - k] - y >= dmin && h[a][b + k] - y >= dmin);
        }
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        boolean any = false;
        for (int i = 0; i < 16; i++) for (int j = 0; j < 16; j++) {
            if (!floor[i + 1][j + 1]) continue;
            int y = h[i + k][j + k];
            boolean held = true;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                int ni = i + d.getStepX(), nj = j + d.getStepZ();
                boolean sameFloor = floor[ni + 1][nj + 1] && h[ni + k][nj + k] == y;
                if (!sameFloor && !level.getBlockState(mp.set(x0 + ni, y, z0 + nj)).isSolid()) { held = false; break; }
            }
            if (!held || level.getBlockState(mp.set(x0 + i, y + 1, z0 + j)).isSolid()) continue;
            level.setBlock(mp.set(x0 + i, y, z0 + j), Blocks.WATER.defaultBlockState(), 2);
            any = true;
        }
        return any;
    }
}
