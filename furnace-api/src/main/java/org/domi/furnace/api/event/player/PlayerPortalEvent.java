// 플레이어가 차원문(지옥문, 엔드 포털, 엔드 관문)에 충분히 머물러 다른 곳으로 넘어가기 직전에 플레이어의 region 스레드에서 불린다.
// 지옥문·엔드로 가는 문은 도착 자리(to)와 지옥문을 찾고 만드는 반경을 바꿀 수 있다(Paper PlayerPortalEvent). 엔드 관문과 엔드에서 나가는 문은 to 가 null 이고 목적 차원(toWorld)만 알려 준다.
// 엔드 포털로 엔드에서 돌아올 때는 리스폰 위치가 따로 정해진다.
// 취소하면 넘어가지 않는다(차원문 대기 시간은 이미 쓴 상태다).
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.Location;

public final class PlayerPortalEvent extends PlayerEvent implements Cancellable {

    public enum Cause { NETHER_PORTAL, END_PORTAL, END_GATEWAY }

    private final Location from;
    private final String toWorld;
    private final Cause cause;
    private Location to;
    private int searchRadius;
    private boolean canCreatePortal;
    private int creationRadius;
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public PlayerPortalEvent(Player player, Location from, String toWorld, Cause cause) { this(player, from, toWorld, cause, null, 0, false, 0); }

    public PlayerPortalEvent(Player player, Location from, String toWorld, Cause cause, Location to, int searchRadius, boolean canCreatePortal, int creationRadius) {
        super(player);
        this.from = from;
        this.toWorld = toWorld;
        this.cause = cause;
        this.to = to;
        this.searchRadius = searchRadius;
        this.canCreatePortal = canCreatePortal;
        this.creationRadius = creationRadius;
    }

    /** 도착 자리. 지옥문이면 그 둘레에서 지옥문을 찾거나 만드는 가운데 칸이다. 바꿀 수 없는 문(엔드 관문 등)이면 null. */
    public Location to() { return to; }

    /** 도착 자리를 바꾼다(다른 월드로도 된다). null 이면 취소와 같다. 처음부터 null 인 문에는 효과가 없다. */
    public void to(Location to) { this.to = to; }

    /** 지옥문을 찾는 반경(블록). */
    public int searchRadius() { return searchRadius; }

    public void searchRadius(int radius) { this.searchRadius = radius; }

    /** 찾지 못했을 때 새 지옥문을 만들어도 되는가. */
    public boolean canCreatePortal() { return canCreatePortal; }

    public void canCreatePortal(boolean canCreate) { this.canCreatePortal = canCreate; }

    /** 새 지옥문 자리를 고르는 반경(블록). */
    public int creationRadius() { return creationRadius; }

    public void creationRadius(int radius) { this.creationRadius = radius; }

    public Location from() { return from; }

    /** 가려는 차원 키(엔드 관문은 같은 차원). */
    public String toWorld() { return toWorld; }

    public Cause cause() { return cause; }
}
