package org.domi.furnace.api.entity;

/**
 * 바닐라·Paper 생물 값(Paper LivingEntity API 의 공기·무적 시간·마지막 피해·처치자·활공·수영·잠·오르기·점프·줍기·숨·방패 지연).
 * 몹은 {@link LivingEntityState}(소유 region 스레드), 플레이어는 핸들 {@link Player} 가 곧바로 준다.
 */
public interface LivingValues extends EntityValues {

    /** 남은 공기(바닐라 getAirSupply). */
    default int air() { throw new UnsupportedOperationException("air"); }

    default void setAir(int ticks) { throw new UnsupportedOperationException("setAir"); }

    /** 최대 공기(Paper maxAirTicks — 기본은 종류 값, NBT Bukkit.MaxAirSupply). */
    default int maxAir() { throw new UnsupportedOperationException("maxAir"); }

    default void setMaxAir(int ticks) { throw new UnsupportedOperationException("setMaxAir"); }

    /** 남은 무적 틱(바닐라 invulnerableTime). */
    default int noDamageTicks() { throw new UnsupportedOperationException("noDamageTicks"); }

    default void setNoDamageTicks(int ticks) { throw new UnsupportedOperationException("setNoDamageTicks"); }

    /** 맞은 뒤 무적 틱(Paper invulnerableDuration, 기본 20). */
    default int maxNoDamageTicks() { throw new UnsupportedOperationException("maxNoDamageTicks"); }

    default void setMaxNoDamageTicks(int ticks) { throw new UnsupportedOperationException("setMaxNoDamageTicks"); }

    /** 마지막 피해량(바닐라 lastHurt). */
    default float lastDamage() { throw new UnsupportedOperationException("lastDamage"); }

    default void setLastDamage(float damage) { throw new UnsupportedOperationException("setLastDamage"); }

    /** 처치 공로를 가진 플레이어(바닐라 lastHurtByPlayer, 없으면 empty). */
    default java.util.Optional<java.util.UUID> killer() { throw new UnsupportedOperationException("killer"); }

    /** Paper setKiller: 그 플레이어(접속 중이어야)에게 100 틱 처치 공로, null 이면 지운다. */
    default void setKiller(java.util.UUID player) { throw new UnsupportedOperationException("setKiller"); }

    /** 겉날개 활공(공유 깃발 7). */
    default boolean gliding() { throw new UnsupportedOperationException("gliding"); }

    default void setGliding(boolean gliding) { throw new UnsupportedOperationException("setGliding"); }

    /** 수영(공유 깃발 4). */
    default boolean swimming() { throw new UnsupportedOperationException("swimming"); }

    default void setSwimming(boolean swimming) { throw new UnsupportedOperationException("setSwimming"); }

    /** 아이템을 쓰는 중인가(바닐라 isUsingItem — Bukkit isHandRaised). */
    default boolean usingItem() { throw new UnsupportedOperationException("usingItem"); }

    /** 방패로 막는 중인가(바닐라 isBlocking — Paper 방패 지연 포함). */
    default boolean blocking() { throw new UnsupportedOperationException("blocking"); }

    /** 자고 있는가(바닐라 isSleeping). */
    default boolean sleeping() { throw new UnsupportedOperationException("sleeping"); }

    /** 사다리·덩굴 등에 매달렸는가(바닐라 onClimbable). */
    default boolean climbing() { throw new UnsupportedOperationException("climbing"); }

    /** 점프 입력(바닐라 jumping). */
    default boolean jumping() { throw new UnsupportedOperationException("jumping"); }

    /** Paper setJumping: 점프 입력, 몹이고 참이면 점프 조종도. */
    default void setJumping(boolean jumping) { throw new UnsupportedOperationException("setJumping"); }

    /** 아이템을 주울 수 있는가(몹 Mob.canPickUpLoot, 그 밖 Paper bukkitPickUpLoot). */
    default boolean canPickupItems() { throw new UnsupportedOperationException("canPickupItems"); }

    default void setCanPickupItems(boolean pickup) { throw new UnsupportedOperationException("setCanPickupItems"); }

    /** 물속에서 숨 쉬는가(#can_breathe_under_water). */
    default boolean canBreatheUnderwater() { throw new UnsupportedOperationException("canBreatheUnderwater"); }

    /** 방패를 든 뒤 막기 시작까지 틱(Paper shieldBlockingDelay, 기본 5). */
    default int shieldBlockingDelay() { throw new UnsupportedOperationException("shieldBlockingDelay"); }

    default void setShieldBlockingDelay(int ticks) { throw new UnsupportedOperationException("setShieldBlockingDelay"); }
}
