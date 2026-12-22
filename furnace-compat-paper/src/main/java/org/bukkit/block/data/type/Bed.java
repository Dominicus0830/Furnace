package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;

/** 침대. */
public interface Bed extends Directional {
    enum Part { HEAD, FOOT }

    default Part getPart() { return Part.valueOf(((org.domi.furnace.compat.paper.CompatBlockData) this).rawProp("part").toUpperCase(java.util.Locale.ROOT)); }
    default void setPart(Part part) {
        java.util.Objects.requireNonNull(part, "part");
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setRawProp("part", part.name().toLowerCase(java.util.Locale.ROOT));
    }
    default boolean isOccupied() { return ((org.domi.furnace.compat.paper.CompatBlockData) this).boolProp("occupied"); }
    default void setOccupied(boolean occupied) { ((org.domi.furnace.compat.paper.CompatBlockData) this).setBoolProp("occupied", occupied); }
}
