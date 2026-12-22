// 플레이어가 아닌 살아 있는 엔티티가 뛰기 직전에 엔티티의 region 스레드에서 불린다(Paper EntityJumpEvent). 취소하면 뛰지 않는다. 플레이어는 PlayerJumpEvent 다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EntityJumpEvent extends EntityEvent implements Cancellable {

    private boolean cancelled;

    public EntityJumpEvent(Entity entity) {
        super(entity);
    }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
