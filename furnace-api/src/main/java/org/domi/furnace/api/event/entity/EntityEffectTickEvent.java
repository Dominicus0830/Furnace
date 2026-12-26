// 상태 효과가 이번 틱에 적용되기 직전에 그 엔티티의 소유 스레드에서 불린다(Paper EntityEffectTickEvent). 취소하면 이번 적용만 건너뛴다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EntityEffectTickEvent extends EntityEvent implements Cancellable {

    private final String effect;
    private final int amplifier;
    private boolean cancelled;

    public EntityEffectTickEvent(Entity entity, String effect, int amplifier) {
        super(entity);
        this.effect = effect;
        this.amplifier = amplifier;
    }

    /** 효과 이름(minecraft:poison 꼴). */
    public String effect() { return effect; }

    public int amplifier() { return amplifier; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
