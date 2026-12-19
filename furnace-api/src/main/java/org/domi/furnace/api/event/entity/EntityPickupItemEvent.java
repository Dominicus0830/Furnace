// 생물(플레이어)이 바닥 아이템을 줍기 직전에 아이템 엔티티를 가진 region 스레드에서 불린다. 취소하면 줍지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EntityPickupItemEvent extends EntityEvent implements Cancellable {

    private final Entity item;
    private final int remaining;
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public EntityPickupItemEvent(Entity entity, Entity item, int remaining) {
        super(entity);
        this.item = item;
        this.remaining = remaining;
    }

    /** 줍는 바닥 아이템 엔티티. */
    public Entity item() { return item; }

    /** 줍고 나서도 바닥에 남을 개수. */
    public int remaining() { return remaining; }
}
