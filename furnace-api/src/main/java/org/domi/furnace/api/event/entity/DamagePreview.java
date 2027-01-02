// 서버가 생물 피해에 쓰는 "피해 시점 단계 식"(Paper 1.21.3 LivingEntity.handleEntityDamage 의 단계 식). 서버가 이 식으로 단계 값을 정하고,
// 피해 이벤트(EntityDamageEvent)에 붙여 Bukkit 호환 계층이 DamageModifier 값과 식을 만든다.
// 플러그인이 직접 구현하는 것이 아니다(단계 값은 EntityDamageEvent#modifier 로 읽고 바꾼다).
//
// 식은 모두 "부를 때"의 엔티티 상태(방어력·효과·장비·방패·흡수 체력)를 읽는다. 맞는 엔티티를 가진 스레드에서, 피해 처리 중에만 부른다.
// 단계 순서: 무적 시간 → 얼음 → 투구 → 방패 → 방어력 → 저항 → 마법(보호 인챈트·엔티티 고유) → 흡수. 최종 피해 = 단계 값의 합(Paper getFinalDamage).
package org.domi.furnace.api.event.entity;

public interface DamagePreview {

    /** 단계 번호(Bukkit EntityDamageEvent.DamageModifier 순서). {@link EntityDamageEvent#modifier(int)} 의 칸이다. */
    int BASE = 0, INVULNERABILITY_REDUCTION = 1, FREEZING = 2, HARD_HAT = 3, BLOCKING = 4, ARMOR = 5, RESISTANCE = 6, MAGIC = 7, ABSORPTION = 8, COUNT = 9;

    /** 무적 시간 안에 다시 맞았으면 앞서 받은 피해(그만큼 먼저 뺀다), 아니면 0. */
    default float windowDamage() { return 0.0F; }

    /** 피해 종류가 #is_freezing 인가(이 피해에 얼음 단계가 붙는가). */
    boolean freezeType();

    /** 피해 종류가 #damages_helmet 인가(이 피해에 투구 단계가 붙는가). */
    boolean helmetType();

    /** 맞는 쪽이 플레이어인가(방패 단계가 붙는가). */
    boolean human();

    /** #is_freezing 피해이고 맞는 쪽이 #freeze_hurts_extra_types 인가(피해 5배). */
    boolean freezeExtra();

    /** 머리 칸이 비어 있지 않은가. */
    boolean wearsHelmet();

    /** 막는 아이템이 이 피해를 막는가. */
    boolean blocked();

    /** amount 가운데 막는 아이템이 덜어 내는 양(바닐라 applyItemBlocking). */
    default float blockedAmount(float amount) { return blocked() ? amount : 0.0F; }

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

    // ------------------------------------------------------------------ Paper 단계 식·처음 값(서버·호환 계층이 같이 쓴다)

    /**
     * Paper handleEntityDamage 의 단계 식: 그 단계에 들어온 값 f 에 더하는 값(줄이면 음수). double 로 계산하고 Paper 와 같은 자리에서 float 로 바꾼다.
     * BASE 는 늘 -0.0(Paper CraftEventFactory.ZERO).
     */
    default double stage(int slot, double f) {
        switch (slot) {
            case BASE: return -0.0;
            case INVULNERABILITY_REDUCTION: {
                float last = windowDamage();
                return last == 0.0F || f < last ? 0.0 : (double) -last;
            }
            case FREEZING: return freezeExtra() ? -(f - f * 5.0) : -0.0;
            case HARD_HAT: return helmetType() && wearsHelmet() ? -(f - f * 0.75) : -0.0;
            case BLOCKING: return -(double) blockedAmount((float) f);
            case ARMOR: return -(f - (double) afterArmor((float) f));
            case RESISTANCE: {
                if (!resistanceApplies()) return -0.0;
                int i = (resistanceAmplifier() + 1) * 5;
                int j = 25 - i;
                float f1 = (float) f * (float) j;
                return -(f - (double) Math.max(f1 / 25.0F, 0.0F));
            }
            case MAGIC: return -(f - (double) afterMagic((float) f));
            case ABSORPTION: return -Math.max(f - Math.max(f - (double) absorption(), 0.0), 0.0);
            default: throw new IllegalArgumentException("no such damage modifier: " + slot);
        }
    }

