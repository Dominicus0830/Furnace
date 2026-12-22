package org.bukkit.block.data.type;

import org.bukkit.block.data.Attachable;
import org.bukkit.block.data.MultipleFacing;
import org.bukkit.block.data.Powerable;

/** 철사(tripwire). */
public interface Tripwire extends Attachable, Powerable, MultipleFacing {
    default boolean isDisarmed() { return ((org.domi.furnace.compat.paper.CompatBlockData) this).boolProp("disarmed"); }
    default void setDisarmed(boolean disarmed) { ((org.domi.furnace.compat.paper.CompatBlockData) this).setBoolProp("disarmed", disarmed); }
}
