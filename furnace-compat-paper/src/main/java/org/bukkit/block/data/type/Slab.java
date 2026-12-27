package org.bukkit.block.data.type;

import org.bukkit.block.data.Waterlogged;

/** 반 블록. */
public interface Slab extends Waterlogged {
    enum Type { TOP, BOTTOM, DOUBLE }

    default Type getType() {
        return Type.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("type").toUpperCase(java.util.Locale.ROOT));
    }

    default void setType(Type type) {
        java.util.Objects.requireNonNull(type, "type");
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("type", type.name().toLowerCase(java.util.Locale.ROOT));
    }
}
