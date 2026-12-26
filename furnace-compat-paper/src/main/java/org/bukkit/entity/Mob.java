package org.bukkit.entity;

import org.bukkit.Sound;
import org.bukkit.loot.Lootable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** AI 가 있는 몹(Bukkit 계층 이름). Paper 1.21.1 Mob 의 대상·인식·바라보기·손·경험치 멤버. */
public interface Mob extends LivingEntity, org.bukkit.loot.Lootable, io.papermc.paper.entity.Leashable {

    /** Paper: 이 몹의 길찾기. */
    com.destroystokyo.paper.entity.Pathfinder getPathfinder();

    @Override
    org.bukkit.inventory.EntityEquipment getEquipment();

    /** 해를 받아 타는 틱인가(바닐라 isSunBurnTick — 낮·하늘 보임·물·비 아님, 몹 난수를 한 번 쓴다). */
    boolean isInDaylight();

    /** 그 자리를 본다(같은 월드만, 몹의 고개 돌리는 속도로). */
    void lookAt(org.bukkit.Location location);

    void lookAt(org.bukkit.Location location, float headRotationSpeed, float maxHeadPitch);

    /** 그 엔티티를 본다(살아 있으면 눈 높이, 아니면 몸 가운데). */
    void lookAt(Entity entity);

    void lookAt(Entity entity, float headRotationSpeed, float maxHeadPitch);

    void lookAt(double x, double y, double z);

    void lookAt(double x, double y, double z, float headRotationSpeed, float maxHeadPitch);

    /** 바닐라 getHeadRotSpeed(종류별, 기본 10). */
    int getHeadRotationSpeed();

    /** 바닐라 getMaxHeadXRot(종류별, 기본 40). */
    int getMaxHeadPitch();

    /** 공격 대상을 정한다(null 이면 지운다). Paper 처럼 EntityTargetEvent 를 내지 않는다. */
    void setTarget(LivingEntity target);

    /** 지금 공격 대상(없으면 null). */
    LivingEntity getTarget();

    /** Paper aware: 거짓이면 목표·감지·길찾기·움직임 조종을 건너뛴다(중력·밀림은 그대로). */
    void setAware(boolean aware);

    boolean isAware();





    boolean isLeftHanded();

    void setLeftHanded(boolean leftHanded);

    /** 죽인 자가 없을 때 떨어뜨릴 경험치(바닐라 getExperienceReward — 장비 덤은 몹 난수). */
    int getPossibleExperienceReward();

    /** Paper getAmbientSound: 가끔 내는 주변 소리, 없으면 null. */
    @org.jetbrains.annotations.Nullable
    org.bukkit.Sound getAmbientSound();
}
