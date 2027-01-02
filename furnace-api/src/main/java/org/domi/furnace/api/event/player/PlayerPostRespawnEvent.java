// 플레이어가 죽어서(또는 엔드 크레딧 뒤) 리스폰을 마친 뒤(Paper PlayerPostRespawnEvent) 그 플레이어를 가진 region 스레드에서 불린다.
// 다른 차원으로 리스폰했으면 PlayerChangedWorldEvent 다음이다. 취소할 수 없고, 알리기만 한다. 리스폰 직전 PlayerRespawnEvent 가 바꾼 위치가 respawnedLocation 이다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.world.Location;

public final class PlayerPostRespawnEvent extends PlayerEvent {

    private final Location respawnedLocation;
    private final boolean bedSpawn;

    private final boolean anchorSpawn;
    private final boolean missingRespawnBlock;
    private final PlayerRespawnEvent.RespawnReason reason;

    public PlayerPostRespawnEvent(Player player, Location respawnedLocation, boolean bedSpawn) {
        this(player, respawnedLocation, bedSpawn, false, false, PlayerRespawnEvent.RespawnReason.DEATH);
    }

    public PlayerPostRespawnEvent(Player player, Location respawnedLocation, boolean bedSpawn, boolean anchorSpawn, boolean missingRespawnBlock,
            PlayerRespawnEvent.RespawnReason reason) {
        super(player);
        this.respawnedLocation = respawnedLocation;
        this.bedSpawn = bedSpawn;
        this.anchorSpawn = anchorSpawn;
        this.missingRespawnBlock = missingRespawnBlock;
        this.reason = reason;
    }

    public boolean isAnchorSpawn() { return anchorSpawn; }

    public boolean isMissingRespawnBlock() { return missingRespawnBlock; }

    public PlayerRespawnEvent.RespawnReason reason() { return reason; }

    /** 리스폰한 위치. */
    public Location respawnedLocation() { return respawnedLocation; }

    /**
     * 침대·정박기 리스폰이었는가(Paper isBedSpawn). Paper 1.21.1 은 이 값을 항상 false 로 넘긴다(바이트코드로 확인) — Furnace 도 같다.
     */
    public boolean isBedSpawn() { return bedSpawn; }
}
