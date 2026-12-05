package com.realterra.worldgen.surface;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.SurfaceRules;

/**
 * True when the block is on a side face: its Y is at or above the surface of a horizontal neighbour (minus depth),
 * i.e. it is open to the air (or water) sideways, or within `depth` blocks of such a face.
 * facing=any tests all four neighbours; north/south/east/west tests one (north faces, for moss);
 * facing=self tests the column itself (true within `depth` blocks of its own surface).
 */
public record ExposedCondition(int depth, Facing facing) implements SurfaceRules.ConditionSource {
    public enum Facing implements StringRepresentable {
        ANY, NORTH, SOUTH, EAST, WEST, SELF;
        public static final Codec<Facing> CODEC = StringRepresentable.fromEnum(Facing::values);
        @Override public String getSerializedName() { return name().toLowerCase(); }
    }

    public static final MapCodec<ExposedCondition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("depth", 0).forGetter(ExposedCondition::depth),
            Facing.CODEC.optionalFieldOf("facing", Facing.ANY).forGetter(ExposedCondition::facing)
    ).apply(i, ExposedCondition::new));

    @Override public KeyDispatchDataCodec<? extends SurfaceRules.ConditionSource> codec() { return KeyDispatchDataCodec.of(CODEC); }

    @Override
    public SurfaceRules.Condition apply(SurfaceRules.Context ctx) {
        return new SurfaceRules.Condition() {
            long last = Long.MIN_VALUE;
            int threshold;
            @Override public boolean test() {
                if (ctx.lastUpdateXZ != last) {
                    last = ctx.lastUpdateXZ;
                    var ch = ctx.chunk;
                    int x = ctx.blockX, z = ctx.blockZ;
                    int n = x == ColumnHeights.clampX(ch, x) && z - 1 == ColumnHeights.clampZ(ch, z - 1) ? ColumnHeights.height(ch, x, z - 1) : Integer.MAX_VALUE;
                    int s = z + 1 == ColumnHeights.clampZ(ch, z + 1) ? ColumnHeights.height(ch, x, z + 1) : Integer.MAX_VALUE;
                    int e = x + 1 == ColumnHeights.clampX(ch, x + 1) ? ColumnHeights.height(ch, x + 1, z) : Integer.MAX_VALUE;
                    int w = x - 1 == ColumnHeights.clampX(ch, x - 1) ? ColumnHeights.height(ch, x - 1, z) : Integer.MAX_VALUE;
                    int h = switch (facing) {
                        case ANY -> Math.min(Math.min(n, s), Math.min(e, w));
                        case NORTH -> n; case SOUTH -> s; case EAST -> e; case WEST -> w;
                        case SELF -> ColumnHeights.height(ch, x, z);
                    };
                    threshold = h == Integer.MAX_VALUE ? Integer.MAX_VALUE : h - depth;
                }
                return ctx.blockY >= threshold;
            }
        };
    }
}
