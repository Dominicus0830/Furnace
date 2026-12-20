// 살아 있는 것이 치명상을 입어 죽기 직전(bypasses_invulnerability 피해는 제외) 그 개체의 region 스레드에서 불린다(Paper EntityResurrectEvent).
// 불사의 토템이 없으면 처음부터 취소된 채 불린다(Paper 와 같다) — 처리기가 취소를 풀면 토템 없이도 되살아난다(토템은 줄지 않고 통계·발전과제도 없다).
// 토템이 있으면 취소되지 않은 채 불리고, 취소하면 토템을 쓰지 않고 그대로 죽는다. hand 는 토템을 든 손(없으면 null).
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Hand;
import org.domi.furnace.api.event.Cancellable;

public final class EntityResurrectEvent extends EntityEvent implements Cancellable {

    private final Hand hand;
    private boolean cancelled;

    public EntityResurrectEvent(Entity entity, Hand hand) {
        super(entity);
        this.hand = hand;
        this.cancelled = hand == null;
    }

    /** 토템을 든 손. 토템이 없으면 null. */
    public Hand hand() { return hand; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
