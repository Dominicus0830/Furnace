// EnderDragonFlameEvent — 앉은 엔더 드래곤이 숨결 구름을 뿜기 직전. 취소하면 구름이 생기지 않는다. 드래곤의 region 스레드에서 불린다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EnderDragonFlameEvent extends EntityEvent implements Cancellable {

    private final Entity cloud;
    private boolean cancelled;

    public EnderDragonFlameEvent(Entity entity, Entity cloud) {
        super(entity);
        this.cloud = cloud;
    }

    /** 아직 월드에 없는 구름. */
    public Entity cloud() { return cloud; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
