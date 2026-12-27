package org.bukkit.block.data;

import java.util.Set;
import org.bukkit.Axis;

/** 축(axis)이 있는 블록. */
public interface Orientable extends BlockData {
    default Axis getAxis() { return Axis.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("axis").toUpperCase(java.util.Locale.ROOT)); }
    default void setAxis(Axis axis) {
        java.util.Objects.requireNonNull(axis, "axis");
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("axis", axis.name().toLowerCase(java.util.Locale.ROOT));
    }
    default Set<Axis> getAxes() {
        java.util.EnumSet<Axis> axes = java.util.EnumSet.noneOf(Axis.class);
        for (String v : ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).propValues("axis")) axes.add(Axis.valueOf(v.toUpperCase(java.util.Locale.ROOT)));
        return java.util.Collections.unmodifiableSet(axes);
    }
}
