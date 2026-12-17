package com.destroystokyo.paper.entity;

/** Paper 1.21.1 RangedEntity: 원거리 공격을 하는 몹(해골·위더·마녀·눈사람·피글린·환영사·라마·익사체·약탈자). */
public interface RangedEntity extends org.bukkit.entity.Mob {

    /** 대상에게 원거리 공격을 한다(charge 는 당김 세기). */
    void rangedAttack(org.bukkit.entity.LivingEntity target, float charge);

    /** 공격 준비(팔 올리기) 상태를 바꾼다. */
    void setChargingAttack(boolean raiseHands);

    /** 공격 준비 중인가(손을 들고 있는가). */
    default boolean isChargingAttack() {
        return isHandRaised();
    }
}
