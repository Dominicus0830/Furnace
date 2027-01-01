// Paper API 1.21.1 Rail (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data;

import java.util.Set;

public interface Rail extends Waterlogged {

    enum Shape { NORTH_SOUTH, EAST_WEST, ASCENDING_EAST, ASCENDING_WEST, ASCENDING_NORTH, ASCENDING_SOUTH, SOUTH_EAST, SOUTH_WEST, NORTH_WEST, NORTH_EAST }

    default Rail.Shape getShape() {
        return Rail.Shape.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("shape").toUpperCase(java.util.Locale.ROOT));
    }

    default void setShape(Rail.Shape value) {
        java.util.Objects.requireNonNull(value, "value");
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("shape", value.name().toLowerCase(java.util.Locale.ROOT));
    }

    default Set<Rail.Shape> getShapes() {
        java.util.EnumSet<Rail.Shape> out = java.util.EnumSet.noneOf(Rail.Shape.class);
        for (String v : ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).propValues("shape")) out.add(Rail.Shape.valueOf(v.toUpperCase(java.util.Locale.ROOT)));
        return java.util.Collections.unmodifiableSet(out);
    }
}
