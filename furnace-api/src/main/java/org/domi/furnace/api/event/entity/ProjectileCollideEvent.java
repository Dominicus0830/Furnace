// 투사체가 엔티티에 부딪쳤을 때 ProjectileHitEvent 바로 앞에 투사체를 가진 region 스레드에서 불린다. 취소하면 뒤이은 ProjectileHitEvent 가 취소된 채로 시작한다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class ProjectileCollideEvent extends EntityEvent implements Cancellable {

    private final Entity collidedWith;
    private boolean cancelled;

    public ProjectileCollideEvent(Entity entity, Entity collidedWith) {
        super(entity);
        this.collidedWith = collidedWith;
    }

    /** 부딪힌 엔티티. */
    public Entity collidedWith() { return collidedWith; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
