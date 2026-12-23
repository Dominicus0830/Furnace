// 스트라이더가 추워서 떨기 시작하거나 멈추기 직전에 그 region 스레드에서 불린다. 취소하면 지금 상태로 남는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class StriderTemperatureChangeEvent extends EntityEvent implements Cancellable {

    private final boolean shivering;
    private boolean cancelled;

    public StriderTemperatureChangeEvent(Entity entity, boolean shivering) {
        super(entity);
        this.shivering = shivering;
    }

    /** 떨기 시작하면 참, 멈추면 거짓. */
    public boolean shivering() { return shivering; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
