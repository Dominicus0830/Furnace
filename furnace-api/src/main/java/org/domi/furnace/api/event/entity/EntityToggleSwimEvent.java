// 헤엄(수영 자세 깃발)이 시작되거나 끝나기 직전에 불린다(Paper·Bukkit EntityToggleSwimEvent). 취소하면 상태를 바꾸지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EntityToggleSwimEvent extends EntityEvent implements Cancellable {

    private final boolean swimming;
    private boolean cancelled;

    public EntityToggleSwimEvent(Entity entity, boolean swimming) {
        super(entity);
        this.swimming = swimming;
    }

    /** 바뀐 뒤의 상태(true 면 시작). */
    public boolean swimming() { return swimming; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
