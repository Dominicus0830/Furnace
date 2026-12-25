package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.domi.furnace.api.event.entity.DamagePreview;
import org.junit.jupiter.api.Test;

/**
 * Bukkit EntityDamageEvent 단계 값이 Paper 1.21.1(LivingEntity.handleEntityDamage·CraftEventFactory.handleLivingEntityDamageEvent)과 같게 만들어지는가.
 * 서버 식은 가짜 preview(방어력 40% 감소·저항 I·보호 16% 감소·흡수 2)로 둔다.
 */
class DamageModifiersTest {

    static final class Fake implements DamagePreview {
        boolean human = true, blocked, helmetType, wearsHelmet, freezeType, freezeExtra, resistance = true;
        float absorption = 2.0F;

        @Override public boolean freezeType() { return freezeType; }
        @Override public boolean helmetType() { return helmetType; }
        @Override public boolean human() { return human; }
        @Override public boolean freezeExtra() { return freezeExtra; }
        @Override public boolean wearsHelmet() { return wearsHelmet; }
        @Override public boolean blocked() { return blocked; }
        @Override public float afterArmor(float amount) { return amount * 0.6F; }
        @Override public boolean resistanceApplies() { return resistance; }
        @Override public int resistanceAmplifier() { return resistance ? 0 : -1; }
        @Override public float afterMagic(float amount) { return amount <= 0.0F ? 0.0F : amount * 0.84F; }
        @Override public float absorption() { return absorption; }
    }

    private static EntityDamageEvent event(DamagePreview p, float raw) {
        var m = DamageModifiers.living(p, p.initial(raw));
        return new EntityDamageEvent(null, EntityDamageEvent.DamageCause.FALL, null, m.values, m.functions);
    }

    /** 바닐라 float 순서: 방어력 → 저항(×20/25) → 보호 → 흡수. */
    private static float vanilla(float raw, float absorption) {
        float a = raw * 0.6F;
        a = a * 20.0F / 25.0F;
        a = a * 0.84F;
        return Math.max(a - absorption, 0.0F);
    }

    @Test
    void initialValuesFollowPaperStageByStage() {
        var e = event(new Fake(), 10.0F);
        assertEquals(10.0, e.getDamage());
        assertEquals(10.0, e.getOriginalDamage(DamageModifier.BASE));
        // Paper: 단계마다 식을 float 로 잘라 앞 합에 float 로 더한다
        float a = 10.0F;
        float armor = (float) -(a - (double) (a * 0.6F));
        a += armor;
        float res = (float) -(a - (double) (a * 20.0F / 25.0F));
        a += res;
        float magic = (float) -(a - (double) (a * 0.84F));
        a += magic;
        float abs = (float) -Math.max(a - Math.max(a - 2.0, 0.0), 0.0);
        assertEquals(armor, e.getDamage(DamageModifier.ARMOR));
        assertEquals(res, e.getDamage(DamageModifier.RESISTANCE));
        assertEquals(magic, e.getDamage(DamageModifier.MAGIC));
        assertEquals(abs, e.getDamage(DamageModifier.ABSORPTION));
        assertEquals(vanilla(10.0F, 2.0F), (float) e.getFinalDamage(), 1e-5F, "단계 합 = 바닐라 계산");
    }

    @Test
    void applicableModifiersMatchPaper() {
        var human = event(new Fake(), 4.0F);
        assertTrue(human.isApplicable(DamageModifier.BLOCKING), "플레이어만 BLOCKING");
        assertFalse(human.isApplicable(DamageModifier.FREEZING), "minecraft:freeze 피해만 FREEZING");
        assertFalse(human.isApplicable(DamageModifier.HARD_HAT), "#damages_helmet 피해만 HARD_HAT");
        for (var m : new DamageModifier[] {DamageModifier.BASE, DamageModifier.ARMOR, DamageModifier.RESISTANCE, DamageModifier.MAGIC, DamageModifier.ABSORPTION})
            assertTrue(human.isApplicable(m), m.name());

        var mobPreview = new Fake();
        mobPreview.human = false;
        mobPreview.freezeType = true;
        mobPreview.freezeExtra = true;
        mobPreview.helmetType = true;
        mobPreview.wearsHelmet = true;
        var mob = event(mobPreview, 4.0F);
        assertFalse(mob.isApplicable(DamageModifier.BLOCKING));
        assertThrows(UnsupportedOperationException.class, () -> mob.setDamage(DamageModifier.BLOCKING, -1.0));
        assertEquals(16.0, mob.getDamage(DamageModifier.FREEZING), "얼음 5배: -(4 - 20)");
        assertEquals(-5.0, mob.getDamage(DamageModifier.HARD_HAT), "투구: (4 + 16) × 0.25 만큼 감소");
    }

