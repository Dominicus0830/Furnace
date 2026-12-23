// 탄 사람이 말 종류를 뛰게 하려 할 때 말을 가진 region 스레드에서 불린다. 취소하면 앞발을 들지 않고 뛰는 소리도 나지 않는다. 실제 높이는 탄 사람의 클라이언트가 정한다. 낙타는 불리지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class HorseJumpEvent extends EntityEvent implements Cancellable {

    private float power;
    private boolean cancelled;

    public HorseJumpEvent(Entity entity, float power) {
        super(entity);
        this.power = power;
    }

    /** 뛰는 힘(0.4~1.0). */
    public float power() { return power; }

    public void power(float power) { this.power = power; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
