package io.papermc.paper.block.fluid.type;

import io.papermc.paper.block.fluid.PaperFluidData;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;

/** Paper 1.21.1 PaperFallingFluidData. */
public class PaperFallingFluidData extends PaperFluidData implements FallingFluidData {

    public PaperFallingFluidData(FluidState state) { super(state); }

    @Override
    public boolean isFalling() { return getState().getValue(FlowingFluid.FALLING); }
}
