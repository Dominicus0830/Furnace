// 리스폰 직전에 연결 스레드에서 불린다. 리스폰 위치를 바꿀 수 있다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.world.Location;

public final class PlayerRespawnEvent extends PlayerEvent {

    private Location respawnLocation;
    private final boolean worldSpawn;
    private final boolean anchorSpawn;

    public PlayerRespawnEvent(Player player, Location respawnLocation, boolean worldSpawn) {
        this(player, respawnLocation, worldSpawn, false);
    }

    public PlayerRespawnEvent(Player player, Location respawnLocation, boolean worldSpawn, boolean anchorSpawn) {
        super(player);
        this.respawnLocation = respawnLocation;
        this.worldSpawn = worldSpawn;
        this.anchorSpawn = anchorSpawn;
    }

    /** 리스폰 정박기에서 되살아나는가(침대가 아니라). */
    public boolean isAnchorSpawn() { return anchorSpawn; }

    public Location respawnLocation() { return respawnLocation; }

    public void respawnLocation(Location l) { this.respawnLocation = java.util.Objects.requireNonNull(l); }

    /** 개인 스폰 지점이 없거나 무효라 월드 스폰으로 가는가. */
    public boolean isWorldSpawn() { return worldSpawn; }
}
