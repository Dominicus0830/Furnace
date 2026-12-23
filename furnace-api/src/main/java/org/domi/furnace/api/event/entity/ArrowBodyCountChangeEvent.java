// 몸에 박힌 화살 수가 바뀌기 직전에 그 region 스레드에서 불린다. 수를 바꿀 수 있고, 취소하면 그대로 남는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class ArrowBodyCountChangeEvent extends EntityEvent implements Cancellable {

    private final boolean reset;
    private final int oldAmount;
    private int newAmount;
    private boolean cancelled;

    public ArrowBodyCountChangeEvent(Entity entity, boolean reset, int oldAmount, int newAmount) {
        super(entity);
        this.reset = reset;
        this.oldAmount = oldAmount;
        this.newAmount = newAmount;
    }

    /** 되살아나며 0 으로 되돌리는 것인가. */
    public boolean reset() { return reset; }

    /** 지금 박힌 수. */
    public int oldAmount() { return oldAmount; }

    /** 새 수. */
    public int newAmount() { return newAmount; }

    public void newAmount(int newAmount) { this.newAmount = newAmount; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
