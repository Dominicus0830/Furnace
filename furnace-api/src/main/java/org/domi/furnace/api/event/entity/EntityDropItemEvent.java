// 엔티티가 아이템을 떨어뜨리기 직전에 엔티티의 region 스레드에서 불린다(Paper EntityDropItemEvent). 알을 낳는 닭, 뿔을 떨구는 염소, 부서진 보트와 수레 등이다. 취소하면 아이템이 나오지 않는다.
// 죽을 때의 전리품은 EntityDeathEvent, 플레이어가 버리는 것은 PlayerDropItemEvent 다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EntityDropItemEvent extends EntityEvent implements Cancellable {

    private final Entity item;
    private boolean cancelled;

    public EntityDropItemEvent(Entity entity, Entity item) {
        super(entity);
        this.item = item;
    }

    /** 나올 아이템 엔티티(아직 월드에 없다). */
    public Entity item() { return item; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
