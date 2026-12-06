// AI 가 있는 몹의 지금 상태 손잡이(바닐라 Mob·AgeableMob 필드 + Paper aware·ageLocked). 같은 소유 스레드 규칙을 따른다.
package org.domi.furnace.api.entity;

public interface MobState extends LivingEntityState {

    /** Paper Mob.aware: 거짓이면 AI 를 건너뛴다. */
    default boolean aware() { throw new UnsupportedOperationException("aware"); }

    default void setAware(boolean aware) { throw new UnsupportedOperationException("setAware"); }

    /** 바닐라 Mob 깃발 4(공격 자세). */
    default boolean aggressive() { throw new UnsupportedOperationException("aggressive"); }

    default void setAggressive(boolean aggressive) { throw new UnsupportedOperationException("setAggressive"); }

    /** 바닐라 Mob 깃발 2(왼손잡이). */
    default boolean leftHanded() { throw new UnsupportedOperationException("leftHanded"); }

    default void setLeftHanded(boolean leftHanded) { throw new UnsupportedOperationException("setLeftHanded"); }

    /** 바닐라 Mob.isSunBurnTick(몹 난수를 쓴다 — Paper isInDaylight). */
    default boolean sunBurnTick() { throw new UnsupportedOperationException("sunBurnTick"); }

    /** 바닐라 getHeadRotSpeed·getMaxHeadXRot(종류별). */
    default int headRotSpeed() { throw new UnsupportedOperationException("headRotSpeed"); }

    default int maxHeadXRot() { throw new UnsupportedOperationException("maxHeadXRot"); }

    /** 바닐라 LookControl.setLookAt(x, y, z, yMax, xMax). */
    default void lookAt(double x, double y, double z, float yawSpeed, float pitchSpeed) { throw new UnsupportedOperationException("lookAt"); }

    /** 바닐라 LookControl.setLookAt(entity, yMax, xMax) — 같은 월드의 엔티티(살아 있는 것은 눈 높이, 아니면 몸 가운데). 없으면 false. */
    default boolean lookAtEntity(java.util.UUID entity, float yawSpeed, float pitchSpeed) { throw new UnsupportedOperationException("lookAtEntity"); }

    /** 바닐라 getExperienceReward(죽인 자 없음 — 장비 덤은 몹 난수). */
    default int experienceReward() { throw new UnsupportedOperationException("experienceReward"); }

    /** 바닐라 AgeableMob 인가(아래 나이 메서드는 이때만). */
    default boolean ageable() { throw new UnsupportedOperationException("ageable"); }

    /** 바닐라 AgeableMob.getAge(음수 = 아기). 나이 없는 몹이면 IllegalStateException. */
    default int age() { throw new UnsupportedOperationException("age"); }

    /** 바닐라 AgeableMob.setAge(아기 ↔ 어른이 바뀌면 크기·데이터 갱신). */
    default void setAge(int age) { throw new UnsupportedOperationException("setAge"); }

    /** Paper AgeableMob.ageLocked. */
    default boolean ageLocked() { throw new UnsupportedOperationException("ageLocked"); }

    default void setAgeLocked(boolean locked) { throw new UnsupportedOperationException("setAgeLocked"); }

    /** 바닐라 Animal.inLove(사랑 모드 남은 틱). 동물이 아니면 IllegalStateException. */
    default int loveTicks() { throw new UnsupportedOperationException("loveTicks"); }

    default void setLoveTicks(int ticks) { throw new UnsupportedOperationException("setLoveTicks"); }

    /** 바닐라 Animal.loveCause(사랑 모드를 건 플레이어 UUID, 없으면 null). */
    default java.util.UUID loveCause() { throw new UnsupportedOperationException("loveCause"); }

    default void setLoveCause(java.util.UUID player) { throw new UnsupportedOperationException("setLoveCause"); }

    /** 바닐라 Animal.isFood(번식 먹이인가). */
    default boolean breedItem(org.domi.furnace.api.item.ItemStack stack) { throw new UnsupportedOperationException("breedItem"); }

    /** 주인 UUID(길들이는 동물·말 무리, 없으면 null). 그 밖이면 IllegalStateException. */
    default java.util.UUID ownerUuid() { throw new UnsupportedOperationException("ownerUuid"); }

    default void setOwnerUuid(java.util.UUID owner) { throw new UnsupportedOperationException("setOwnerUuid"); }

    /** 길들임 깃발을 바꾼다(길들이는 동물은 바닐라 setTame(값, false) — 체력·속성 부수효과 없이, 말 무리는 setTamed). */
    default void setTamed(boolean tamed) { throw new UnsupportedOperationException("setTamed"); }

    /** 바닐라 isBaby(나이 없는 몹은 좀비·조글린·피글린의 아기 깃발). */
    default boolean baby() { throw new UnsupportedOperationException("baby"); }

    /** 바닐라 Mob.setBaby(좀비·조글린·피글린의 깃발, 나이 있는 몹은 나이 -24000/0, 나머지는 아무 일도 없음). */
    default void setBaby(boolean baby) { throw new UnsupportedOperationException("setBaby"); }

    // 크리퍼(그 밖의 몹이면 IllegalStateException)

    /** 충전됐는가. */
    default boolean creeperPowered() { throw new UnsupportedOperationException("creeperPowered"); }

    /** 충전을 바꾼다: 구조물 생성 중이 아니면 CreeperPowerEvent(SET_ON·SET_OFF)를 내고 취소면 그대로(Paper CraftCreeper.setPowered). */
    default void setCreeperPowered(boolean powered) { throw new UnsupportedOperationException("setCreeperPowered"); }

    /** 도화선 길이(바닐라 maxSwell, 기본 30틱). */
    default int creeperMaxFuse() { throw new UnsupportedOperationException("creeperMaxFuse"); }

    default void setCreeperMaxFuse(int ticks) { throw new UnsupportedOperationException("setCreeperMaxFuse"); }

    /** 지금까지 탄 도화선(바닐라 swell). */
    default int creeperFuse() { throw new UnsupportedOperationException("creeperFuse"); }

    default void setCreeperFuse(int ticks) { throw new UnsupportedOperationException("setCreeperFuse"); }

    /** 폭발 세기(충전이면 두 배로 터진다, 기본 3). */
    default int creeperExplosionRadius() { throw new UnsupportedOperationException("creeperExplosionRadius"); }

    default void setCreeperExplosionRadius(int radius) { throw new UnsupportedOperationException("setCreeperExplosionRadius"); }

    /** 바로 터뜨린다(바닐라 explodeCreeper — ExplosionPrimeEvent 를 낸다). */
    default void creeperExplode() { throw new UnsupportedOperationException("creeperExplode"); }

    /** 점화한다(igniter 가 null 이 아니면 그 엔티티를 점화한 쪽으로 남긴다 — Paper entityIgniter). */
    default void creeperIgnite(java.util.UUID igniter) { throw new UnsupportedOperationException("creeperIgnite"); }

    /** 점화한 엔티티 UUID(없으면 null). */
    default java.util.UUID creeperIgniter() { throw new UnsupportedOperationException("creeperIgniter"); }

    default boolean creeperIgnited() { throw new UnsupportedOperationException("creeperIgnited"); }

    /** 점화 상태를 바꾼다(바뀔 때 CreeperIgniteEvent). */
    default void setCreeperIgnited(boolean ignited) { throw new UnsupportedOperationException("setCreeperIgnited"); }
}
