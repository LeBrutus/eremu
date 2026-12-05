package com.realterra.worldgen;

import net.minecraft.world.level.levelgen.Aquifer;

/** RealTerra's global fluid picker (lava just above the floor, water to sea level); AquiferAirMixin recognises RealTerra worlds by it. */
public record DeepFluidPicker(int limit, Aquifer.FluidStatus lava, Aquifer.FluidStatus water, int seaLevel) implements Aquifer.FluidPicker {
    @Override public Aquifer.FluidStatus computeFluid(int x, int y, int z) { return y < limit ? lava : water; }
}
