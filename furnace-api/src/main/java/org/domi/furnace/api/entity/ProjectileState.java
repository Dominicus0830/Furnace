// 투사체(화살·눈덩이·불덩이·낚시찌·셜커 탄환·바람 돌격 등)의 지금 상태 손잡이. 같은 소유 스레드 규칙을 따른다.
package org.domi.furnace.api.entity;

public interface ProjectileState extends EntityState {

    /**
     * 이 투사체가 그 엔티티를 맞출 수 있는가(Paper Projectile#canHitEntity — 종류마다 바닐라 규칙: 관통한 엔티티 제외, 물리 없는 대상 제외,
     * 낚시찌는 아이템도, 바람 돌격은 바람 돌격·엔드 수정 제외, 소유자가 숨긴 플레이어 제외). 대상은 이 투사체와 같은 region 에 있어야 한다.
     */
    boolean canHitEntity(Entity target);

    /** 위더 해골이 파란(위험) 해골인가(Paper CraftWitherSkull#isCharged → isDangerous). 위더 해골만 지원한다. */
    default boolean witherSkullCharged() { throw new UnsupportedOperationException("witherSkullCharged"); }

    default void setWitherSkullCharged(boolean value) { throw new UnsupportedOperationException("setWitherSkullCharged"); }

    /** 분광 화살이 거는 발광 틱(Paper CraftSpectralArrow#getGlowingTicks → duration). 분광 화살만 지원한다. */
    default int spectralArrowGlowingTicks() { throw new UnsupportedOperationException("spectralArrowGlowingTicks"); }

    default void setSpectralArrowGlowingTicks(int value) { throw new UnsupportedOperationException("setSpectralArrowGlowingTicks"); }

    // ---- 화살 공통(Paper CraftAbstractArrow) — 화살·분광 화살·삼지창만 지원한다.

    default boolean arrowCritical() { throw new UnsupportedOperationException("arrowCritical"); }

    default void setArrowCritical(boolean value) { throw new UnsupportedOperationException("setArrowCritical"); }

    default int arrowPierceLevel() { throw new UnsupportedOperationException("arrowPierceLevel"); }

    default void setArrowPierceLevel(int value) { throw new UnsupportedOperationException("setArrowPierceLevel"); }

    default double arrowBaseDamage() { throw new UnsupportedOperationException("arrowBaseDamage"); }

    default void setArrowBaseDamage(double value) { throw new UnsupportedOperationException("setArrowBaseDamage"); }

    /** 박혀 있는가(바닐라 inGround). */
    default boolean arrowInBlock() { throw new UnsupportedOperationException("arrowInBlock"); }

    /** 사라짐 시계(바닐라 life). */
    default int arrowLife() { throw new UnsupportedOperationException("arrowLife"); }

    default void setArrowLife(int value) { throw new UnsupportedOperationException("setArrowLife"); }

    /** 줍기 규칙 순번(0 DISALLOWED, 1 ALLOWED, 2 CREATIVE_ONLY — 바닐라 Pickup 순서). */
    default int arrowPickup() { throw new UnsupportedOperationException("arrowPickup"); }

    default void setArrowPickup(int ordinal) { throw new UnsupportedOperationException("setArrowPickup"); }

    /** 맞을 때 나는 소리 이름(네임스페이스 없는 키, 예 entity.arrow.hit). */
    default String arrowHitSound() { throw new UnsupportedOperationException("arrowHitSound"); }

    default void setArrowHitSound(String key) { throw new UnsupportedOperationException("setArrowHitSound"); }

    /** 줍는 아이템(바닐라 pickupItemStack). 비었으면 그 화살의 기본 아이템. */
    default org.domi.furnace.api.item.ItemStack arrowPickupItem() { throw new UnsupportedOperationException("arrowPickupItem"); }

    default void setArrowPickupItem(org.domi.furnace.api.item.ItemStack stack) { throw new UnsupportedOperationException("setArrowPickupItem"); }

    /** 쏜 무기. 없으면 null. */
    default org.domi.furnace.api.item.ItemStack arrowWeapon() { throw new UnsupportedOperationException("arrowWeapon"); }

    default void setArrowWeapon(org.domi.furnace.api.item.ItemStack stack) { throw new UnsupportedOperationException("setArrowWeapon"); }

    default boolean arrowShotFromCrossbow() { throw new UnsupportedOperationException("arrowShotFromCrossbow"); }

    // ---- 물약 화살(Paper CraftArrow)

    default java.util.List<MobEffect> arrowCustomEffects() { throw new UnsupportedOperationException("arrowCustomEffects"); }

    default void setArrowCustomEffects(java.util.List<MobEffect> effects) { throw new UnsupportedOperationException("setArrowCustomEffects"); }

    /** 기본 물약 키(minecraft:…). 없으면 null. */
    default String arrowBasePotion() { throw new UnsupportedOperationException("arrowBasePotion"); }

    default void setArrowBasePotion(String potion) { throw new UnsupportedOperationException("setArrowBasePotion"); }

    /** 사용자 지정 색(RGB). 없으면 null. */
    default Integer arrowCustomColor() { throw new UnsupportedOperationException("arrowCustomColor"); }

    default void setArrowCustomColor(Integer rgb) { throw new UnsupportedOperationException("setArrowCustomColor"); }

    /** 화살 색 칸(-1 이면 색 없음). */
    default int arrowColor() { throw new UnsupportedOperationException("arrowColor"); }

    // ---- 삼지창(Paper CraftTrident)

    default int tridentLoyalty() { throw new UnsupportedOperationException("tridentLoyalty"); }

    default void setTridentLoyalty(int value) { throw new UnsupportedOperationException("setTridentLoyalty"); }

    default boolean tridentFoil() { throw new UnsupportedOperationException("tridentFoil"); }

    default void setTridentFoil(boolean value) { throw new UnsupportedOperationException("setTridentFoil"); }

    default boolean tridentDealtDamage() { throw new UnsupportedOperationException("tridentDealtDamage"); }

    default void setTridentDealtDamage(boolean value) { throw new UnsupportedOperationException("setTridentDealtDamage"); }
}
