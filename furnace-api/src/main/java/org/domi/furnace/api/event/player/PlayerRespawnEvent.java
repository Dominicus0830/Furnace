// 리스폰 직전에 그 플레이어가 죽은 자리 region 의 틱 스레드에서 불린다. 리스폰 위치를 바꿀 수 있다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.world.Location;

public final class PlayerRespawnEvent extends PlayerEvent {

    private Location respawnLocation;
    private final boolean worldSpawn;
    private final boolean anchorSpawn;
    private final boolean bedSpawn;

    public PlayerRespawnEvent(Player player, Location respawnLocation, boolean worldSpawn) {
        this(player, respawnLocation, worldSpawn, false);
    }

    public PlayerRespawnEvent(Player player, Location respawnLocation, boolean worldSpawn, boolean anchorSpawn) {
        this(player, respawnLocation, worldSpawn, anchorSpawn, !worldSpawn && !anchorSpawn);
    }

    /** bedSpawn: 침대에서 되살아남(강제 지점·정박기·월드 스폰은 false). */
    public PlayerRespawnEvent(Player player, Location respawnLocation, boolean worldSpawn, boolean anchorSpawn, boolean bedSpawn) {
        super(player);
        this.bedSpawn = bedSpawn;
        this.respawnLocation = respawnLocation;
        this.worldSpawn = worldSpawn;
        this.anchorSpawn = anchorSpawn;
    }

    /** 리스폰 정박기에서 되살아나는가(침대가 아니라). */
    public boolean isAnchorSpawn() { return anchorSpawn; }

    /** 침대에서 되살아나는가. */
    public boolean isBedSpawn() { return bedSpawn; }

    public Location respawnLocation() { return respawnLocation; }

    public void respawnLocation(Location l) { this.respawnLocation = java.util.Objects.requireNonNull(l); }

    /** 개인 스폰 지점이 없거나 무효라 월드 스폰으로 가는가. */
    public boolean isWorldSpawn() { return worldSpawn; }
}
