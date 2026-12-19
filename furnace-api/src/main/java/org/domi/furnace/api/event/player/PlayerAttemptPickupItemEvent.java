// 플레이어가 줍기 지연이 끝난 바닥 아이템에 닿았을 때(인벤토리에 자리가 없어도) 아이템 엔티티를 가진 region 스레드에서 불린다.
// 취소하면 줍지 않는다. flyAtPlayer 가 참이면 취소해도 아이템이 날아오는 연출(줍기 패킷)은 보낸다(Paper PlayerAttemptPickupItemEvent).
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerAttemptPickupItemEvent extends PlayerEvent implements Cancellable {

    private final Entity item;
    private final int remaining;
    private boolean flyAtPlayer = true;
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
        this.flyAtPlayer = !cancelled;   // Paper: 취소하면 기본으로 날아오는 연출도 끈다(그 뒤 setFlyAtPlayer 로 다시 켤 수 있다)
    }

    public PlayerAttemptPickupItemEvent(Player player, Entity item, int remaining) {
        super(player);
        this.item = item;
        this.remaining = remaining;
    }

    /** 닿은 바닥 아이템 엔티티. */
    public Entity item() { return item; }

    /** 줍고 나서도 바닥에 남을 개수(인벤토리에 다 안 들어갈 때만 0 보다 크다). */
    public int remaining() { return remaining; }

    public boolean flyAtPlayer() { return flyAtPlayer; }

    public void setFlyAtPlayer(boolean flyAtPlayer) { this.flyAtPlayer = flyAtPlayer; }
}
