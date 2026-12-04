// 엔티티가 월드에서 빠질 때(Paper EntityRemoveEvent) 그 엔티티의 소유 스레드에서, 빠지기 직전에 불린다. 취소할 수 없다.
// 플레이어는 내지 않고, 원인이 없는 지우기(바닐라 discard·차원 이동 등)도 내지 않는다(Paper 와 같다).
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;

public final class EntityRemoveEvent extends EntityEvent {

    /** 빠지는 원인(Paper EntityRemoveEvent.Cause 와 같은 이름·순서). */
    public enum Cause { DEATH, DESPAWN, DROP, ENTER_BLOCK, EXPLODE, HIT, MERGE, OUT_OF_WORLD, PICKUP, PLAYER_QUIT, PLUGIN, TRANSFORMATION, UNLOAD, DISCARD }

    private final Cause cause;

    public EntityRemoveEvent(Entity entity, Cause cause) {
        super(entity);
        this.cause = cause;
    }

    public Cause cause() { return cause; }
}
