// 겉날개 활공이 시작되거나 끝나기 직전에 불린다(Paper·Bukkit EntityToggleGlideEvent). 취소하면 상태를 바꾸지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EntityToggleGlideEvent extends EntityEvent implements Cancellable {

    private final boolean gliding;
    private boolean cancelled;

    public EntityToggleGlideEvent(Entity entity, boolean gliding) {
        super(entity);
        this.gliding = gliding;
    }

    /** 바뀐 뒤의 상태(true 면 시작). */
    public boolean gliding() { return gliding; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
