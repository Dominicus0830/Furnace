// 개체(플레이어 포함)의 남은 불 시간이 바뀌기 직전에 그 개체의 region 스레드에서 불린다. 틱마다 저절로 줄어드는 것은 부르지 않는다.
// newTicks 가 0 이하면 꺼지는 것이다. 취소하면 옛 값이 남고, newTicks 는 바꿀 수 있다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EntityFireTicksChangeEvent extends EntityEvent implements Cancellable {

    private final int oldTicks;
    private int newTicks;

    public EntityFireTicksChangeEvent(Entity entity, int oldTicks, int newTicks) {
        super(entity);
        this.oldTicks = oldTicks;
        this.newTicks = newTicks;
    }

    public int oldTicks() { return oldTicks; }

    public int newTicks() { return newTicks; }

    public void setNewTicks(int newTicks) { this.newTicks = newTicks; }

    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
