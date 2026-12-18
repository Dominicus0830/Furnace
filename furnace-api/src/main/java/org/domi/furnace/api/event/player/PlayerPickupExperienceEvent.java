// 플레이어가 경험치 구슬을 줍기 직전(주울 수 있는 시간이 됐을 때)에 구슬이 있는 region 스레드에서 불린다(Paper PlayerPickupExperienceEvent).
// 취소하면 구슬은 그대로 남고 주울 수 있는 대기 시간도 바뀌지 않는다. 구독자가 없으면 객체를 만들지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerPickupExperienceEvent extends PlayerEvent implements Cancellable {

    private final Entity orb;
    private boolean cancelled;

    public PlayerPickupExperienceEvent(Player player, Entity orb) {
        super(player);
        this.orb = orb;
    }

    public Entity orb() { return orb; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
