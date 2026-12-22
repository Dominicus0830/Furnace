// 플레이어가 박힌 화살이나 삼지창을 줍기 직전 화살의 region 스레드에서 불린다(Paper PlayerPickupArrowEvent). 크리에이티브 전용 화살과 줍지 못하는 화살, 인벤토리에 들어갈 자리가 없을 때는 불리지 않는다.
// 취소하면 줍지 않는다. item() 의 아이템을 바꾸면 바꾼 것이 들어온다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerPickupArrowEvent extends PlayerEvent implements Cancellable {

    private final Entity item;
    private final Entity arrow;
    private boolean cancelled;

    public PlayerPickupArrowEvent(Player player, Entity item, Entity arrow) {
        super(player);
        this.item = item;
        this.arrow = arrow;
    }

    /** 인벤토리에 들어갈 아이템을 담은 아이템 엔티티(월드에는 없다). */
    public Entity item() { return item; }

    /** 줍는 화살. */
    public Entity arrow() { return arrow; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
