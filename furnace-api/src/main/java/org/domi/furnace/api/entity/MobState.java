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

    /** 바닐라 isBaby(나이 없는 몹은 좀비·조글린·피글린의 아기 깃발). */
    default boolean baby() { throw new UnsupportedOperationException("baby"); }

    /** 바닐라 Mob.setBaby(좀비·조글린·피글린의 깃발, 나이 있는 몹은 나이 -24000/0, 나머지는 아무 일도 없음). */
    default void setBaby(boolean baby) { throw new UnsupportedOperationException("setBaby"); }
}
