package org.domi.furnace.api.entity;

/**
 * 바닐라·Paper 생물 값(Paper LivingEntity API 의 공기·무적 시간·마지막 피해·처치자·활공·수영·잠·오르기·점프·줍기·숨·방패 지연).
 * 몹은 {@link LivingEntityState}(소유 region 스레드), 플레이어는 핸들 {@link Player} 가 곧바로 준다.
 */
public interface LivingValues extends EntityValues {

    /** 남은 공기(바닐라 getAirSupply). */
    default int air() { throw new UnsupportedOperationException("air"); }

    default void setAir(int ticks) { throw new UnsupportedOperationException("setAir"); }

    /** 바닐라 LivingEntity.knockback(세기, 때린 쪽 x, z 방향): 넉백 저항을 적용해 밀친다. */
    default void knockback(double strength, double x, double z) { throw new UnsupportedOperationException("knockback"); }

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

    /** Paper Frictional.frictionState(adventure TriState 순서: 0 NOT_SET, 1 FALSE, 2 TRUE). */
    default int frictionState() { throw new UnsupportedOperationException("frictionState"); }

    default void setFrictionState(int state) { throw new UnsupportedOperationException("setFrictionState"); }

    /** 방패를 든 뒤 막기 시작까지 틱(Paper shieldBlockingDelay, 기본 5). */
    default int shieldBlockingDelay() { throw new UnsupportedOperationException("shieldBlockingDelay"); }

    default void setShieldBlockingDelay(int ticks) { throw new UnsupportedOperationException("setShieldBlockingDelay"); }

    /** 몸에 박힌 화살 수(바닐라 getArrowCount, 엔티티 데이터 12). */
    default int arrowCount() { throw new UnsupportedOperationException("arrowCount"); }

    /** 바닐라 setArrowCount(이벤트 없이 값만 바꾼다. 이벤트를 거치려면 changeArrowCount). */
    default void setArrowCount(int count) { throw new UnsupportedOperationException("setArrowCount"); }

    /** ArrowBodyCountChangeEvent 를 먼저 알리고, 취소되지 않으면 그 이벤트의 새 수로 바꾼다. */
    default void changeArrowCount(int count) { throw new UnsupportedOperationException("changeArrowCount"); }

    /** 다음 화살이 빠질 때까지 남은 틱(바닐라 removeArrowTime). */
    default int removeArrowTime() { throw new UnsupportedOperationException("removeArrowTime"); }

    default void setRemoveArrowTime(int ticks) { throw new UnsupportedOperationException("setRemoveArrowTime"); }

    /** 몸에 박힌 벌침 수(바닐라 getStingerCount, 엔티티 데이터 13). */
    default int stingerCount() { throw new UnsupportedOperationException("stingerCount"); }

    default void setStingerCount(int count) { throw new UnsupportedOperationException("setStingerCount"); }

    /** 다음 벌침이 빠질 때까지 남은 틱(바닐라 removeStingerTime). */
    default int removeStingerTime() { throw new UnsupportedOperationException("removeStingerTime"); }

    default void setRemoveStingerTime(int ticks) { throw new UnsupportedOperationException("setRemoveStingerTime"); }

    /** 아무 행동 없이 지난 틱(바닐라 noActionTime, 몹 사라짐 판정에 쓴다). */
    default int noActionTime() { throw new UnsupportedOperationException("noActionTime"); }

    default void setNoActionTime(int ticks) { throw new UnsupportedOperationException("setNoActionTime"); }

    /** 몸 방향(바닐라 yBodyRot, getVisualRotationYInDegrees). */
    default float bodyYaw() { throw new UnsupportedOperationException("bodyYaw"); }

    default void setBodyYaw(float yaw) { throw new UnsupportedOperationException("setBodyYaw"); }

    /** 이동 입력(바닐라 zza 앞·xxa 옆·yya 위). */
    default float forwardsMovement() { throw new UnsupportedOperationException("forwardsMovement"); }

    default float sidewaysMovement() { throw new UnsupportedOperationException("sidewaysMovement"); }

    default float upwardsMovement() { throw new UnsupportedOperationException("upwardsMovement"); }

    /** 급류 회전 공격 중인가(생물 깃발 4, 바닐라 isAutoSpinAttack). */
    default boolean riptiding() { throw new UnsupportedOperationException("riptiding"); }

    /** 생물 깃발 4 를 켜고 끈다(바닐라 setLivingEntityFlag(4, on)). */
    default void setRiptiding(boolean riptiding) { throw new UnsupportedOperationException("setRiptiding"); }

    /** 쓰는 중인 손(-1 없음, 0 주 손, 1 보조 손). */
    default int usingHand() { throw new UnsupportedOperationException("usingHand"); }

    /** 쓰는 아이템의 남은 틱(바닐라 useItemRemaining). */
    default int useItemRemaining() { throw new UnsupportedOperationException("useItemRemaining"); }

