package org.bukkit.block;

import org.bukkit.Location;
import org.jetbrains.annotations.Nullable;

/** Paper 1.21.1 EndGateway. */
public interface EndGateway extends TileState {

    @Nullable
    Location getExitLocation();

    void setExitLocation(@Nullable Location location);

    boolean isExactTeleport();

    void setExactTeleport(boolean exact);

    long getAge();

    void setAge(long age);
}
