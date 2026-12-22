// 살아 있는 개체가 겹친 상대를 밀기 직전에 그 개체의 region 스레드에서 불린다. 취소하면 그 둘 사이의 밀기만 없다.
// 겹쳐 있는 동안 틱마다 불리므로 처리기는 가볍게 둔다. entity() 가 미는 쪽, other() 가 상대다(플레이어가 미는 쪽인 밀림은 클라이언트가 정해 부르지 않는다).
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EntityCollideEvent extends EntityEvent implements Cancellable {

    private final Entity other;

    public EntityCollideEvent(Entity entity, Entity other) {
        super(entity);
        this.other = other;
    }

    public Entity other() { return other; }

    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
