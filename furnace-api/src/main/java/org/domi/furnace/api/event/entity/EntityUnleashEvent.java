// 끈에 묶인 엔티티(동물과 배)의 끈이 풀리기 직전에 그 엔티티의 region 스레드에서 불린다. 플레이어가 풀면 player() 와 hand() 가 있다.
// 취소하면 끈이 그대로다. 다만 묶인 쪽이나 붙잡은 쪽이 없어진 때(HOLDER_GONE, 죽어서 생긴 PLAYER_UNLEASH)와 다른 차원으로 옮긴 때는 Paper 처럼 취소해도 풀린다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Hand;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class EntityUnleashEvent extends EntityEvent implements Cancellable {

    private final UnleashReason reason;
    private final Player player;
    private final Hand hand;
    private boolean dropLead;
    private boolean cancelled;

    /** @param player 푸는 플레이어(없으면 null)  @param hand 그 손(플레이어가 없으면 null) */
    public EntityUnleashEvent(Entity entity, UnleashReason reason, boolean dropLead, Player player, Hand hand) {
        super(entity);
        this.reason = reason;
        this.dropLead = dropLead;
        this.player = player;
        this.hand = hand;
    }

    public UnleashReason reason() { return reason; }

    /** 직접 푸는 플레이어. 플레이어가 푼 것이 아니면 null. */
    public Player player() { return player; }

    /** 푸는 데 쓴 손. 플레이어가 푼 것이 아니면 null. */
    public Hand hand() { return hand; }

    /** 끈 아이템을 떨구는가. */
    public boolean dropLead() { return dropLead; }

    public void setDropLead(boolean dropLead) { this.dropLead = dropLead; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
