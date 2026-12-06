// 좀비 피글린이 화낼 시간을 정한 직후(Paper PigZombieAngerEvent)에 그 몹의 region 스레드에서 불린다. 맞았을 때·대상이 바뀔 때·모두에게 화낼 때.
// 취소하면 화난 대상을 지우고(시간은 그대로) 맞은 대상 목표를 멈춘다. newAnger 를 바꾸면 그 틱 수만큼 화낸다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class PigZombieAngerEvent extends EntityEvent implements Cancellable {

    private final Entity target;
    private int newAnger;
    private boolean cancelled;

    public PigZombieAngerEvent(Entity pigZombie, Entity target, int newAnger) {
        super(pigZombie);
        this.target = target;
        this.newAnger = newAnger;
    }

    /** 화난 대상(없거나 못 찾으면 null). */
    public Entity target() { return target; }

    /** 화낼 틱 수. */
    public int newAnger() { return newAnger; }

    public void newAnger(int newAnger) { this.newAnger = newAnger; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
