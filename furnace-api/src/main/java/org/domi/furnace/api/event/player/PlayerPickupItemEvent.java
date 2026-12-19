// 플레이어가 바닥 아이템을 줍기 직전에 그 아이템 엔티티를 가진 region 스레드에서 불린다. 취소하면 줍지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class PlayerPickupItemEvent extends PlayerEvent implements Cancellable {

    private final ItemStack item;
    private final Entity itemEntity;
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

    public PlayerPickupItemEvent(Player player, ItemStack item) { this(player, item, null, 0); }

    public PlayerPickupItemEvent(Player player, ItemStack item, Entity itemEntity, int remaining) {
        super(player);
        this.item = item;
        this.itemEntity = itemEntity;
        this.remaining = remaining;
    }

    /** 닿은 바닥 아이템 엔티티(서버가 줍기 흐름에서 부를 때만 있고, 아니면 null). */
    public Entity itemEntity() { return itemEntity; }

    /** 줍고 나서도 바닥에 남을 개수. */
    public int remaining() { return remaining; }

    /** 취소해도 아이템이 날아오는 연출(줍기 패킷)을 보낼지(Paper getFlyAtPlayer). */
    public boolean flyAtPlayer() { return flyAtPlayer; }

    public void setFlyAtPlayer(boolean flyAtPlayer) { this.flyAtPlayer = flyAtPlayer; }

    /** 줍는 스택(바닥 아이템 전체). */
    public ItemStack item() { return item; }
}
