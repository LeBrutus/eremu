package com.realterra.worldgen.template;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.worldgen.TerrainConstants;
import com.realterra.block.RealTerraBlocks;
import com.realterra.worldgen.placement.StructureGuard;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * {@code realterra:rock} (spec Part B 6.4): one rock of a type, in a palette, with modifiers. Template types (boulders,
 * erratic, tor, hoodoo, balanced rock, arch, sea stack, column cluster) come from the owner's ZIP with their marker
 * blocks swapped; pebble, boulder_field, scree, lava_field and iceberg are the mod's own small assemblages. The sediment
 * skirt is always applied. Sea stacks and icebergs stand only in water; everything else only on dry ground.
 */
public class RockFeature extends Feature<RockFeature.Config> {
    public record Config(String type, String palette, List<String> modifiers, boolean underwater) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("type").forGetter(Config::type),
                Codec.STRING.fieldOf("palette").forGetter(Config::palette),
                Codec.STRING.listOf().optionalFieldOf("modifiers", List.of()).forGetter(Config::modifiers),
                Codec.BOOL.optionalFieldOf("underwater", false).forGetter(Config::underwater)
        ).apply(i, Config::new));
    }

    public RockFeature() { super(Config.CODEC); }

    static final Set<String> WATER_ONLY = Set.of("sea_stack", "iceberg");

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        Config c = ctx.config();
        WorldGenLevel level = ctx.level();
        TemplateLibrary lib = TemplateLibrary.get(level.getServer().getResourceManager());
        RockTypes.Palette pal = lib.rockTypes.palettes.get(c.palette());
        if (pal == null) return false;
        RandomSource r = ctx.random();
        BlockPos o = ctx.origin();
        boolean water = !level.getFluidState(o).isEmpty();
        if ((WATER_ONLY.contains(c.type()) || c.underwater()) != water) return false;
        // dry-land rocks stand on real ground (the surface heightmap can stop on a lake or on leaves)
        if (!water && !isRock(level.getBlockState(o.below())) || !water && level.getBlockState(o.below()).is(BlockTags.LEAVES)) return false;
        if (StructureGuard.near(level, o, 18)) return false;
        Set<String> mods = Set.copyOf(c.modifiers());
        long seed = level.getSeed() ^ 0x5EED_0F_5L;
        LongOpenHashSet placed = new LongOpenHashSet();
        boolean ok = switch (c.type()) {
            case "pebble" -> pebbles(level, o, pal, r, seed, placed);
            case "boulder_field" -> field(level, o, lib, pal, r, seed, mods, placed);
            case "scree" -> scree(level, o, lib, pal, r, seed, mods, placed);
            case "lava_field" -> blobs(level, o, pal, r, seed, placed, 6 + r.nextInt(5), 2);
            case "iceberg" -> iceberg(level, o, pal, r, seed, placed);
            case "outcrop" -> outcrop(level, o, pal, r, seed, placed);
            default -> template(level, o, lib, c.type(), pal, r, seed, mods, placed);
        };
        if (!ok) return false;
        modifiers(level, o, pal, mods, r, seed, placed);
        return true;
    }

    // ------------------------------------------------------------------------------------------- shapes
    static boolean template(WorldGenLevel level, BlockPos o, TemplateLibrary lib, String type, RockTypes.Palette pal, RandomSource r,
                            long seed, Set<String> mods, LongOpenHashSet placed) {
        List<TemplateLibrary.Template> l = lib.rocks.get(type);
        if (l == null || l.isEmpty()) return false;
        TemplateLibrary.Template t = l.get(r.nextInt(l.size()));
        if (!TemplatePlacer.fits(level, o, t.radius())) return false;
        if (!WATER_ONLY.contains(type) && TemplatePlacer.groundSpread(level, o, Math.max(1, t.radius() / 2)) > Math.max(3, t.radius())) return false;
        BlockPos at = o;
        if (type.equals("sea_stack")) {
            // stands on the sea floor; the undercut notch (template ground layer) sits at sea level only if shallow enough
            int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, o.getX(), o.getZ());
            if (TerrainConstants.SEA_LEVEL - floor > 12) return false;
            at = new BlockPos(o.getX(), floor, o.getZ());
        }
        put(level, at, t, pal, r, seed, mods.contains("moss_top") || mods.contains("moss_north"), placed);
        return true;
    }

    /** One template rock at o (commands, gallery): marker swap and modifiers, no ground checks. */
    public static void placeOne(WorldGenLevel level, BlockPos o, TemplateLibrary.Template t, RockTypes.Palette pal, Set<String> mods, RandomSource r) {
        long seed = level.getSeed() ^ 0x5EED_0F_5L;
        LongOpenHashSet placed = new LongOpenHashSet();
        put(level, o, t, pal, r, seed, mods.contains("moss_top") || mods.contains("moss_north"), placed);
        modifiers(level, o, pal, mods, r, seed, placed);
    }

    static void put(WorldGenLevel level, BlockPos o, TemplateLibrary.Template t, RockTypes.Palette pal, RandomSource r, long seed, boolean moss,
                    LongOpenHashSet placed) {
        Rotation rot = Rotation.values()[r.nextInt(4)];
        Mirror mirror = r.nextBoolean() ? Mirror.NONE : Mirror.FRONT_BACK;
        TemplatePlacer.place(level, o, t, rot, mirror, TemplatePlacer.Mode.SOLID, 0, (s, x, y, z) -> {
            BlockState out = RockTypes.swap(pal, s, x, y, z, seed, moss);
            placed.add(BlockPos.asLong(x, y, z));
            return out;
        });
        placed.removeIf((java.util.function.LongPredicate) p -> !isRock(level.getBlockState(BlockPos.of(p))));
    }

    /**
     * First free y above the ground at x z. Under water this is the bed: WORLD_SURFACE_WG stops on the water surface,
     * which built underwater outcrops as rock rafts floating at sea level (gallery, seed 12345 abyssal plain).
     */
    static int ground(WorldGenLevel level, int x, int z) {
        int w = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        if (level.getFluidState(new BlockPos(x, w - 1, z)).isEmpty()) return w;
        return Math.min(w, level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z));
    }

    static boolean isRock(BlockState s) { return !s.isAir() && s.getFluidState().isEmpty() && !s.canBeReplaced(); }

    static boolean pebbles(WorldGenLevel level, BlockPos o, RockTypes.Palette pal, RandomSource r, long seed, LongOpenHashSet placed) {
        int n = 1 + r.nextInt(3);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < n; i++) {
            int x = o.getX() + r.nextInt(7) - 3, z = o.getZ() + r.nextInt(7) - 3;
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
            p.set(x, y, z);
            if (!level.ensureCanWrite(p) || !level.getFluidState(p).isEmpty() || !isRock(level.getBlockState(p.below()))) continue;
            BlockState s = r.nextInt(3) == 0 || pal.slab() == null ? pal.rank(r.nextInt(2)).defaultBlockState()
                    : pal.slab().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
            if (s.getBlock() instanceof SlabBlock || r.nextBoolean()) { level.setBlock(p, s, 2); placed.add(p.asLong()); }
            else { level.setBlock(p.move(0, -1, 0), s, 2); placed.add(p.asLong()); }   // sunk half way: a block level with the ground
        }
        return !placed.isEmpty();
    }

    static boolean field(WorldGenLevel level, BlockPos o, TemplateLibrary lib, RockTypes.Palette pal, RandomSource r, long seed,
                         Set<String> mods, LongOpenHashSet placed) {
        int n = 3 + r.nextInt(13);
        boolean any = false;
        for (int i = 0; i < n; i++) {
            int x = o.getX() + r.nextInt(17) - 8, z = o.getZ() + r.nextInt(17) - 8;
            BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z), z);
            if (!level.getFluidState(at).isEmpty()) continue;
            double k = r.nextDouble();
            if (k < 0.45) any |= pebbles(level, at, pal, r, seed, placed);
            else any |= template(level, at, lib, k < 0.85 ? "boulder_small" : "boulder_medium", pal, r, seed, mods, placed);
        }
        return any;
    }

    /** Loose gravel and palette cobble spread at a cliff base (only where the ground rises steeply nearby), with a few small boulders. */
    static boolean scree(WorldGenLevel level, BlockPos o, TemplateLibrary lib, RockTypes.Palette pal, RandomSource r, long seed,
                         Set<String> mods, LongOpenHashSet placed) {
        int h0 = o.getY(), rise = 0;
        for (Direction d : Direction.Plane.HORIZONTAL)
            rise = Math.max(rise, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, o.getX() + d.getStepX() * 7, o.getZ() + d.getStepZ() * 7) - h0);
        if (rise < 6) return false;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int rad = 5 + r.nextInt(6);
        for (int dx = -rad; dx <= rad; dx++) for (int dz = -rad; dz <= rad; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz) / rad;
            if (d > 1 || r.nextDouble() < d * 0.9) continue;      // thinning with distance
            int x = o.getX() + dx, z = o.getZ() + dz, y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
            p.set(x, y, z);
            if (!level.ensureCanWrite(p) || !isRock(level.getBlockState(p)) || !level.getFluidState(p.above()).isEmpty()) continue;
            level.setBlock(p, r.nextInt(3) == 0 ? pal.rank(0).defaultBlockState() : Blocks.GRAVEL.defaultBlockState(), 2);
        }
        for (int i = r.nextInt(3); i > 0; i--) {
            int x = o.getX() + r.nextInt(9) - 4, z = o.getZ() + r.nextInt(9) - 4;
            template(level, new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z), z), lib, "boulder_small", pal, r, seed, mods, placed);
        }
        return true;
    }

    /** Low lumpy blobs (old lava flow): a few overlapping flattened spheres, sunk into the ground. */
    static boolean blobs(WorldGenLevel level, BlockPos o, RockTypes.Palette pal, RandomSource r, long seed, LongOpenHashSet placed, int rad, int tall) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int b = 2 + r.nextInt(4); b > 0; b--) {
            int cx = o.getX() + r.nextInt(rad + 1) - rad / 2, cz = o.getZ() + r.nextInt(rad + 1) - rad / 2;
            int rr = 2 + r.nextInt(3);
            for (int dx = -rr; dx <= rr; dx++) for (int dz = -rr; dz <= rr; dz++) {
                double d = (dx * dx + dz * dz) / (double) (rr * rr);
                if (d > 1) continue;
                int x = cx + dx, z = cz + dz, g = ground(level, x, z);
                int top = g - 1 + (int) Math.round(tall * (1 - d) + RockTypes.hash(seed, x, 0, z) * 0.8);
                for (int y = g - 1; y <= top; y++) {
                    p.set(x, y, z);
                    if (!level.ensureCanWrite(p)) break;
                    BlockState h = level.getBlockState(p);
                    if (y >= g && !(h.isAir() || h.canBeReplaced())) continue;
                    level.setBlock(p, RockTypes.swap(pal, Blocks.WHITE_WOOL.defaultBlockState(), x, y, z, seed, false), 2);
                    placed.add(p.asLong());
                }
            }
        }
        return true;
    }

    /**
     * A rock ridge breaking through the ground: a line 5-20 long at a random bearing, 1-4 blocks proud, sunk half its
     * height, with tilted strata (the band block every third layer of a plane tilted along the ridge).
     */
    static boolean outcrop(WorldGenLevel level, BlockPos o, RockTypes.Palette pal, RandomSource r, long seed, LongOpenHashSet placed) {
        double ang = r.nextDouble() * Math.PI, ca = Math.cos(ang), sa = Math.sin(ang);
        int len = 5 + r.nextInt(12), half = len / 2, tall = 1 + r.nextInt(4);
        double tilt = 0.25 + r.nextDouble() * 0.5;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int a = -half; a <= half; a++) for (int w = -2; w <= 2; w++) {
            double along = Math.abs(a) / (double) Math.max(1, half), across = Math.abs(w) / 2.5;
            double k = (1 - along * along) * (1 - across * across);
            if (k <= 0.05) continue;
            int x = o.getX() + (int) Math.round(a * ca - w * sa), z = o.getZ() + (int) Math.round(a * sa + w * ca);
            int g = ground(level, x, z);
            int top = g - 1 + (int) Math.round(tall * k + RockTypes.hash(seed, x, 2, z) * 0.7);
            for (int y = g - 1 - tall / 2; y <= top; y++) {
                p.set(x, y, z);
                if (!level.ensureCanWrite(p)) break;
                BlockState h = level.getBlockState(p);
                if (y >= g && !(h.isAir() || h.canBeReplaced())) continue;
                boolean stratum = Math.floorMod((int) Math.floor(y + a * tilt), 3) == 0;
                BlockState m = (stratum ? Blocks.GRAY_WOOL : Blocks.WHITE_WOOL).defaultBlockState();
                level.setBlock(p, RockTypes.swap(pal, m, x, y, z, seed, false), 2);
                if (y >= g) placed.add(p.asLong());
            }
        }
        return true;
    }

    /** Floating ice: a flattened blob mostly under water, its top 1-4 blocks above sea level. */
    static boolean iceberg(WorldGenLevel level, BlockPos o, RockTypes.Palette pal, RandomSource r, long seed, LongOpenHashSet placed) {
        int sea = TerrainConstants.SEA_LEVEL, rad = 3 + r.nextInt(5), up = 1 + r.nextInt(4), down = up * 3;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -rad; dx <= rad; dx++) for (int dz = -rad; dz <= rad; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz) / rad;
            d += (RockTypes.hash(seed, o.getX() + dx, 1, o.getZ() + dz) - 0.5) * 0.25;
            if (d > 1) continue;
            for (int y = sea - (int) (down * (1 - d * d)); y <= sea - 1 + (int) Math.round(up * (1 - d)); y++) {
                p.set(o.getX() + dx, y, o.getZ() + dz);
                if (!level.ensureCanWrite(p)) continue;
                BlockState h = level.getBlockState(p);
                if (!(h.isAir() || h.is(Blocks.WATER) || h.canBeReplaced())) continue;
                level.setBlock(p, RockTypes.swap(pal, Blocks.WHITE_WOOL.defaultBlockState(), p.getX(), y, p.getZ(), seed, false), 2);
                placed.add(p.asLong());
            }
        }
        return true;
    }

    // ------------------------------------------------------------------------------------------- modifiers
    static void modifiers(WorldGenLevel level, BlockPos o, RockTypes.Palette pal, Set<String> mods, RandomSource r, long seed, LongOpenHashSet placed) {
        if (placed.isEmpty()) return;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(), q = new BlockPos.MutableBlockPos();
        List<BlockPos> tops = new ArrayList<>(), base = new ArrayList<>();
        for (long l : placed) {
            p.set(l);
            if (!level.ensureCanWrite(p)) continue;
            if (!placed.contains(BlockPos.asLong(p.getX(), p.getY() + 1, p.getZ())) && level.getBlockState(q.setWithOffset(p, 0, 1, 0)).isAir()) tops.add(p.immutable());
            // base blocks: rock standing on the ground (not on another rock block)
            if (!placed.contains(BlockPos.asLong(p.getX(), p.getY() - 1, p.getZ())) && isRock(level.getBlockState(q.setWithOffset(p, 0, -1, 0)))) base.add(p.immutable());
        }
        boolean coldTop = mods.contains("snow_cap");
        for (BlockPos t : tops) {
            BlockState s = level.getBlockState(t);
            if (mods.contains("moss_top") && RockTypes.cluster(seed + 3, t.getX(), t.getY(), t.getZ()) > 0.45 && !(s.getBlock() instanceof SlabBlock))
                level.setBlock(t, Blocks.MOSS_BLOCK.defaultBlockState(), 2);
            if (coldTop && level.getBiome(t.above()).value().coldEnoughToSnow(t.above()) && s.isFaceSturdy(level, t, Direction.UP))
                level.setBlock(t.above(), Blocks.SNOW.defaultBlockState(), 2);
            if (mods.contains("slab_edges") && pal.slab() != null && t.getY() > o.getY()) {
                // a slab beside a top edge where the drop is one block: smooths the step
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    q.setWithOffset(t, d);
                    if (level.ensureCanWrite(q) && level.getBlockState(q).isAir() && isRock(level.getBlockState(q.below())) && r.nextInt(3) == 0)
                        level.setBlock(q, pal.slab().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM), 2);
                }
            }
        }
        if (mods.contains("moss_north")) {
            for (long l : placed) {
                p.set(l);
                if (!level.ensureCanWrite(p) || !level.getBlockState(q.setWithOffset(p, Direction.NORTH)).isAir()) continue;
                if (RockTypes.cluster(seed + 5, p.getX(), p.getY(), p.getZ()) < 0.4) continue;
                BlockState s = level.getBlockState(p);
                if (s.is(Blocks.COBBLESTONE) || s.is(Blocks.STONE) || s.is(Blocks.ANDESITE)) level.setBlock(p, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
                else if (!(s.getBlock() instanceof SlabBlock)) level.setBlock(p, Blocks.MOSS_BLOCK.defaultBlockState(), 2);
            }
        }
        if (mods.contains("water_line")) {
            int sea = TerrainConstants.SEA_LEVEL;
            for (long l : placed) {
                p.set(l);
                if (p.getY() < sea - 2 || p.getY() > sea + 1 || !level.ensureCanWrite(p)) continue;
                boolean wet = false;
                for (Direction d : Direction.Plane.HORIZONTAL) wet |= level.getFluidState(q.setWithOffset(p, d)).isSource();
                if (wet && !(level.getBlockState(p).getBlock() instanceof SlabBlock)) level.setBlock(p, pal.rank(2).defaultBlockState(), 2);
            }
        }
        // sediment skirt (always): ground material piled against the base, a full block then a slab, so no hard edge
        BlockState ground = level.getBlockState(o.below());
        Block gb = ground.is(Blocks.GRASS_BLOCK) ? Blocks.DIRT : ground.getBlock();
        if (!isRock(ground) || ground.hasBlockEntity()) return;
        Block gslab = RealTerraBlocks.SLAB_FOR.get(ground.getBlock());
        if (gslab == null) gslab = RealTerraBlocks.SLAB_FOR.get(gb);
        boolean plants = mods.contains("plants");
        for (BlockPos b : base) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                q.setWithOffset(b, d);
                if (placed.contains(q.asLong()) || !level.ensureCanWrite(q)) continue;
                BlockState h = level.getBlockState(q);
                if (!(h.isAir() || h.canBeReplaced()) || !level.getFluidState(q).isEmpty() || !isRock(level.getBlockState(q.below()))) continue;
                boolean tall = placed.contains(BlockPos.asLong(b.getX(), b.getY() + 1, b.getZ()));
                if (tall && r.nextInt(3) > 0) {
                    level.setBlock(q, ground.is(Blocks.GRASS_BLOCK) && level.getBlockState(q.above()).isAir() ? ground : gb.defaultBlockState(), 2);
                    q.move(d);   // and a slab one further out
                    if (!level.ensureCanWrite(q) || placed.contains(q.asLong())) continue;
                    h = level.getBlockState(q);
                    if (!(h.isAir() || h.canBeReplaced()) || !level.getFluidState(q).isEmpty() || !isRock(level.getBlockState(q.below()))) continue;
                }
                if (gslab != null) level.setBlock(q, gslab.defaultBlockState(), 2);
                else if (plants && level.getBlockState(q.below()).is(BlockTags.DIRT) && r.nextInt(3) == 0)
                    level.setBlock(q, (r.nextBoolean() ? Blocks.SHORT_GRASS : Blocks.FERN).defaultBlockState(), 2);
            }
        }
    }
}
