// 플레이어가 엔티티(동물과 배)를 끈으로 매기 직전에 그 엔티티의 region 스레드에서 불린다. 끌고 다니려고 맬 때는 holder() 가 플레이어이고,
// 울타리에 묶을 때는 매듭 엔티티다. 취소하면 매지 않고 끈 아이템도 줄지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Hand;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerLeashEntityEvent extends PlayerEvent implements Cancellable {

    private final Entity entity;
    private final Entity holder;
    private final Hand hand;
    private boolean cancelled;

    public PlayerLeashEntityEvent(Player player, Entity entity, Entity holder, Hand hand) {
        super(player);
        this.entity = entity;
        this.holder = holder;
        this.hand = hand;
    }

    /** 묶일 엔티티. */
    public Entity entity() { return entity; }

    /** 끈을 붙잡을 쪽(플레이어나 울타리 매듭). */
    public Entity holder() { return holder; }

    public Hand hand() { return hand; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
