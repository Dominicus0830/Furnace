// EnderDragonFireballHitEvent — 드래곤 화염구가 부딪혀 숨결 구름을 만들기 직전. entity() 는 화염구다. 취소하면 구름이 생기지 않는다(화염구는 사라진다). 화염구의 region 스레드에서 불린다.
package org.domi.furnace.api.event.entity;

import java.util.List;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EnderDragonFireballHitEvent extends EntityEvent implements Cancellable {

    private final List<Entity> targets;
    private final Entity cloud;
    private boolean cancelled;

    public EnderDragonFireballHitEvent(Entity entity, List<Entity> targets, Entity cloud) {
        super(entity);
        this.targets = targets;
        this.cloud = cloud;
    }

    /** 둘레의 생물들(바꿀 수 없는 목록). */
    public List<Entity> targets() { return targets; }

    /** 아직 월드에 없는 구름. */
    public Entity cloud() { return cloud; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
