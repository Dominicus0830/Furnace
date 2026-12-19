// 그림·액자·끈 매듭 같은 걸이 엔티티가 부서지기 직전에 그 엔티티를 가진 region 스레드에서 불린다. 취소하면 부서지지 않는다(Paper HangingBreakEvent).
package org.domi.furnace.api.event.hanging;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.event.entity.EntityEvent;

public final class HangingBreakEvent extends EntityEvent implements Cancellable {

    /** 부서지는 까닭(Bukkit RemoveCause 와 같은 이름). */
    public enum Cause { EXPLOSION, ENTITY, OBSTRUCTION, PHYSICS, DEFAULT }

    private final Cause cause;
    private final Entity remover;
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    /** @param hanging 부서지는 걸이 엔티티  @param remover 부순 엔티티(없으면 null) */
    public HangingBreakEvent(Entity hanging, Cause cause, Entity remover) {
        super(hanging);
        this.cause = cause;
        this.remover = remover;
    }

    public Entity hanging() { return entity(); }

    public Cause cause() { return cause; }

    /** 부순 엔티티. 있으면 Bukkit 에서는 HangingBreakByEntityEvent 로 전달된다. */
    public Entity remover() { return remover; }
}
