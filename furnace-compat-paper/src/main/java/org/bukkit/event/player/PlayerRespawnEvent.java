package org.bukkit.event.player;

import io.papermc.paper.event.player.AbstractRespawnEvent; // api-copy:import
import org.jetbrains.annotations.Unmodifiable; // api-copy:import
import java.util.Set; // api-copy:import
import org.jetbrains.annotations.ApiStatus; // api-copy:import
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
    private final boolean missingRespawnBlock;
    private final java.util.Set<RespawnFlag> respawnFlags;

    public PlayerRespawnEvent(Player respawnPlayer, Location respawnLocation, boolean isBedSpawn) {
        this(respawnPlayer, respawnLocation, isBedSpawn, false);
    }

    public PlayerRespawnEvent(Player respawnPlayer, Location respawnLocation, boolean isBedSpawn, boolean isAnchorSpawn) {
        this(respawnPlayer, respawnLocation, isBedSpawn, isAnchorSpawn, RespawnReason.DEATH);
    }

    public PlayerRespawnEvent(Player respawnPlayer, Location respawnLocation, boolean isBedSpawn, boolean isAnchorSpawn, RespawnReason respawnReason) {
        this(respawnPlayer, respawnLocation, isBedSpawn, isAnchorSpawn, false, respawnReason, com.google.common.collect.ImmutableSet.builder());
    }

    /** 1.21.3 까지의 모양. 생성된 코드와 시험이 아직 쓴다. */
    public PlayerRespawnEvent(Player respawnPlayer, Location respawnLocation, boolean isBedSpawn, boolean isAnchorSpawn, RespawnReason respawnReason,
            com.google.common.collect.ImmutableSet.Builder<RespawnFlag> respawnFlags) {
        this(respawnPlayer, respawnLocation, isBedSpawn, isAnchorSpawn, false, respawnReason, respawnFlags);
    }

    public PlayerRespawnEvent(Player respawnPlayer, Location respawnLocation, boolean isBedSpawn, boolean isAnchorSpawn, boolean missingRespawnBlock, RespawnReason respawnReason,
            com.google.common.collect.ImmutableSet.Builder<RespawnFlag> respawnFlags) {
        super(respawnPlayer);
        this.respawnLocation = respawnLocation;
        this.isBedSpawn = isBedSpawn;
        this.isAnchorSpawn = isAnchorSpawn;
        this.missingRespawnBlock = missingRespawnBlock;
        this.respawnReason = respawnReason;
        if (isBedSpawn) respawnFlags.add(RespawnFlag.BED_SPAWN);
        if (isAnchorSpawn) respawnFlags.add(RespawnFlag.ANCHOR_SPAWN);
        this.respawnFlags = respawnFlags.build();
    }

    /** 되살아나는 자리의 표지(침대·정박기·엔드 포털) — 바꿀 수 없는 집합. */
    public @NotNull java.util.Set<RespawnFlag> getRespawnFlags() { return respawnFlags; }

    /** 리스폰 정박기에서 되살아나는가. */
    public boolean isAnchorSpawn() { return isAnchorSpawn; }

    /** 되살아나는 까닭: 죽음, 엔드에서 나가는 문, 플러그인. */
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

    /**
     * Gets whether the player is missing a valid respawn block.
     * <p>
     * This will occur if the players respawn block is obstructed,
     * or it is the first death after it was either destroyed or
     * in case of a respawn anchor, ran out of charges.
     *
     * @return whether the player is missing a valid respawn block
     */
    public boolean isMissingRespawnBlock() {
        return this.missingRespawnBlock;
    }

    // api-copy:begin m41
    @ApiStatus.Internal
    public PlayerRespawnEvent(@NotNull final Player respawnPlayer, @NotNull final Location respawnLocation, final boolean isBedSpawn, final boolean isAnchorSpawn, final boolean missingRespawnBlock, @NotNull final RespawnReason respawnReason) {
        super(respawnPlayer, respawnLocation, isBedSpawn, isAnchorSpawn, missingRespawnBlock, respawnReason);
    }
    // api-copy:end m41
}
