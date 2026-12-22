// 주민이 직업을 얻거나 잃기 직전에 주민을 가진 region 스레드에서 불린다. 취소하면 직업이 그대로 남는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class VillagerCareerChangeEvent extends EntityEvent implements Cancellable {

    private String profession;
    private final Reason reason;
    private boolean cancelled;

    public VillagerCareerChangeEvent(Entity entity, String profession, Reason reason) {
        super(entity);
        this.profession = profession;
        this.reason = reason;
    }

    /** 새 직업(minecraft:farmer 같은 키). 잃을 때는 minecraft:none. */
    public String profession() { return profession; }

    public void profession(String profession) { this.profession = profession; }

    /** 바뀌는 까닭. */
    public Reason reason() { return reason; }

    /** 직업이 바뀌는 까닭: 일자리를 잃음, 일자리를 얻음. */
    public enum Reason { LOSING_JOB, EMPLOYED }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
