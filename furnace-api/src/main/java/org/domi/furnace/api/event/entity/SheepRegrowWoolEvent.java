// 양이 풀을 먹고 털이 다시 자라기 직전에 양의 region 스레드에서 불린다(Paper SheepRegrowWoolEvent). 취소하면 털이 자라지 않고 새끼 양도 더 빨리 크지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class SheepRegrowWoolEvent extends EntityEvent implements Cancellable {

    private boolean cancelled;

    public SheepRegrowWoolEvent(Entity entity) {
        super(entity);
    }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
