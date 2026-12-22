package org.domi.furnace.api.entity;

/**
 * 바닐라·Paper 엔티티 값(Paper Entity API 의 바닥·물·틱·얼음·불·모습·저장). 몹은 {@link EntityState}(소유 region 스레드), 플레이어는 핸들
 * {@link Player} 가 곧바로 준다(최근 값 — 블록을 읽는 비·거품 기둥만 플레이어를 가진 region 스레드에서).
 */
public interface EntityValues {

    /** 투명 비트(상태 효과·플러그인 고정 값). */
    /** Paper playEffect: level.broadcastEntityEvent(entity, event) — 보는 플레이어(플레이어면 본인도)에게 엔티티 이벤트 번호를 보낸다. */
    default void playEntityEvent(byte event) { throw new UnsupportedOperationException("playEntityEvent"); }

    default boolean isInvisible() { throw new UnsupportedOperationException("isInvisible"); }


    /** 바닥에 닿아 있는가(바닐라 Entity.onGround). */
    default boolean onGround() { throw new UnsupportedOperationException("onGround"); }

    /** 물에 닿아 있는가(바닐라 isInWater = wasTouchingWater). */
    default boolean inWater() { throw new UnsupportedOperationException("inWater"); }

    /** 비를 맞는가(바닐라 isInRain). */
    default boolean inRain() { throw new UnsupportedOperationException("inRain"); }

    /** 거품 기둥 안인가(바닐라 isInBubbleColumn). */
    default boolean inBubbleColumn() { throw new UnsupportedOperationException("inBubbleColumn"); }

    /** 용암에 닿아 있는가(바닐라 isInLava). */
    default boolean inLava() { throw new UnsupportedOperationException("inLava"); }

    /** 눈이 물속인가(바닐라 isUnderWater). */
    default boolean underWater() { throw new UnsupportedOperationException("underWater"); }

    /** 가루눈 안이거나 지난 틱에 안이었는가(Paper isInPowderedSnow = isInPowderSnow || wasInPowderSnow). */
    default boolean inPowderSnow() { throw new UnsupportedOperationException("inPowderSnow"); }

    /** 산 틱 수(바닐라 tickCount). */
    default int ticksLived() { throw new UnsupportedOperationException("ticksLived"); }

    /** tickCount 를 그대로 넣는다. */
    default void setTicksLived(int ticks) { throw new UnsupportedOperationException("setTicksLived"); }

    /** 떨어진 거리(바닐라 fallDistance). */
    default float fallDistance() { throw new UnsupportedOperationException("fallDistance"); }

    default void setFallDistance(float distance) { throw new UnsupportedOperationException("setFallDistance"); }

    /** 차원문 대기 틱(바닐라 portalCooldown). */
    default int portalCooldown() { throw new UnsupportedOperationException("portalCooldown"); }

    default void setPortalCooldown(int ticks) { throw new UnsupportedOperationException("setPortalCooldown"); }

    /** 언 틱(바닐라 getTicksFrozen). */
    default int ticksFrozen() { throw new UnsupportedOperationException("ticksFrozen"); }

    /** 바닐라 setTicksFrozen. */
    default void setTicksFrozen(int ticks) { throw new UnsupportedOperationException("setTicksFrozen"); }

    /** Paper Entity#getOrigin: 처음 월드에 들어간 자리 {x, y, z}(아직 안 들어갔거나 모르면 null, 플레이어는 늘 null). */
    default double[] spawnOrigin() { return null; }

    /** Paper Entity#getEntitySpawnReason: CraftBukkit SpawnReason 이름. */
    default String entitySpawnReason() { return null; }

    /** origin 의 차원 키(null 이면 지금 있는 차원). */
    default java.util.UUID spawnOriginWorld() { return null; }

    /** 언 틱이 스스로 바뀌지 않게 잠갔는가(Paper Entity.freezeLocked, NBT Paper.FreezeLock). */
    default boolean freezeLocked() { throw new UnsupportedOperationException("freezeLocked"); }

    default void setFreezeLocked(boolean locked) { throw new UnsupportedOperationException("setFreezeLocked"); }

    /** 불이 꺼진 뒤 다시 붙지 않는 틱(바닐라 getFireImmuneTicks — 엔티티 1, 플레이어 20). */
    default int fireImmuneTicks() { throw new UnsupportedOperationException("fireImmuneTicks"); }

