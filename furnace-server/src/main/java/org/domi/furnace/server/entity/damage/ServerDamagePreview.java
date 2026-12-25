package org.domi.furnace.server.entity.damage;

import org.domi.furnace.api.event.entity.DamageRules;
import org.domi.furnace.api.event.entity.DamageStage;
import org.domi.furnace.api.event.entity.EntityDamageCalculateEvent;

/**
 * 서버가 생물 피해마다 쓰는 피해 시점 단계 식(몹·플레이어 구현이 따로 있다). 처음 단계 값({@link #initial})은 이 식으로 Paper 1.21.3 과 같게 정하고,
 * 피해 이벤트를 듣는 플러그인이 있으면 이벤트에 붙여 플러그인이 바꾼 값을 같은 배열로 돌려받는다. 체력에서 빠지는 값은 그 합이다.
 * 마법 단계는 Furnace 피해 계산 이벤트를 위해 보호 인챈트({@link #afterEnchantments})와 엔티티 고유({@link #afterEntity}, 마녀)로 나눠 둔다.
 */
public abstract class ServerDamagePreview implements org.domi.furnace.api.event.entity.DamagePreview {

    /** Paper getFinalDamage: 단계 순서대로 double 합. */
    public static double finalDamage(double[] m) { return org.domi.furnace.api.event.entity.DamagePreview.finalDamage(m); }

    /** Paper computeAmountFromEntityDamageEvent: BASE + BLOCKING + FREEZING + HARD_HAT(각각 float 로). lastHurt 에 들어가는 값. */
    public static float preArmorAmount(double[] m) { return org.domi.furnace.api.event.entity.DamagePreview.preArmorAmount(m); }

    /** 방어력 단계에 들어가는 값(Paper handleEntityDamage 의 누적 순서: BASE → INVULNERABILITY_REDUCTION → FREEZING → HARD_HAT → BLOCKING, float). 피해 계산 이벤트의 base. */
    public static float beforeArmor(double[] m) {
        float a = (float) m[BASE];
        a += (float) m[INVULNERABILITY_REDUCTION];
        a += (float) m[FREEZING];
        a += (float) m[HARD_HAT];
        return a + (float) m[BLOCKING];
    }

    /** 방어력이 이 피해에 적용되는가(bypasses_armor 아님). */
    public abstract boolean armorApplies();

    /** 방어력 식 자체(bypasses_armor 를 보지 않는다) — 피해 계산 이벤트가 적용을 강제할 때. */
    public abstract float armorFormula(float amount);

    /** 보호 인챈트 식 자체(효과·인챈트 우회를 보지 않는다) — 피해 계산 이벤트가 적용을 강제할 때. */
    public abstract float enchantmentFormula(float amount);

    /** 보호 인챈트가 이 피해를 줄이는가(효과·인챈트 우회가 아니고 보호 값이 0 보다 크다). */
    public abstract boolean enchantmentsApply();

    /** 바닐라 getDamageAfterMagicAbsorb 의 저항 뒤 앞부분: bypasses_effects 면 그대로, 0 이하면 0, bypasses_enchantments 면 그대로, 보호 인챈트. 통계 없음. */
    public abstract float afterEnchantments(float amount);

    /** 엔티티 고유 경감(마녀의 getDamageAfterMagicAbsorb 끝)이 이 피해에 붙는가. */
    public boolean entityApplies() { return false; }

    /** 엔티티 고유 경감 식. */
    public float afterEntity(float amount) { return amount; }

    @Override
    public final float afterMagic(float amount) {
        amount = afterEnchantments(amount);
        return entityApplies() ? afterEntity(amount) : amount;
    }

    /**
     * Furnace 피해 계산 이벤트(EntityDamageCalculateEvent)에 넘길 규칙. 기본값은 지금 단계 값 m 과 같다: 단계에 들어온 값이 m 이 정한 입력과 같으면
     * m 의 결과를, 앞 단계가 바뀌어 입력이 다르면 Paper 단계 식으로 다시 계산한 값을 준다. 마법 단계는 보호 인챈트(ENCHANTMENT)와 엔티티 고유(ENTITY)로 나눈다.
     */
    public DamageRules rules(double[] m) { return new ModifierRules(this, m); }

