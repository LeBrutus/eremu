package com.realterra.worldgen.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * Travertine lakes (Sichuan Travertine Lakes): a chain of 2-6 pools stepping down the valley, each held by a calcite
 * dam at its own water level, with calcite beds. Each column belongs to the first pool that claims it (pool or rim),
 * so a pool's rim always separates its water from the next, lower pool. Water colour comes from the biome.
 */
public class TravertinePoolsFeature extends Feature<TravertinePoolsFeature.Config> {
    public record Config(int minPools, int maxPools, int minRadius, int maxRadius) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 8).optionalFieldOf("min_pools", 2).forGetter(Config::minPools),
                Codec.intRange(1, 8).optionalFieldOf("max_pools", 6).forGetter(Config::maxPools),
                Codec.intRange(2, 8).optionalFieldOf("min_radius", 3).forGetter(Config::minRadius),
                Codec.intRange(2, 8).optionalFieldOf("max_radius", 7).forGetter(Config::maxRadius)
        ).apply(i, Config::new));
    }

    public TravertinePoolsFeature() { super(Config.CODEC); }

    private static final int REACH = 22;   // from the chunk centre: stays inside the 3x3 chunk window

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource r = ctx.random();
        Config c = ctx.config();
        int ox = (ctx.origin().getX() & ~15) + 8 + r.nextInt(9) - 4, oz = (ctx.origin().getZ() & ~15) + 8 + r.nextInt(9) - 4;
        int cx0 = (ctx.origin().getX() & ~15) + 8, cz0 = (ctx.origin().getZ() & ~15) + 8;
        java.util.function.IntBinaryOperator top = (x, z) -> level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
        // downhill direction from the slope around the start
        double gx = top.applyAsInt(ox + 6, oz) - top.applyAsInt(ox - 6, oz), gz = top.applyAsInt(ox, oz + 6) - top.applyAsInt(ox, oz - 6);
        double gl = Math.sqrt(gx * gx + gz * gz);
        double dx, dz;
        if (gl < 1) { double a = r.nextDouble() * Math.PI * 2; dx = Math.cos(a); dz = Math.sin(a); }
        else { dx = -gx / gl; dz = -gz / gl; }
        if (!level.getFluidState(new BlockPos(ox, top.applyAsInt(ox, oz) + 1, oz)).isEmpty()) return false;
        int n = c.minPools() + r.nextInt(Math.max(1, c.maxPools() - c.minPools() + 1));
        double[] px = new double[n], pz = new double[n], pr = new double[n];
        int[] lv = new int[n];
        int count = 0;
        double x = ox, z = oz;
        for (int i = 0; i < n; i++) {
            double rad = c.minRadius() + r.nextDouble() * (c.maxRadius() - c.minRadius());
            if (i > 0) { x += dx * (pr[i - 1] + rad + 1.5); z += dz * (pr[i - 1] + rad + 1.5); }
            if (Math.abs(x - cx0) + rad + 2 > REACH || Math.abs(z - cz0) + rad + 2 > REACH) break;
            int g = top.applyAsInt((int) Math.floor(x), (int) Math.floor(z));
            int l = i == 0 ? g : Math.min(lv[i - 1] - 1, g);
            if (i > 0 && l < lv[i - 1] - 5) break;                     // too steep for the next step
            px[i] = x; pz[i] = z; pr[i] = rad; lv[i] = l; count++;
            dx += (r.nextDouble() - 0.5) * 0.5; dz += (r.nextDouble() - 0.5) * 0.5;   // the chain wanders a little
            double dl = Math.sqrt(dx * dx + dz * dz); dx /= dl; dz /= dl;
        }
        if (count == 0) return false;
        BlockState calcite = Blocks.CALCITE.defaultBlockState(), water = Blocks.WATER.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        int minX = cx0 - REACH, maxX = cx0 + REACH, minZ = cz0 - REACH, maxZ = cz0 + REACH;
        int n2 = 2 * REACH + 1;
        // plan: owner pool per column (-1 none), water or rim, before any block is set
        int[] own = new int[n2 * n2];
        double[] dist = new double[n2 * n2];
        java.util.Arrays.fill(own, -1);
        var biome = level.getBiome(new BlockPos(cx0, top.applyAsInt(cx0, cz0), cz0));
        for (int bx = minX; bx <= maxX; bx++) for (int bz = minZ; bz <= maxZ; bz++) {
            for (int i = 0; i < count; i++) {
                double wob = 1.0 + 0.18 * Math.sin(bx * 0.9 + i * 3.1) * Math.cos(bz * 0.7 - i);
                double d = Math.sqrt((bx - px[i]) * (bx - px[i]) + (bz - pz[i]) * (bz - pz[i])) / wob;
                if (d <= pr[i] + 1.5) { own[(bx - minX) * n2 + bz - minZ] = i; dist[(bx - minX) * n2 + bz - minZ] = d; break; }
            }
        }
        // checks: every pool and rim column in this feature's own biome; every water column closed in on all four
        // sides (water of a pool at the same or a higher level, or a rim or ground at least as high as its water)
        for (int bx = minX; bx <= maxX; bx++) for (int bz = minZ; bz <= maxZ; bz++) {
            int k = (bx - minX) * n2 + bz - minZ, o = own[k];
            if (o < 0) continue;
            if (!level.getBiome(mp.set(bx, lv[o], bz)).is(biome.unwrapKey().get())) return false;
            if (dist[k] > pr[o]) continue;
            for (int[] dv : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int nx = bx + dv[0], nz = bz + dv[1];
                if (nx < minX || nx > maxX || nz < minZ || nz > maxZ) return false;
                int nk = (nx - minX) * n2 + nz - minZ, no = own[nk];
                boolean held = no >= 0 ? (dist[nk] > pr[no] || lv[no] >= lv[o]) : top.applyAsInt(nx, nz) >= lv[o];
                if (!held) return false;
            }
        }
        for (int bx = minX; bx <= maxX; bx++) for (int bz = minZ; bz <= maxZ; bz++) {
            int owner = own[(bx - minX) * n2 + bz - minZ];
            if (owner < 0) continue;
            double d = dist[(bx - minX) * n2 + bz - minZ];
            int g = top.applyAsInt(bx, bz), l = lv[owner];
            if (d <= pr[owner]) {
                int depth = 1 + (int) Math.round(2.5 * (1 - d / pr[owner]));
                int bed = l - depth;
                for (int y = Math.max(g, l) + 1; y > l; y--) {               // clear ground above the water (cut into the slope)
                    if (!level.getBlockState(mp.set(bx, y, bz)).isAir()) level.setBlock(mp, air, 2);
                }
                for (int y = l; y > bed; y--) level.setBlock(mp.set(bx, y, bz), water, 2);
                for (int y = bed; y >= Math.min(bed - 1, g); y--) level.setBlock(mp.set(bx, y, bz), calcite, 2);
            } else {
                // rim: a calcite dam up to the water level; higher ground keeps its height (calcite under it at the water level)
                for (int y = Math.max(g, l); y >= Math.min(g, l) - 1; y--) {
                    if (y > l && y <= g) continue;
                    level.setBlock(mp.set(bx, y, bz), calcite, 2);
                }
                BlockState above = level.getBlockState(mp.set(bx, Math.max(g, l) + 1, bz));
                if (!above.isAir() && above.canBeReplaced() && above.getFluidState().isEmpty()) level.setBlock(mp, air, 2);
            }
        }
        return true;
    }
}
