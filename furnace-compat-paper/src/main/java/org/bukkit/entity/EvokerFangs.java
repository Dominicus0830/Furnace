package org.bukkit.entity;

/** Paper 1.21.1 EvokerFangs 의 형(종류 가르기용). */
public interface EvokerFangs extends Entity {

    LivingEntity getOwner();

    void setOwner(LivingEntity owner);

    /** 솟기까지 남은 틱. */
    int getAttackDelay();

    /** 0 이상이어야 한다(아니면 IllegalArgumentException "Delay must be positive"). */
    void setAttackDelay(int delay);
}