    /**
     * 피해 계산 이벤트 뒤: 처리기가 base 도 단계도 바꾸지 않았으면 m 은 그대로(Paper 값 그대로). 바꿨으면 이벤트의 단계마다 줄인 양을 m 에 옮긴다
     * (base 차이는 BASE 칸에, 방어력·저항·마법(인챈트+엔티티)·흡수는 각 칸에).
     */
    public static void applyCalc(EntityDamageCalculateEvent ev, double[] m, float base) {
        boolean changed = ev.base() != base;
        for (DamageStage s : DamageStage.values()) changed |= ev.isModified(s);
        if (!changed) return;
        m[BASE] += (double) ev.base() - base;
        m[ARMOR] = ev.output(DamageStage.ARMOR) - ev.input(DamageStage.ARMOR);
        m[RESISTANCE] = ev.output(DamageStage.RESISTANCE) - ev.input(DamageStage.RESISTANCE);
        m[MAGIC] = ev.output(DamageStage.ENTITY) - ev.input(DamageStage.ENCHANTMENT);
        m[ABSORPTION] = ev.output(DamageStage.ABSORPTION) - ev.input(DamageStage.ABSORPTION);
    }

    private static final class ModifierRules implements DamageRules {
        private static final int ARMOR_S = DamageStage.ARMOR.ordinal(), RES_S = DamageStage.RESISTANCE.ordinal(),
                ENCH_S = DamageStage.ENCHANTMENT.ordinal(), ENTITY_S = DamageStage.ENTITY.ordinal();
        private final ServerDamagePreview p;
        private final double[] m;
        private final float[] in = new float[DamageStage.values().length], out = new float[DamageStage.values().length];

        ModifierRules(ServerDamagePreview p, double[] m) {
            this.p = p;
            this.m = m;
            float x = beforeArmor(m);
            in[ARMOR_S] = x;
            x += (float) m[ARMOR];
            out[ARMOR_S] = x;
            in[RES_S] = x;
            x += (float) m[RESISTANCE];
            out[RES_S] = x;
            in[ENCH_S] = x;
            float magicOut = x + (float) m[MAGIC];
            // 엔티티 고유 경감이 없으면 마법 단계 전부가 인챈트 단계다. 있으면 인챈트 몫은 바닐라 식, 나머지가 엔티티 몫.
            out[ENCH_S] = p.entityApplies() ? p.afterEnchantments(x) : magicOut;
            in[ENTITY_S] = out[ENCH_S];
            out[ENTITY_S] = magicOut;
        }

        @Override
        public boolean applies(DamageStage stage) {
            return switch (stage) {
                case ARMOR -> p.armorApplies() || m[ARMOR] != 0.0;
                case RESISTANCE -> p.resistanceApplies() || m[RESISTANCE] != 0.0;
                case ENCHANTMENT -> p.enchantmentsApply() || out[ENCH_S] != in[ENCH_S];
                case ENTITY -> p.entityApplies() || out[ENTITY_S] != in[ENTITY_S];
                case ABSORPTION -> true;
            };
        }

        @Override
        public float apply(DamageStage stage, float input) {
            int i = stage.ordinal();
            if (stage != DamageStage.ABSORPTION && input == in[i]) return out[i];
            // 앞 단계가 바뀌어 입력이 다르다 — Paper 단계 식 모양(-(f - 식(f)) 을 float 로 더함)으로, 적용 조건은 보지 않고 식만(계산 이벤트가 적용 여부를 정한다)
            return switch (stage) {
                case ARMOR -> input + (float) -(input - (double) p.armorFormula(input));
                case RESISTANCE -> {
                    int amp = p.resistanceAmplifier();
                    yield amp < 0 ? input : input + (float) -(input - (double) Math.max(input * (float) (25 - (amp + 1) * 5) / 25.0F, 0.0F));
                }
                case ENCHANTMENT -> p.entityApplies() ? p.enchantmentFormula(input) : input + (float) -(input - (double) p.enchantmentFormula(input));
                case ENTITY -> p.afterEntity(input);
                case ABSORPTION -> input;
            };
        }
    }
}
