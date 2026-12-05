package com.realterra.worldgen.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * Basalt column cluster (Reynisfjara, Takachiho): 1x1 vertical basalt columns whose tops step up and down between
 * neighbours, highest in the middle of the cluster. Columns stand on the ground (or seabed) and lean against cliffs.
 */
public class BasaltColumnsFeature extends Feature<BasaltColumnsFeature.Config> {
    public record Config(int minRadius, int maxRadius, int maxHeight, float smoothChance) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 7).fieldOf("min_radius").forGetter(Config::minRadius),
                Codec.intRange(1, 7).fieldOf("max_radius").forGetter(Config::maxRadius),
                Codec.intRange(1, 24).fieldOf("max_height").forGetter(Config::maxHeight),
                Codec.floatRange(0, 1).optionalFieldOf("smooth_chance", 0.15f).forGetter(Config::smoothChance)
        ).apply(i, Config::new));
    }

    public BasaltColumnsFeature() { super(Config.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource rnd = ctx.random();
        Config c = ctx.config();
        BlockPos o = ctx.origin();
        int r = Mth.nextInt(rnd, c.minRadius(), Math.max(c.minRadius(), c.maxRadius()));
        long salt = rnd.nextLong();
        BlockState basalt = Blocks.BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState smooth = Blocks.SMOOTH_BASALT.defaultBlockState();
        // On a beach the cluster may stand free; elsewhere (gorge sides, slopes) each column only fills up against
        // higher ground next to it, so no column sticks up above a ridge or rim.
        BlockState below = level.getBlockState(o.below());
        boolean beach = below.is(Blocks.SAND) || below.is(Blocks.GRAVEL) || below.is(Blocks.SUSPICIOUS_SAND)
                || below.getBlock().builtInRegistryHolder().key().location().getPath().equals("black_sand");
        boolean any = false;
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz) / r;
            long hsh = mix(salt, dx, dz);
            if (d > 1.0 - 0.25 * ((hsh >>> 8 & 255) / 255.0)) continue;          // ragged outline
            int x = o.getX() + dx, z = o.getZ() + dz;
            int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
            // each column: its own random step, scaled down towards the rim
            double frac = (1.0 - d) * 0.6 + 0.4 * ((hsh >>> 20 & 255) / 255.0);
            int top = Math.max(ground, o.getY()) + (int) Math.round(c.maxHeight() * frac * frac) - 1;
            if (!beach) {
                int wall = Integer.MIN_VALUE;
                for (int k = 0; k < 8; k++) {
                    int ax = x + WALL_DX[k] * 3, az = z + WALL_DZ[k] * 3;
                    wall = Math.max(wall, level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, ax, az));
                }
                top = Math.min(top, wall - 2);
            }
            if (top < ground) continue;
            for (int y = ground - 3; y <= top; y++) {
                mp.set(x, y, z);
                BlockState here = level.getBlockState(mp);
                if (!(here.isAir() || here.canBeReplaced() || here.is(Blocks.WATER) || y < ground)) continue;
                level.setBlock(mp, y == top && rnd.nextFloat() < c.smoothChance() ? smooth : basalt, 2);
                any = true;
            }
        }
        return any;
    }

    private static final int[] WALL_DX = {1, -1, 0, 0, 1, 1, -1, -1};
    private static final int[] WALL_DZ = {0, 0, 1, -1, 1, -1, 1, -1};

    private static long mix(long s, int a, int b) {
        long h = s ^ (a * 0x9E3779B97F4A7C15L) ^ (b * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29;
        return h;
    }
}