    @Test
    void blockedHitZeroesTheRest() {
        var p = new Fake();
        p.blocked = true;
        var e = event(p, 6.0F);
        assertEquals(-6.0, e.getDamage(DamageModifier.BLOCKING));
        assertEquals(0.0, e.getFinalDamage(), 1e-9);
    }

    @Test
    void setDamageMovesTheOtherModifiersLikePaper() {
        var e = event(new Fake(), 10.0F);
        e.setDamage(20.0);
        assertEquals(20.0, e.getDamage());
        assertEquals(vanilla(20.0F, 2.0F), (float) e.getFinalDamage(), 1e-4F, "BASE 만 바꾸면 바닐라 식을 새 값에 다시 건 것과 같다");
        // 서버 쪽 Furnace 이벤트 setDamage 도 같은 규칙(DamagePreview.rebase)으로 옮긴다
        var p = new Fake();
        double[] m = p.initial(10.0F);
        DamagePreview.rebase(p, m, 20.0);
        assertArrayEquals(e.furnaceModifiers(), m, "Bukkit setDamage(double) 와 서버 rebase 가 같은 값");
    }

    @Test
    void modifierValuesGoBackAndForthUnchanged() {
        var e = event(new Fake(), 10.0F);
        e.setDamage(DamageModifier.ARMOR, 0.0);
        double[] o = e.furnaceModifiers();
        assertEquals(DamagePreview.COUNT, o.length);
        double sum = 0.0;
        for (double v : o) sum += v;
        assertEquals(e.getFinalDamage(), sum, "서버로 가는 값의 합 = getFinalDamage");
        assertEquals(0.0, o[DamagePreview.ARMOR]);
        assertEquals(10.0, o[DamagePreview.BASE]);
        assertEquals(0.0, o[DamagePreview.FREEZING], "붙지 않은 단계는 0");
        assertEquals(e.getOriginalDamage(DamageModifier.ARMOR), -4.0, 1e-6, "처음 값은 그대로");
        o[DamagePreview.MAGIC] = -1.0;
        o[DamagePreview.FREEZING] = 5.0;
        e.furnaceSetModifiers(o);
        assertEquals(-1.0, e.getDamage(DamageModifier.MAGIC));
        assertFalse(e.isApplicable(DamageModifier.FREEZING), "붙지 않은 단계는 옮겨도 생기지 않는다");
    }

    @Test
    void serverInitialValuesMatchPaperAccumulation() {
        var p = new Fake();
        p.human = false;
        p.blocked = true;   // 몹이 막으면 BLOCKING 은 빠지고 뒤 단계는 0 에서 계산된다(Paper)
        double[] m = p.initial(6.0F);
        assertEquals(6.0, m[DamagePreview.BASE]);
        assertEquals(0.0, m[DamagePreview.BLOCKING], 0.0);
        assertEquals(0.0, m[DamagePreview.ARMOR], 0.0, "-0.0(Paper 식 -(0 - 0))");
        assertEquals(6.0, DamagePreview.finalDamage(m), 1e-9, "Paper: 막은 몹은 BASE 그대로");
    }

    @Test
    void damageCauseOrderIsPapers() {
        var v = EntityDamageEvent.DamageCause.values();
        assertEquals(EntityDamageEvent.DamageCause.KILL, v[0]);
        assertEquals(EntityDamageEvent.DamageCause.WORLD_BORDER, v[1]);
        assertEquals(EntityDamageEvent.DamageCause.CONTACT, v[2]);
        assertEquals(EntityDamageEvent.DamageCause.SONIC_BOOM, v[v.length - 1]);
        assertEquals(33, v.length);
    }

    @Test
    void modifierEnumOrderMatchesTheServerSlots() {
        assertEquals(DamagePreview.BASE, DamageModifier.BASE.ordinal());
        assertEquals(DamagePreview.INVULNERABILITY_REDUCTION, DamageModifier.INVULNERABILITY_REDUCTION.ordinal());
        assertEquals(DamagePreview.FREEZING, DamageModifier.FREEZING.ordinal());
        assertEquals(DamagePreview.HARD_HAT, DamageModifier.HARD_HAT.ordinal());
        assertEquals(DamagePreview.BLOCKING, DamageModifier.BLOCKING.ordinal());
        assertEquals(DamagePreview.ARMOR, DamageModifier.ARMOR.ordinal());
        assertEquals(DamagePreview.RESISTANCE, DamageModifier.RESISTANCE.ordinal());
        assertEquals(DamagePreview.MAGIC, DamageModifier.MAGIC.ordinal());
        assertEquals(DamagePreview.ABSORPTION, DamageModifier.ABSORPTION.ordinal());
        assertEquals(DamagePreview.COUNT, DamageModifier.values().length);
    }
}