    /**
     * 이 피해에 그 단계가 붙는가(Paper CraftEventFactory.handleLivingEntityDamageEvent): BASE·INVULNERABILITY_REDUCTION·ARMOR·RESISTANCE·MAGIC·ABSORPTION 은 늘,
     * FREEZING 은 #is_freezing 피해만, HARD_HAT 은 #damages_helmet 피해만, BLOCKING 은 플레이어만. 붙지 않는 단계의 값은 0 이다.
     */
    default boolean included(int slot) {
        switch (slot) {
            case FREEZING: return freezeType();
            case HARD_HAT: return helmetType();
            case BLOCKING: return human();
            case BASE: case INVULNERABILITY_REDUCTION: case ARMOR: case RESISTANCE: case MAGIC: case ABSORPTION: return true;
            default: throw new IllegalArgumentException("no such damage modifier: " + slot);
        }
    }

    /**
     * 받은 피해 raw 의 처음 단계 값 9칸(Paper handleEntityDamage): 단계마다 식 값을 float 로 잘라 앞 단계 합에 float 로 더해 가며 다음 단계에 넘긴다.
     * 붙지 않는 단계는 0(그래도 식은 계산해 다음 단계로 넘긴다 — 몹이 막으면 BLOCKING 은 빠지고 뒤 단계는 0 에서 계산된다).
     */
    default double[] initial(float raw) {
        double[] m = new double[COUNT];
        m[BASE] = raw;
        float a = raw;
        for (int slot = INVULNERABILITY_REDUCTION; slot <= ABSORPTION; slot++) {
            float v = (float) stage(slot, a);
            if (included(slot)) m[slot] = v;
            a += v;
        }
        return m;
    }

    /** Paper getFinalDamage: 단계 순서대로 double 합. 체력에서 빠지는 값(흡수 뒤). */
    static double finalDamage(double[] m) {
        double d = 0.0;
        for (double v : m) d += v;
        return d;
    }

    /** Paper computeAmountFromEntityDamageEvent: BASE + BLOCKING + FREEZING + HARD_HAT(각각 float 로). 무적 시간 비교(lastHurt)에 들어가는 값. */
    static float preArmorAmount(double[] m) {
        float a = 0.0F;
        a += (float) m[BASE];
        a += (float) m[BLOCKING];
        a += (float) m[FREEZING];
        return a + (float) m[HARD_HAT];
    }

    /**
     * Paper EntityDamageEvent#setDamage(double): BASE 를 damage 로 바꾸고, 붙은 단계마다 식이 옛 값과 새 값에서 낸 차이만큼 단계 값을 옮긴다
     * (양수 단계는 0 아래로, 0 이하 단계는 0 위로 넘어가지 않는다). 플러그인이 직접 바꾼 단계도 같은 차이만큼만 옮긴다.
     */
    static void rebase(DamagePreview p, double[] m, double damage) {
        double remaining = damage;
        double oldRemaining = m[BASE];
        for (int slot = BASE; slot < COUNT; slot++) {
            if (!p.included(slot)) continue;
            double newVanilla = p.stage(slot, remaining);
            double oldVanilla = p.stage(slot, oldRemaining);
            double difference = oldVanilla - newVanilla;
            double old = m[slot];
            m[slot] = old > 0.0 ? Math.max(0.0, old - difference) : Math.min(0.0, old - difference);
            remaining += newVanilla;
            oldRemaining += oldVanilla;
        }
        m[BASE] = damage;
    }
}
