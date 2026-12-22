// EnderDragonShootFireballEvent — 엔더 드래곤이 화염구를 쏘기 직전. 취소하면 쏘지 않는다. 드래곤의 region 스레드에서 불린다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EnderDragonShootFireballEvent extends EntityEvent implements Cancellable {

    private final Entity fireball;
    private boolean cancelled;

    public EnderDragonShootFireballEvent(Entity entity, Entity fireball) {
        super(entity);
        this.fireball = fireball;
    }

    /** 아직 월드에 없는 화염구. */
    public Entity fireball() { return fireball; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