    /** 불 없이 불붙은 모습(바닐라 hasVisualFire). */
    default boolean visualFire() { throw new UnsupportedOperationException("visualFire"); }

    /** Paper setVisualFire: 필드만 바꾼다(불 깃발은 다음 틱 불 계산 때). */
    default void setVisualFire(boolean fire) { throw new UnsupportedOperationException("setVisualFire"); }

    /** Paper setInvisible: 투명 비트를 정하고 고정한다(persistentInvisibility, NBT Bukkit.invisible — 상태 효과가 다시 바꾸지 않는다). */
    default void setInvisible(boolean invisible) { throw new UnsupportedOperationException("setInvisible"); }

    /** 청크와 함께 저장되는가(Paper Entity.persist, NBT Bukkit.persist). */
    default boolean persistent() { throw new UnsupportedOperationException("persistent"); }

    default void setPersistent(boolean persistent) { throw new UnsupportedOperationException("setPersistent"); }

    /** 충돌 상자 너비·높이(바닐라 getBbWidth·getBbHeight). */
    default float bbWidth() { throw new UnsupportedOperationException("bbWidth"); }

    default float bbHeight() { throw new UnsupportedOperationException("bbHeight"); }

    /** Paper setRotation 몸통: 몸·지난 방향·머리 방향을 함께(값은 부르는 쪽이 정규화). */
    default void setRotation(float yaw, float pitch) { throw new UnsupportedOperationException("setRotation"); }

    /** 바닐라 getMotionDirection(수평 방향, {@link org.domi.furnace.api.world.Direction} 순서 번호). */
    default int motionDirection() { throw new UnsupportedOperationException("motionDirection"); }

    /** 바닐라 setShiftKeyDown. */
    default void setSneaking(boolean sneaking) { throw new UnsupportedOperationException("setSneaking"); }

    /** 피스톤이 무시하는가(바닐라 getPistonPushReaction == IGNORE — 구름·표시·상호작용·마커 등). */
    default boolean ignoresPistonPush() { throw new UnsupportedOperationException("ignoresPistonPush"); }

    /** 바닐라 isShiftKeyDown. */
    default boolean sneaking() { throw new UnsupportedOperationException("sneaking"); }

    // ---- 겹침·소리·이름

    /** 발을 그 자리에 두면 지금 몸 크기로 블록·단단한 엔티티·월드 보더에 걸리는가(바닐라 !noCollision). 그 자리의 청크는 부르는 region 의 것이어야 한다. */
    default boolean collidesAt(double x, double y, double z) { throw new UnsupportedOperationException("collidesAt"); }

    /** 이 엔티티가 이 상자를 차지한다면 걸리는가(바닐라 !noCollision). */
    default boolean collidesIn(org.domi.furnace.api.world.Aabb box) { throw new UnsupportedOperationException("collidesIn"); }

    /** 헤엄칠 때 나는 소리의 키(바닐라 getSwimSound). 스켈레톤 말은 지금 땅을 딛고 있는지에 따라 다르다. */
    default String swimSound() { throw new UnsupportedOperationException("swimSound"); }

    /** 물에 천천히 들어갈 때 나는 소리의 키(바닐라 getSwimSplashSound). */
    default String swimSplashSound() { throw new UnsupportedOperationException("swimSplashSound"); }

    /** 물에 빠르게 들어갈 때 나는 소리의 키(바닐라 getSwimHighSpeedSplashSound). */
    default String swimHighSpeedSplashSound() { throw new UnsupportedOperationException("swimHighSpeedSplashSound"); }

    /** 팀 접두사·접미사·색을 입힌 이름(바닐라 getDisplayName — 마우스를 올리면 엔티티 정보가 뜬다). 메인 점수판의 팀을 쓴다. */
    default org.domi.furnace.api.text.Text teamDisplayName() { throw new UnsupportedOperationException("teamDisplayName"); }

    /**
     * 이 아이템·화살·경험치 구슬이 taker 에게 빨려 들어가는 모습을 보는 플레이어에게 보낸다(바닐라 LivingEntity.take). 모습뿐이고 이 엔티티는
     * 그대로 남는다. 그 밖의 엔티티면 아무 일도 없다.
     *
     * @param takerId 줍는 쪽의 엔티티 번호
     */
    default void playTakenBy(int takerId, int amount) { throw new UnsupportedOperationException("playTakenBy"); }
}
