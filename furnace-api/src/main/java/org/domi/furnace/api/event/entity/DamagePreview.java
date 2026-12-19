// 서버가 생물 피해 이벤트(EntityDamageEvent)에 붙이는 "이벤트 시점 바닐라 단계 식". Bukkit 호환 계층이 DamageModifier 값과 식을 만드는 데 쓴다.
// 플러그인용이 아니다(단계를 읽고 바꾸려면 EntityDamageCalculateEvent 를 쓴다).
//
// 식은 모두 "부를 때"의 엔티티 상태(방어력·효과·장비·방패·흡수 체력)를 읽는다. 맞는 엔티티를 가진 스레드에서, 이벤트 처리 중에만 부른다.
// 값은 바닐라 float 식 그대로다(단계 순서: 얼음 → 투구 → 방패 → 방어력 → 저항 → 마법(보호 인챈트·엔티티 고유) → 흡수).
package org.domi.furnace.api.event.entity;

public interface DamagePreview {

    /** 단계 번호(Bukkit EntityDamageEvent.DamageModifier 순서). {@link EntityDamageEvent#setModifierOverride} 의 배열 칸이다. */
    int BASE = 0, FREEZING = 1, HARD_HAT = 2, BLOCKING = 3, ARMOR = 4, RESISTANCE = 5, MAGIC = 6, ABSORPTION = 7, COUNT = 8;

    /** 피해 종류가 minecraft:freeze 인가(이 피해에 얼음 단계가 붙는가). */
    boolean freezeType();

    /** 피해 종류가 #damages_helmet 인가(이 피해에 투구 단계가 붙는가). */
    boolean helmetType();

    /** 맞는 쪽이 플레이어인가(방패 단계가 붙는가). */
    boolean human();

    /** #is_freezing 피해이고 맞는 쪽이 #freeze_hurts_extra_types 인가(피해 5배). */
    boolean freezeExtra();

    /** 머리 칸이 비어 있지 않은가. */
    boolean wearsHelmet();

    /** 방패가 이 피해를 막는가(바닐라 isDamageSourceBlocked). */
    boolean blocked();

    /** 바닐라 getDamageAfterArmorAbsorb: 방어력·강인함(관통 포함) 뒤 값. bypasses_armor 면 그대로. 내구도는 깎지 않는다. */
    float afterArmor(float amount);

    /** 저항 효과가 이 피해에 적용되는가(효과가 있고 bypasses_effects·bypasses_resistance 가 아님). */
    boolean resistanceApplies();

    /** 저항 효과의 증폭(없으면 -1). */
    int resistanceAmplifier();

    /** 바닐라 getDamageAfterMagicAbsorb 의 저항 뒤 부분: bypasses_effects 면 그대로, 0 이하면 0, 보호 인챈트, 엔티티 고유(마녀). */
    float afterMagic(float amount);

    /** 지금 흡수 체력. */
    float absorption();
}
