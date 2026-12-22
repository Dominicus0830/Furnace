// 서버가 플레이어를 옮기기 직전에 텔레포트를 요청한 스레드에서 불린다. region 소유 스레드가 아닐 수 있다. 취소하면 옮기지 않는다.
// 같은 차원 안 이동과 플러그인의 다른 월드 텔레포트(to 의 월드가 다르다)에 불린다. 차원문으로 넘어갈 때는 도착 자리가 정해진 뒤 떠나온 region 스레드에서 불린다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.Location;

public final class PlayerTeleportEvent extends PlayerEvent implements Cancellable {

    private final Location from;
    private Location to;
    private final String cause;
    private final int relativeFlags;
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public PlayerTeleportEvent(Player player, Location from, Location to) {
        this(player, from, to, "UNKNOWN");
    }

    /** cause: Bukkit TeleportCause 이름(예: SPECTATE). 아직 원인을 아는 곳은 관전 시점 이동(SPECTATE)뿐이고 나머지는 UNKNOWN 이다. */
    public PlayerTeleportEvent(Player player, Location from, Location to, String cause) {
        this(player, from, to, cause, 0);
    }

    /** relativeFlags: {@link org.domi.furnace.api.entity.Entity} 의 TP_RELATIVE_* 비트 — 플러그인 teleport 에 Relative TeleportFlag 를 줬을 때(그 축의 to 값은 지금 값에 더하는 변위). */
    public PlayerTeleportEvent(Player player, Location from, Location to, String cause, int relativeFlags) {
        super(player);
        this.from = from;
        this.to = to;
        this.cause = cause;
        this.relativeFlags = relativeFlags;
    }

    public int relativeFlags() { return relativeFlags; }

    /** 원인 이름(Bukkit TeleportCause 와 같은 글자). 모르면 "UNKNOWN". */
    public String cause() { return cause; }

    public Location from() { return from; }

    public Location to() { return to; }

    /** 도착 위치를 바꾼다(Paper PlayerMoveEvent#setTo). null 이면 옮기지 않는다. 다른 월드로 바꿔도 그 월드로 간다. */
    public void to(Location to) { this.to = to; }
}
