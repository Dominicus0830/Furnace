// WardenAngerChangeEvent — 워든이 어떤 엔티티에게 더 화나기 직전. 새 화남 값(0~150)을 바꾸거나 취소할 수 있다. 워든의 region 스레드에서 불린다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class WardenAngerChangeEvent extends EntityEvent implements Cancellable {

    private final Entity target;
    private final int oldAnger;
    private int newAnger;
    private boolean cancelled;

    public WardenAngerChangeEvent(Entity entity, Entity target, int oldAnger, int newAnger) {
        super(entity);
        this.target = target;
        this.oldAnger = oldAnger;
        this.newAnger = newAnger;
    }

    /** 화나게 한 엔티티. */
    public Entity target() { return target; }

    /** 지금 값. */
    public int oldAnger() { return oldAnger; }

    /** 바뀔 값. */
    public int newAnger() { return newAnger; }

    public void newAnger(int newAnger) { this.newAnger = newAnger; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
