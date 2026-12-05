package org.bukkit.event.entity;

import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;

/** 대상이 살아 있는 엔티티일 때의 {@link EntityTargetEvent}(Paper 1.21.1 과 같다 — 살아 있지 않은 대상으로는 바꿀 수 없다). */
public class EntityTargetLivingEntityEvent extends EntityTargetEvent {

    public EntityTargetLivingEntityEvent(Entity entity, LivingEntity target, TargetReason reason) {
        super(entity, target, reason);
    }

    @Override
    public LivingEntity getTarget() { return (LivingEntity) super.getTarget(); }

    /** 살아 있는 엔티티나 null 만 받는다(다른 것은 조용히 무시 — Paper 와 같다). */
    @Override
    public void setTarget(Entity target) {
        if (target == null || target instanceof LivingEntity) super.setTarget(target);
    }
}
