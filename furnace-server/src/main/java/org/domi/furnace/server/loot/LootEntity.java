// 전리품 조건이 보는 엔티티(서버 엔티티 모델과 분리). 아직 없는 정보는 바닐라 기본 상태로 답한다.
package org.domi.furnace.server.loot;

public interface LootEntity {

    /** 엔티티 종류 id(minecraft:zombie …). */
    String type();

    default boolean isPlayer() { return type().equals("minecraft:player"); }

    default boolean isOnFire() { return false; }

    default boolean isCrouching() { return false; }

    default boolean isSprinting() { return false; }

    default boolean isSwimming() { return false; }

    default boolean isBaby() { return false; }

    /** LivingEntity 인가 — 효과·장비·아기 조건은 살아 있는 것에만 묻는다. */
    default boolean isLiving() { return true; }

    /** 장비 칸(mainhand·offhand·head·chest·legs·feet). 비었으면 빈 스택. */
    default LootStack equipment(String slot) { return LootStack.empty(); }

    default double[] position() { return null; }

    /**
     * 종류별 속성(type_specific: slime size, fishing_hook in_open_water, frog variant 등). 없으면 null.
     * 플레이어는 "stat:&lt;종류&gt;|&lt;값&gt;"(통계 현재 값, Integer, 없으면 0)와 "looking_at"(시선 끝의 엔티티 LootEntity —
     * 눈에서 시선 방향 100칸 안에서 처음 맞는 것이고 hasLineOfSight 까지 통과한 것만, 아니면 null)도 답한다.
     */
    default Object typeSpecific(String key) { return null; }

    default float luck() { return 0.0f; }

    /** 걸린 상태 효과(효과 id → 상태). 없으면 빈 맵. */
    default java.util.Map<String, Effect> effects() { return java.util.Map.of(); }

    /** 상태 효과 한 개의 값(EntityEffectPredicate.MobEffectInstancePredicate 가 보는 것). */
    record Effect(int amplifier, int duration, boolean ambient, boolean visible) {}

    /** 저장 NBT(NbtPredicate.getEntityTagToCompare — saveWithoutId + 플레이어는 SelectedItem). 모르면 null. */
    default org.domi.furnace.server.net.io.nbt.NbtCompound nbt() { return null; }

    default LootEntity vehicle() { return null; }

    default java.util.List<LootEntity> passengers() { return java.util.List.of(); }

    /** Mob.getTarget(). 몹이 아니거나 없으면 null. */
    default LootEntity targetedEntity() { return null; }

    /** 서 있는 칸 중심 위치(Vec3.atCenterOf(getOnPos)). */
    default double[] steppingOnPos() { return null; }

    /** 팀 이름. 없으면 null. */
    default String team() { return null; }

    /** 플레이어의 게임 프로필(머리 아이템 SkullOwner 가 될 값: name, id(int[4]), properties). 플레이어가 아니면 null. */
    default java.util.Map<String, Object> gameProfile() { return null; }

    /** 이 보기가 읽는 서버 엔티티(글 안의 선택자를 그 엔티티의 명령 소스로 풀 때 — set_name·set_lore 의 "entity"). 떠 둔 값이면 null. */
    default Object source() { return null; }

    /** 커스텀 이름이 있을 때의 표시 이름(copy_name). 없으면 null. */
    default org.domi.furnace.api.text.Text customDisplayName() { return null; }
}
