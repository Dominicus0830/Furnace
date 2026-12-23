package io.papermc.paper.block.fluid.type;

import net.minecraft.world.level.material.FluidState;

/** Paper 1.21.1 PaperFlowingFluidData. */
public class PaperFlowingFluidData extends PaperFallingFluidData implements FlowingFluidData {

    public PaperFlowingFluidData(FluidState state) { super(state); }
}
