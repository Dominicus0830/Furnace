package org.bukkit.event.player;

import com.google.common.base.Preconditions;
import org.jetbrains.annotations.NotNull;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;

public class PlayerRespawnEvent extends PlayerEvent {

    private Location respawnLocation;
    private final boolean isBedSpawn;

    public PlayerRespawnEvent(Player respawnPlayer, Location respawnLocation, boolean isBedSpawn) {
        super(respawnPlayer);
        this.respawnLocation = respawnLocation;
        this.isBedSpawn = isBedSpawn;
    }

    public Location getRespawnLocation() { return respawnLocation; }

    public void setRespawnLocation(Location respawnLocation) {
        if (respawnLocation == null || respawnLocation.getWorld() == null) throw new IllegalArgumentException("respawnLocation must have a world");
        this.respawnLocation = respawnLocation;
    }

    /** 침대·리스폰 닻 자리에서 되살아나는가(월드 스폰이 아니다). */
    public boolean isBedSpawn() { return isBedSpawn; }

    private static final HandlerList handlers = new HandlerList();

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }

    public enum RespawnFlag {
        /**
         * Will use the bed spawn location
         */
        BED_SPAWN,
        /**
         * Will use the respawn anchor location
         */
        ANCHOR_SPAWN,
        /**
         * Is caused by going to the end portal in the end.
         */
        END_PORTAL,
    }

    /**
     * An enum to specify the reason a respawn event was called.
     */
    public enum RespawnReason {

        /**
         * When the player dies and presses the respawn button.
         */
        DEATH,
        /**
         * When the player exits the end through the end portal.
         */
        END_PORTAL,
        /**
         * When a plugin respawns the player.
         */
        PLUGIN;
    }
}
