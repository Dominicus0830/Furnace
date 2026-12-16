package org.bukkit.entity;

import java.util.Collection;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
public interface Sniffer extends Animals {

    /**
     * Represents the current state of the Sniffer.
     */
    public enum State {
        IDLING,
        FEELING_HAPPY,
        SCENTING,
        SNIFFING,
        SEARCHING,
        DIGGING,
        RISING;
    }

    @NotNull Collection<Location> getExploredLocations();

    void removeExploredLocation(@NotNull Location location);

    void addExploredLocation(@NotNull Location location);

    @NotNull State getState();

    void setState(@NotNull State state);

    @Nullable Location findPossibleDigLocation();

    boolean canDig();
}
