package io.papermc.paper.block.fluid;

import com.google.common.base.Preconditions;
import io.papermc.paper.block.fluid.type.PaperFallingFluidData;
import io.papermc.paper.block.fluid.type.PaperFlowingFluidData;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.FluidState;
import org.bukkit.Fluid;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.util.Vector;
import org.domi.furnace.compat.nms.NmsFluidFlow;
import org.domi.furnace.compat.nms.NmsPlacement;

/** Paper 1.21.1 PaperFluidData — NMS 유체 상태 하나를 감싼 값(2026-12-23). 흐름·높이는 물어본 자리의 지금 월드에서 센다. */
public class PaperFluidData implements FluidData {

    private final FluidState state;

    protected PaperFluidData(FluidState state) { this.state = state; }

    /** Paper: 유체 종류에 맞는 자료(원천은 떨어짐, 흐르는 것은 흐름, 빈 유체는 그냥). */
    public static PaperFluidData createData(FluidState state) {
        return switch (NmsPlacement.fluidType(state.getType())) {
            case 0 -> new PaperFluidData(state);
            case 2, 4 -> new PaperFallingFluidData(state);
            default -> new PaperFlowingFluidData(state);
        };
    }

    public FluidState getState() { return state; }

    @Override
    public final Fluid getFluidType() {
        return switch (NmsPlacement.fluidType(state.getType())) {
            case 0 -> Fluid.EMPTY;
            case 1 -> Fluid.FLOWING_WATER;
            case 2 -> Fluid.WATER;
            case 3 -> Fluid.FLOWING_LAVA;
            default -> Fluid.LAVA;
        };
    }

    @Override
    public PaperFluidData clone() {
        try {
            return (PaperFluidData) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError("Clone not supported", e);
        }
    }

    private static BlockPos pos(Location at) { return new BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ()); }

    @Override
    public Vector computeFlowDirection(Location location) {
        Preconditions.checkArgument(location.getWorld() != null, "Cannot compute flow direction on world-less location");
        var v = NmsFluidFlow.flow(state, ((CraftWorld) location.getWorld()).getHandle(), pos(location));
        return new Vector(v.x, v.y, v.z);
    }

    @Override
    public int getLevel() { return state.getAmount(); }

    @Override
    public float computeHeight(Location location) {
        Preconditions.checkArgument(location.getWorld() != null, "Cannot compute height on world-less location");
        return NmsFluidFlow.height(state, ((CraftWorld) location.getWorld()).getHandle(), pos(location));
    }

    @Override
    public boolean isSource() { return state.isSource(); }

    @Override
    public int hashCode() { return state.hashCode(); }

    @Override
    public boolean equals(Object o) { return o instanceof PaperFluidData d && state.equals(d.state); }

    @Override
    public String toString() { return "PaperFluidData{" + state + "}"; }
}
