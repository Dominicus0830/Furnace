package com.destroystokyo.paper.event.player;

import io.papermc.paper.event.player.AbstractRespawnEvent; // api-copy:import
import org.bukkit.event.player.PlayerRespawnEvent; // api-copy:import
import org.jspecify.annotations.NullMarked; // api-copy:import
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.ApiStatus;

/**
 * Fired after a player has respawned
 */
public class PlayerPostRespawnEvent extends PlayerEvent {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private final Location respawnedLocation;
    private final boolean isBedSpawn;

    @ApiStatus.Internal
    public PlayerPostRespawnEvent(final Player respawnPlayer, final Location respawnedLocation, final boolean isBedSpawn) {
        super(respawnPlayer);
        this.respawnedLocation = respawnedLocation;
        this.isBedSpawn = isBedSpawn;
    }

    /**
     * Returns the location of the respawned player
     *
     * @return location of the respawned player
     */
    public Location getRespawnedLocation() {
        return this.respawnedLocation.clone();
    }

    /**
     * Checks if the player respawned to their bed
     *
     * @return whether the player respawned to their bed
     */
    public boolean isBedSpawn() {
        return this.isBedSpawn;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }

    // api-copy:begin m1
    @ApiStatus.Internal
    public PlayerPostRespawnEvent(
        final Player respawnPlayer,
        final Location respawnLocation,
        final boolean isBedSpawn,
        final boolean isAnchorSpawn,
        final boolean missingRespawnBlock,
        final PlayerRespawnEvent.RespawnReason respawnReason
    ) {
        super(respawnPlayer, respawnLocation, isBedSpawn, isAnchorSpawn, missingRespawnBlock, respawnReason);
    }
    // api-copy:end m1
}
