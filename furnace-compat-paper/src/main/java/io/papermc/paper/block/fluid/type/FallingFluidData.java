package io.papermc.paper.block.fluid.type;

import io.papermc.paper.block.fluid.FluidData;

/** Paper 1.21.1: 떨어질 수 있는 유체(물·용암)의 상태. */
public interface FallingFluidData extends FluidData {

    /** 떨어지는 유체인가. */
    boolean isFalling();
}
