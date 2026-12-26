// 되살아날 자리가 정해진 뒤, 옮기기 전에 떠나는 자리 region 의 틱 스레드에서 불린다(플러그인이 전역 스레드에서 되살렸으면 그 스레드). 플레이어는 아직 옛 월드·옛
// 자리에 있다. 자리는 다른 월드로도 바꿀 수 있다. 죽은 뒤, 크레딧 뒤, 엔드에서 나가는 문, 플러그인의 되살리기에서 난다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.world.Location;

public final class PlayerRespawnEvent extends PlayerEvent {

    private Location respawnLocation;
    private final boolean worldSpawn;
    private final boolean anchorSpawn;
    private final boolean bedSpawn;
    private final RespawnReason reason;
    private boolean missingRespawnBlock;

    /** 되살아나는 까닭. */
    public enum RespawnReason {
        /** 죽은 뒤 리스폰 단추(또는 즉시 리스폰). */
        DEATH,
        /** 엔드에서 나가는 문(크레딧 화면을 본 뒤 포함). */
        END_PORTAL,
        /** 플러그인이 불렀다. */
        PLUGIN
    }

    public PlayerRespawnEvent(Player player, Location respawnLocation, boolean worldSpawn) {
        this(player, respawnLocation, worldSpawn, false);
    }

    public PlayerRespawnEvent(Player player, Location respawnLocation, boolean worldSpawn, boolean anchorSpawn) {
        this(player, respawnLocation, worldSpawn, anchorSpawn, !worldSpawn && !anchorSpawn);
    }

    /** bedSpawn: 침대에서 되살아남(강제 지점·정박기·월드 스폰은 false). */
    public PlayerRespawnEvent(Player player, Location respawnLocation, boolean worldSpawn, boolean anchorSpawn, boolean bedSpawn) {
        this(player, respawnLocation, worldSpawn, anchorSpawn, bedSpawn, RespawnReason.DEATH);
    }

    public PlayerRespawnEvent(Player player, Location respawnLocation, boolean worldSpawn, boolean anchorSpawn, boolean bedSpawn, RespawnReason reason) {
        super(player);
        this.reason = java.util.Objects.requireNonNull(reason, "reason");
        this.bedSpawn = bedSpawn;
        this.respawnLocation = respawnLocation;
        this.worldSpawn = worldSpawn;
        this.anchorSpawn = anchorSpawn;
    }

    /** 서버가 만든다: 리스폰 블록이 없어져 월드 스폰으로 가는지까지. */
    public PlayerRespawnEvent(Player player, Location respawnLocation, boolean worldSpawn, boolean anchorSpawn, boolean bedSpawn, RespawnReason reason,
                              boolean missingRespawnBlock) {
        this(player, respawnLocation, worldSpawn, anchorSpawn, bedSpawn, reason);
        this.missingRespawnBlock = missingRespawnBlock;
    }

    /** 정한 리스폰 블록(침대·정박기)이 없거나 막혔는가. */
    public boolean isMissingRespawnBlock() { return missingRespawnBlock; }

    /** 리스폰 정박기에서 되살아나는가(침대가 아니라). */
    public boolean isAnchorSpawn() { return anchorSpawn; }

    /** 침대에서 되살아나는가. */
    public boolean isBedSpawn() { return bedSpawn; }

    public RespawnReason reason() { return reason; }

    public Location respawnLocation() { return respawnLocation; }

    public void respawnLocation(Location l) { this.respawnLocation = java.util.Objects.requireNonNull(l); }

    /** 개인 스폰 지점이 없거나 무효라 월드 스폰으로 가는가. */
    public boolean isWorldSpawn() { return worldSpawn; }
}
