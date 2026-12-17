package com.destroystokyo.paper.entity;

/** Paper CraftRangedEntity: 원거리 공격을 상태 손잡이로 넘기는 공통 몸통. */
public interface CraftRangedEntity extends RangedEntity {

    @Override
    default void rangedAttack(org.bukkit.entity.LivingEntity target, float charge) {
        java.util.UUID id = target.getUniqueId();
        org.domi.furnace.compat.paper.EntityStates.write(((org.bukkit.craftbukkit.entity.CraftEntity) this).furnaceHandle(), org.domi.furnace.api.entity.MobState.class, s -> s.rangedAttack(id, charge), "RangedEntity#rangedAttack");
    }

    @Override
    default void setChargingAttack(boolean raiseHands) {
        org.domi.furnace.compat.paper.EntityStates.write(((org.bukkit.craftbukkit.entity.CraftEntity) this).furnaceHandle(), org.domi.furnace.api.entity.MobState.class, s -> s.setAggressive(raiseHands), "RangedEntity#setChargingAttack");
    }
}