    default void setUseItemRemaining(int ticks) { throw new UnsupportedOperationException("setUseItemRemaining"); }

    /** 쓰는 아이템의 사용 시간(바닐라 ItemStack.getUseDuration). 쓰는 중이 아니면 0. */
    default int useItemDuration() { throw new UnsupportedOperationException("useItemDuration"); }

    /** 바닐라 startUsingItem(손): 손이 비었거나 이미 쓰는 중이면 아무 일도 없다. */
    default void startUsingItem(int hand) { throw new UnsupportedOperationException("startUsingItem"); }

    /** 바닐라 stopUsingItem. */
    default void stopUsingItem() { throw new UnsupportedOperationException("stopUsingItem"); }

    /** 바닐라 completeUsingItem(몹만). */
    default void completeUsingItem() { throw new UnsupportedOperationException("completeUsingItem"); }

    /**
     * 바닐라 hurt(source, amount): type 은 피해 종류 경로(generic·player_attack·mob_attack 등), attacker 는 원인 엔티티(없으면 null — 못 찾으면 원인 없이).
     * 피해 이벤트·무적 시간·방어·흡수는 보통 피해와 같다. 플레이어는 소유 스레드가 아니면 그 스레드로 넘긴다.
     */
    default void hurt(String type, float amount, java.util.UUID attacker) { throw new UnsupportedOperationException("hurt"); }

    /**
     * Paper damage(amount, DamageSource): 원인 엔티티(causing)·직접 엔티티(direct)·명시 위치(position, x y z 또는 null)를 따로 받는 피해
     * (바닐라 DamageSource 와 /damage 와 같은 경로). 엔티티를 못 찾으면 그 자리는 없는 것으로 본다.
     */
    default void hurtSource(String type, float amount, java.util.UUID causing, java.util.UUID direct, double[] position) { throw new UnsupportedOperationException("hurtSource"); }

    /** Paper heal(amount, reason): 살아 있으면 EntityRegainHealthEvent 를 내고, 취소 아니면 지금 체력 + 양(최대 체력으로 자름). */
    default void heal(float amount, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason reason) { throw new UnsupportedOperationException("heal"); }

    /** 흡수량(바닐라 getAbsorptionAmount). */
    default float absorption() { throw new UnsupportedOperationException("absorption"); }

    /** 바닐라 setAbsorptionAmount: NaN 이면 0, 0 ~ 최대 흡수(generic.max_absorption) 로 자른다. */
    default void setAbsorption(float amount) { throw new UnsupportedOperationException("setAbsorption"); }

    /** 바닐라 ItemStack.hurtAndBreak(칸): 칸 이름은 mainhand·offhand·feet·legs·chest·head·body. */
    default void damageEquipment(String slot, int amount) { throw new UnsupportedOperationException("damageEquipment"); }

    /** 칸에 없는 아이템의 내구를 깎은 결과(내구성 인챈트·플러그인 이벤트 포함). */
    default org.domi.furnace.api.item.ItemStack damageItemStack(org.domi.furnace.api.item.ItemStack stack, int amount) { throw new UnsupportedOperationException("damageItemStack"); }

    /** 바닐라 swing(손, true): 휘두르고 보는 플레이어(플레이어면 본인도)에게 animate. */
    default void swing(boolean offHand) { throw new UnsupportedOperationException("swing"); }

    /** Paper playHurtAnimation: 맞는 흔들림 패킷(방향 yaw + 90)을 보는 플레이어와 본인에게. */
    default void playHurtAnimation(float yaw) { throw new UnsupportedOperationException("playHurtAnimation"); }

    /** Paper attack(Entity): 플레이어는 근접 공격(Player.attack), 몹은 doHurtTarget, 그 밖은 아무 일도 없다. 같은 월드에서 못 찾으면 아무 일도 없다. */
    default void attack(java.util.UUID target) { throw new UnsupportedOperationException("attack"); }

    /**
     * 밀림 예외 목록(Paper getCollidableExemptions)의 사본. 저장되지 않는다. 둘 중 한쪽 목록에 상대가 있으면 서로 밀지 않는다.
     * {@code isCollidable} 이 꺼진 엔티티는 목록과 상관없이 밀리지 않는다.
     */
    default java.util.Set<java.util.UUID> collisionExemptions() { throw new UnsupportedOperationException("collisionExemptions"); }

    /** 밀림 예외 목록에 other 를 넣거나(true) 뺀다(false). 다음 틱부터 듣는다. 목록이 바뀌었으면 true. */
    default boolean setCollisionExempt(java.util.UUID other, boolean exempt) { throw new UnsupportedOperationException("setCollisionExempt"); }

    /** 마지막으로 맞은 방향(도, 바닐라 getHurtDir). 플레이어만 값이 있고 그 밖은 0. */
    default float hurtDirection() { return 0.0F; }
}
