// 엔티티가 월드에 들어온 직후 엔티티의 region 스레드에서 불린다(Paper EntityAddToWorldEvent). 새로 생긴 것, 청크를 불러와 돌아온 것, 다른 월드에서 온 것과 플레이어의 접속·리스폰·월드 이동이 모두 들어간다.
// 한 월드 안에서 다른 region 으로 넘어갈 때는 불리지 않는다. 취소할 수 없다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;

public final class EntityAddToWorldEvent extends EntityEvent {

    private final String world;

    public EntityAddToWorldEvent(Entity entity, String world) {
        super(entity);
        this.world = world;
    }

    /** 들어온 월드. */
    public String world() { return world; }
}
