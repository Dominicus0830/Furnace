// 엔더맨이 달아나려고 순간 이동하기 직전에 엔더맨의 region 스레드에서 불린다(Paper EndermanEscapeEvent). 취소하면 순간 이동하지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EndermanEscapeEvent extends EntityEvent implements Cancellable {

    private final Reason reason;
    private boolean cancelled;

    public EndermanEscapeEvent(Entity entity, Reason reason) {
        super(entity);
        this.reason = reason;
    }

    /** 달아나는 이유. */
    public Reason reason() { return reason; }

    /**
     * RUNAWAY = 낮이라 싸움을 그만둠, INDIRECT = 투사체나 물약을 피함, STARE = 쳐다보는 플레이어가 가까움.
     */
    public enum Reason { RUNAWAY, INDIRECT, STARE }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
