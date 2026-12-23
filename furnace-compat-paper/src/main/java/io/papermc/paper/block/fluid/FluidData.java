package io.papermc.paper.block.fluid;

import org.bukkit.Fluid;
import org.bukkit.Location;
import org.bukkit.util.Vector;

/** Paper 1.21.1 FluidData(한 칸의 유체 상태). {@link org.bukkit.RegionAccessor#getFluidData} 가 준다. */
public interface FluidData extends Cloneable {

    Fluid getFluidType();

    FluidData clone();

    Vector computeFlowDirection(Location location);

    int getLevel();

    float computeHeight(Location location);

    boolean isSource();
}
