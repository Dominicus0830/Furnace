// 엔티티가 월드에서 빠진 직후 엔티티의 region 스레드에서 불린다(Paper EntityRemoveFromWorldEvent). 죽거나 지워진 것, 청크와 함께 내려간 것, 다른 월드로 간 것과 플레이어의 퇴장·죽음·월드 이동이 모두 들어간다.
// 한 월드 안에서 다른 region 으로 넘어갈 때는 불리지 않는다. 취소할 수 없다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;

public final class EntityRemoveFromWorldEvent extends EntityEvent {

    private final String world;

    public EntityRemoveFromWorldEvent(Entity entity, String world) {
        super(entity);
        this.world = world;
    }

    /** 빠진 월드. */
    public String world() { return world; }
}
