package com.realterra.worldgen.tree;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.realterra.RealTerra;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

import java.util.*;

/**
 * realterra:tree_template — a signature species from its curated template library
 * (data/realterra/structure/trees/&lt;species&gt;/*.nbt), placed with one of 8 rotations and mirrors.
 * Templates are ordinary structure files plus a {@code realterra_tree} tag giving the trunk base and trunk radius.
 */
public class TemplateTreeFeature extends Feature<TemplateTreeFeature.Config> {
    public record Config(String species, int maxSlope, boolean sand) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("species").forGetter(Config::species),
                Codec.intRange(0, 32).optionalFieldOf("max_slope", 3).forGetter(Config::maxSlope),
                Codec.BOOL.optionalFieldOf("sand", false).forGetter(Config::sand)
        ).apply(i, Config::new));
    }

    public record Template(Map<BlockPos, BlockState> blocks, int trunkRadius) {}

    private static final Map<String, List<Template>> CACHE = new HashMap<>();
    private static MinecraftServer cachedFor;

    public TemplateTreeFeature() { super(Config.CODEC); }

    public static synchronized List<Template> templates(MinecraftServer server, String species) {
        if (cachedFor != server) { CACHE.clear(); cachedFor = server; }
        return CACHE.computeIfAbsent(species, s -> {
            List<Template> out = new ArrayList<>();
            var rm = server.getResourceManager();
            var found = new TreeMap<>(rm.listResources("structure/trees/" + s, id -> id.getPath().endsWith(".nbt")));
            HolderGetter<Block> blocks = server.registryAccess().lookupOrThrow(Registries.BLOCK);
            for (var e : found.entrySet()) {
                if (!e.getKey().getNamespace().equals(RealTerra.MOD_ID)) continue;
                try (var in = e.getValue().open()) {
                    out.add(read(NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap()), blocks));
                } catch (Exception ex) {
                    RealTerra.LOGGER.warn("Bad tree template {}: {}", e.getKey(), ex.toString());
                }
            }
            if (out.isEmpty()) RealTerra.LOGGER.warn("No tree templates for species {}", s);
            return out;
        });
    }

    static Template read(CompoundTag tag, HolderGetter<Block> blocks) {
        ListTag pal = tag.getList("palette", 10);
        BlockState[] states = new BlockState[pal.size()];
        for (int i = 0; i < pal.size(); i++) states[i] = NbtUtils.readBlockState(blocks, pal.getCompound(i));
        CompoundTag info = tag.getCompound("realterra_tree");
        int[] b = info.getIntArray("base");
        Map<BlockPos, BlockState> map = new HashMap<>();
        ListTag list = tag.getList("blocks", 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            ListTag p = c.getList("pos", 3);
            map.put(new BlockPos(p.getInt(0) - b[0], p.getInt(1) - b[1], p.getInt(2) - b[2]), states[c.getInt("state")]);
        }
        return new Template(map, info.getInt("trunk_radius"));
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        Config c = ctx.config();
        List<Template> list = templates(ctx.level().getServer(), c.species());
        if (list.isEmpty()) return false;
        RandomSource r = ctx.random();
        Template t = list.get(r.nextInt(list.size()));
        if (!TreePlacer.groundOk(ctx.level(), ctx.origin(), t.trunkRadius(), c.maxSlope(), c.sand(), 0)) return false;
        Rotation rot = Rotation.values()[r.nextInt(4)];
        Mirror mirror = r.nextBoolean() ? Mirror.NONE : Mirror.FRONT_BACK;
        TreePlacer.place(ctx.level(), ctx.origin(), t.blocks(), rot, mirror);
        return true;
    }

    /** Writes a built tree as a structure file with the realterra_tree tag (tree factory output). */
    public static CompoundTag write(TreeBuilder.Shape shape, long seed, String species) {
        int minX = 0, minY = 0, minZ = 0, maxX = 0, maxY = 0, maxZ = 0;
        for (BlockPos p : shape.blocks().keySet()) {
            minX = Math.min(minX, p.getX()); minY = Math.min(minY, p.getY()); minZ = Math.min(minZ, p.getZ());
            maxX = Math.max(maxX, p.getX()); maxY = Math.max(maxY, p.getY()); maxZ = Math.max(maxZ, p.getZ());
        }
        List<BlockState> palette = new ArrayList<>();
        Map<BlockState, Integer> idx = new HashMap<>();
        ListTag blocks = new ListTag();
        for (var e : shape.blocks().entrySet()) {
            int s = idx.computeIfAbsent(e.getValue(), k -> { palette.add(k); return palette.size() - 1; });
            CompoundTag c = new CompoundTag();
            ListTag pos = new ListTag();
            pos.add(net.minecraft.nbt.IntTag.valueOf(e.getKey().getX() - minX));
            pos.add(net.minecraft.nbt.IntTag.valueOf(e.getKey().getY() - minY));
            pos.add(net.minecraft.nbt.IntTag.valueOf(e.getKey().getZ() - minZ));
            c.put("pos", pos);
            c.putInt("state", s);
            blocks.add(c);
        }
        ListTag pal = new ListTag();
        for (BlockState s : palette) pal.add(NbtUtils.writeBlockState(s));
        CompoundTag tag = new CompoundTag();
        ListTag size = new ListTag();
        size.add(net.minecraft.nbt.IntTag.valueOf(maxX - minX + 1));
        size.add(net.minecraft.nbt.IntTag.valueOf(maxY - minY + 1));
        size.add(net.minecraft.nbt.IntTag.valueOf(maxZ - minZ + 1));
        tag.put("size", size);
        tag.put("palette", pal);
        tag.put("blocks", blocks);
        tag.put("entities", new ListTag());
        CompoundTag info = new CompoundTag();
        info.putIntArray("base", new int[]{-minX, -minY, -minZ});
        info.putInt("trunk_radius", shape.trunkRadius());
        info.putLong("seed", seed);
        info.putString("species", species);
        info.putInt("height", shape.height());
        tag.put("realterra_tree", info);
        tag.putInt("DataVersion", net.minecraft.SharedConstants.getCurrentVersion().getDataVersion().getVersion());
        return tag;
    }
}
