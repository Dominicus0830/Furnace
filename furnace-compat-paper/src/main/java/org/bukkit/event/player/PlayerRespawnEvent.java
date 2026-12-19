package org.bukkit.event.player;

import com.google.common.base.Preconditions;
import org.jetbrains.annotations.NotNull;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;

public class PlayerRespawnEvent extends PlayerEvent {

    private Location respawnLocation;
    private final boolean isBedSpawn;
    private final boolean isAnchorSpawn;
    private final RespawnReason respawnReason;

    public PlayerRespawnEvent(Player respawnPlayer, Location respawnLocation, boolean isBedSpawn) {
        this(respawnPlayer, respawnLocation, isBedSpawn, false);
    }

    public PlayerRespawnEvent(Player respawnPlayer, Location respawnLocation, boolean isBedSpawn, boolean isAnchorSpawn) {
        this(respawnPlayer, respawnLocation, isBedSpawn, isAnchorSpawn, RespawnReason.DEATH);
    }

    public PlayerRespawnEvent(Player respawnPlayer, Location respawnLocation, boolean isBedSpawn, boolean isAnchorSpawn, RespawnReason respawnReason) {
        super(respawnPlayer);
        this.respawnLocation = respawnLocation;
        this.isBedSpawn = isBedSpawn;
        this.isAnchorSpawn = isAnchorSpawn;
        this.respawnReason = respawnReason;
    }

    /** 리스폰 정박기에서 되살아나는가. */
    public boolean isAnchorSpawn() { return isAnchorSpawn; }

    /** 리스폰 이유(Furnace 는 죽음 뒤 리스폰만 이 이벤트로 낸다). */
    public @NotNull RespawnReason getRespawnReason() { return respawnReason; }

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
