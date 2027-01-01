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

    /** 줍는 아이템이 아직 expect 이면 next 로 바꾸고 true(Paper getItemStack 거울이 되쓰는 길). 그새 바뀌었으면 false. */
    default boolean replaceArrowPickupItem(org.domi.furnace.api.item.ItemStack expect, org.domi.furnace.api.item.ItemStack next) { throw new UnsupportedOperationException("replaceArrowPickupItem"); }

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

    /** Paper CraftAbstractWindCharge.explode: 지금 자리에서 터뜨리고 EXPLODE 로 지운다. */
    default void windChargeExplode() { throw new UnsupportedOperationException("windChargeExplode"); }

    // ---- 불덩이(Paper CraftFireball·CraftSizedFireball)

    /** 방향 벡터와 속도(=벡터 길이)로 이동 벡터를 정하고 속도를 바로 보낸다(Paper setAcceleration → assignDirectionalMovement + update). */
    default void fireballAssignMovement(double x, double y, double z, double speed) { throw new UnsupportedOperationException("fireballAssignMovement"); }

    /** 크기 있는 불덩이(불 구슬·큰 불덩이)가 보이는 아이템. 비었으면 EMPTY. */
    default org.domi.furnace.api.item.ItemStack fireballDisplayItem() { throw new UnsupportedOperationException("fireballDisplayItem"); }

    default void setFireballDisplayItem(org.domi.furnace.api.item.ItemStack stack) { throw new UnsupportedOperationException("setFireballDisplayItem"); }

    // ---- 셜커 탄환(Paper CraftShulkerBullet)

    /** 지금 움직이는 방향(Direction 번호 0 DOWN·1 UP·2 NORTH·3 SOUTH·4 WEST·5 EAST, 없으면 -1). */
    default int shulkerBulletDirection() { throw new UnsupportedOperationException("shulkerBulletDirection"); }

    default void setShulkerBulletDirection(int dir) { throw new UnsupportedOperationException("setShulkerBulletDirection"); }

    default int shulkerBulletFlightSteps() { throw new UnsupportedOperationException("shulkerBulletFlightSteps"); }

    default void setShulkerBulletFlightSteps(int steps) { throw new UnsupportedOperationException("setShulkerBulletFlightSteps"); }

    default double[] shulkerBulletTargetDelta() { throw new UnsupportedOperationException("shulkerBulletTargetDelta"); }

    default void setShulkerBulletTargetDelta(double x, double y, double z) { throw new UnsupportedOperationException("setShulkerBulletTargetDelta"); }

    default java.util.UUID shulkerBulletTarget() { throw new UnsupportedOperationException("shulkerBulletTarget"); }

    /** 목표를 UUID 로 정한다(같은 region 에서 못 찾으면 목표 없음). */
    default void setShulkerBulletTarget(java.util.UUID target) { throw new UnsupportedOperationException("setShulkerBulletTarget"); }

    // ---- 던지는 투사체 아이템·물약(Paper CraftThrowableProjectile·CraftThrownPotion)

    /** 던지는 투사체가 보이는 아이템(눈덩이·달걀·물약 …). */
    default org.domi.furnace.api.item.ItemStack throwableItem() { throw new UnsupportedOperationException("throwableItem"); }

    default void setThrowableItem(org.domi.furnace.api.item.ItemStack stack) { throw new UnsupportedOperationException("setThrowableItem"); }

    /** 물약 아이템이 가진 모든 효과(기본 물약 + 사용자 지정, 바닐라 getAllEffects). */
    default java.util.List<MobEffect> thrownPotionEffects() { throw new UnsupportedOperationException("thrownPotionEffects"); }

    /** 맞은 대상 없이 그 자리에서 터뜨린다(Paper ThrownPotion#splash). */
    default void thrownPotionSplash() { throw new UnsupportedOperationException("thrownPotionSplash"); }

    // ---- 투사체 주인·쏨 상태(Paper AbstractProjectile)

    /** 주인 UUID. 없으면 null. */
    default java.util.UUID projectileOwner() { throw new UnsupportedOperationException("projectileOwner"); }

    /** 주인을 바꾼다(null 이면 바닐라처럼 그대로 둔다). 같은 서버에서 못 찾는 UUID 도 그대로 둔다. */
    default void setProjectileOwner(java.util.UUID owner) { throw new UnsupportedOperationException("setProjectileOwner"); }

    /** 발사기가 쏜 투사체면 그 발사기 자리(Paper projectileSource). 아니면 null. 저장되지 않는다. */
    default org.domi.furnace.api.world.BlockPos projectileDispenser() { return null; }

    /** 쏜 발사기 자리를 정한다(null 이면 지운다). */
    default void setProjectileDispenser(org.domi.furnace.api.world.BlockPos pos) { throw new UnsupportedOperationException("setProjectileDispenser"); }

    /** 화살: 주인을 바꾸고 resetPickup 이면 줍기 규칙을 주인에 맞춰 되돌린다. */
    default void setArrowOwner(java.util.UUID owner, boolean resetPickup) { throw new UnsupportedOperationException("setArrowOwner"); }

    default boolean projectileLeftOwner() { throw new UnsupportedOperationException("projectileLeftOwner"); }

    default void setProjectileLeftOwner(boolean value) { throw new UnsupportedOperationException("setProjectileLeftOwner"); }

    default boolean projectileHasBeenShot() { throw new UnsupportedOperationException("projectileHasBeenShot"); }

    default void setProjectileHasBeenShot(boolean value) { throw new UnsupportedOperationException("setProjectileHasBeenShot"); }

    // ---- 폭죽 로켓(Paper CraftFirework) — 폭죽 로켓만 지원한다.

    /** 날아온 틱(바닐라 life). */
    default int fireworkLife() { throw new UnsupportedOperationException("fireworkLife"); }

    default void setFireworkLife(int value) { throw new UnsupportedOperationException("setFireworkLife"); }

    /** 터질 틱(바닐라 lifetime). */
    default int fireworkLifetime() { throw new UnsupportedOperationException("fireworkLifetime"); }

    default void setFireworkLifetime(int value) { throw new UnsupportedOperationException("setFireworkLifetime"); }

    /** 붙은 생물(플레이어면 겉날개 가속)의 UUID, 없으면 null. 플레이어와 다른 생물 모두 붙을 수 있다(Paper 와 같다). */
    default java.util.UUID fireworkAttachedTo() { throw new UnsupportedOperationException("fireworkAttachedTo"); }

    /** 그 생물에 붙인다(null 이면 뗀다). 접속한 플레이어나 로켓과 같은 region 의 생물이 아니면 거짓. */
    default boolean setFireworkAttachedTo(java.util.UUID living) { throw new UnsupportedOperationException("setFireworkAttachedTo"); }

    default boolean fireworkShotAtAngle() { throw new UnsupportedOperationException("fireworkShotAtAngle"); }

    default void setFireworkShotAtAngle(boolean value) { throw new UnsupportedOperationException("setFireworkShotAtAngle"); }

    /** 쏜 엔티티의 UUID(Paper spawningEntity), 없으면 null. */
    default java.util.UUID fireworkSpawningEntity() { throw new UnsupportedOperationException("fireworkSpawningEntity"); }

    default org.domi.furnace.api.item.ItemStack fireworkItem() { throw new UnsupportedOperationException("fireworkItem"); }

    /** null 이면 기본 폭죽 아이템(Paper setItem(null)). */
    default void setFireworkItem(org.domi.furnace.api.item.ItemStack stack) { throw new UnsupportedOperationException("setFireworkItem"); }

    // ---- 낚시찌(Paper FishHook) — 낚시찌가 아니면 IllegalStateException

    default int hookMinWaitTime() { throw new UnsupportedOperationException("hookMinWaitTime"); }
    default void setHookMinWaitTime(int v) { throw new UnsupportedOperationException("setHookMinWaitTime"); }
    default int hookMaxWaitTime() { throw new UnsupportedOperationException("hookMaxWaitTime"); }
    default void setHookMaxWaitTime(int v) { throw new UnsupportedOperationException("setHookMaxWaitTime"); }
    default int hookMinLureTime() { throw new UnsupportedOperationException("hookMinLureTime"); }
    default void setHookMinLureTime(int v) { throw new UnsupportedOperationException("setHookMinLureTime"); }
    default int hookMaxLureTime() { throw new UnsupportedOperationException("hookMaxLureTime"); }
    default void setHookMaxLureTime(int v) { throw new UnsupportedOperationException("setHookMaxLureTime"); }
    default float hookMinLureAngle() { throw new UnsupportedOperationException("hookMinLureAngle"); }
    default void setHookMinLureAngle(float v) { throw new UnsupportedOperationException("setHookMinLureAngle"); }
    default float hookMaxLureAngle() { throw new UnsupportedOperationException("hookMaxLureAngle"); }
    default void setHookMaxLureAngle(float v) { throw new UnsupportedOperationException("setHookMaxLureAngle"); }
    default boolean hookApplyLure() { throw new UnsupportedOperationException("hookApplyLure"); }
    default void setHookApplyLure(boolean v) { throw new UnsupportedOperationException("setHookApplyLure"); }
    default boolean hookRainInfluenced() { throw new UnsupportedOperationException("hookRainInfluenced"); }
    default void setHookRainInfluenced(boolean v) { throw new UnsupportedOperationException("setHookRainInfluenced"); }
    default boolean hookSkyInfluenced() { throw new UnsupportedOperationException("hookSkyInfluenced"); }
    default void setHookSkyInfluenced(boolean v) { throw new UnsupportedOperationException("setHookSkyInfluenced"); }

    /** 입질 확률(정하지 않았으면 비 오는 곳 1/300, 아니면 0.002). */
    default double hookBiteChance() { throw new UnsupportedOperationException("hookBiteChance"); }
    default void setHookBiteChance(double v) { throw new UnsupportedOperationException("setHookBiteChance"); }

    /** 미끼가 끌리기까지 남은 틱(Paper getWaitTime). */
    default int hookWaitTime() { throw new UnsupportedOperationException("hookWaitTime"); }
    default void setHookWaitTime(int ticks) { throw new UnsupportedOperationException("setHookWaitTime"); }

    /** 끌린 뒤 입질까지 남은 틱(Paper getTimeUntilBite). */
    default int hookTimeUntilBite() { throw new UnsupportedOperationException("hookTimeUntilBite"); }
    default void setHookTimeUntilBite(int ticks) { throw new UnsupportedOperationException("setHookTimeUntilBite"); }

    /** 0 UNHOOKED, 1 HOOKED_ENTITY, 2 BOBBING(Paper HookState 순서). */
    default int hookState() { throw new UnsupportedOperationException("hookState"); }

    default boolean hookInOpenWater() { throw new UnsupportedOperationException("hookInOpenWater"); }

    /** 걸린 엔티티·플레이어의 UUID, 없으면 null. */
    default java.util.UUID hookHookedEntity() { throw new UnsupportedOperationException("hookHookedEntity"); }

    /** 그 UUID 의 엔티티·플레이어를 건다(null 이면 뗀다). 같은 월드에서 못 찾으면 거짓. */
    default boolean setHookHookedEntity(java.util.UUID id) { throw new UnsupportedOperationException("setHookHookedEntity"); }

    default boolean hookPullHookedEntity() { throw new UnsupportedOperationException("hookPullHookedEntity"); }

    default void hookResetFishingState() { throw new UnsupportedOperationException("hookResetFishingState"); }

    /** 그 엔티티를 (x, y, z) 에서 맞힌 것처럼 처리한다: ProjectileHitEvent 를 부르고, 취소하지 않으면 종류마다의 적중 처리(Paper preOnHit). */
    default void hitEntity(Entity target, double x, double y, double z) { throw new UnsupportedOperationException("hitEntity"); }
}
