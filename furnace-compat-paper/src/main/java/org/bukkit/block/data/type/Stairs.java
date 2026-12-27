package org.bukkit.block.data.type;

import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Waterlogged;

/** 계단 블록. */
public interface Stairs extends Bisected, Directional, Waterlogged {
    enum Shape { STRAIGHT, INNER_LEFT, INNER_RIGHT, OUTER_LEFT, OUTER_RIGHT }

    default Shape getShape() {
        return Shape.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("shape").toUpperCase(java.util.Locale.ROOT));
    }

    default void setShape(Shape shape) {
        java.util.Objects.requireNonNull(shape, "shape");
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("shape", shape.name().toLowerCase(java.util.Locale.ROOT));
    }
}
