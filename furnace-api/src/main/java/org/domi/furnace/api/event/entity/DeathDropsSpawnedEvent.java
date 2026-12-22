// 죽으면서 떨어진 아이템이 월드에 나온 뒤 불린다(몹·플레이어). 죽은 자리를 가진 region 스레드.
// 무덤·보호 플러그인이 주변을 뒤지지 않고 아이템 개체를 바로 받는다. 떨어진 것이 하나도 없으면 불리지 않는다. 경험치 구슬은 담지 않는다.
// 떨어뜨릴 내용을 바꾸려면 EntityDeathEvent·PlayerDeathEvent 의 drops() 를 쓴다(이 이벤트는 그 뒤다).
package org.domi.furnace.api.event.entity;

import java.util.List;
import org.domi.furnace.api.entity.Entity;

public final class DeathDropsSpawnedEvent extends EntityEvent {

    private final List<Entity> items;

    public DeathDropsSpawnedEvent(Entity entity, List<Entity> items) {
        super(entity);
        this.items = List.copyOf(items);
    }

    /** 나온 아이템 개체(던진 순서). 바꿀 수 없는 목록이며, 개체 자체는 지우거나 옮길 수 있다. */
    public List<Entity> items() { return items; }
}
