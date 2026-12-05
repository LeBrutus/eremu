package com.realterra.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Snow on a smoothing slab. Vanilla snow layers cannot rest on a bottom slab, so when snow falls on one (see
 * ServerLevelSnowMixin) the slab is swapped for this block, which remembers the slab in its {@code base} property and
 * turns back into it when the snow melts (block light above 11, as vanilla snow, or a biome too warm for snow).
 */
public class SnowSlabBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 8, 16);
    private static IntegerProperty pendingBase;
    public final IntegerProperty base;
    private final List<ResourceLocation> baseIds;
    private List<Block> bases;
    private Map<Block, Integer> indexOf;

    public static SnowSlabBlock create(Properties props, List<String> baseIds) {
        pendingBase = IntegerProperty.create("base", 0, baseIds.size() - 1);
        return new SnowSlabBlock(props.randomTicks(), baseIds.stream().map(ResourceLocation::parse).toList());
    }

    private SnowSlabBlock(Properties props, List<ResourceLocation> baseIds) {
        super(props);
        this.base = pendingBase;
        this.baseIds = baseIds;
        registerDefaultState(stateDefinition.any().setValue(base, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(pendingBase);
    }

    private void resolve() {
        if (bases != null) return;
        List<Block> l = new ArrayList<>();
        Map<Block, Integer> m = new HashMap<>();
        for (int i = 0; i < baseIds.size(); i++) {
            Block b = BuiltInRegistries.BLOCK.get(baseIds.get(i));
            l.add(b);
            if (b != Blocks.AIR) m.put(b, i);
        }
        indexOf = m;
        bases = l;
    }

    /** The snow slab for this slab state, or null if the state is not a dry bottom smoothing slab. */
    public BlockState snowOn(BlockState slab) {
        resolve();
        Integer i = indexOf.get(slab.getBlock());
        if (i == null || !slab.hasProperty(SlabBlock.TYPE) || slab.getValue(SlabBlock.TYPE) != SlabType.BOTTOM) return null;
        if (slab.hasProperty(SlabBlock.WATERLOGGED) && slab.getValue(SlabBlock.WATERLOGGED)) return null;
        return defaultBlockState().setValue(base, i);
    }

    /** The slab this snow slab was made from. */
    public BlockState melted(BlockState state) {
        resolve();
        Block b = bases.get(state.getValue(base));
        return (b == Blocks.AIR ? Blocks.STONE_SLAB : b).defaultBlockState();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBrightness(LightLayer.BLOCK, pos) > 11 || level.getBiome(pos).value().warmEnoughToRain(pos)) {
            level.setBlockAndUpdate(pos, melted(state));
        }
    }
}
