// Bukkit DamageModifier 를 위한 서버 쪽: 이벤트에 붙는 단계 식(preview)과 단계 값, 플레이어 피해를 Paper 규칙(최종 피해 = 단계 합)으로 끝내는 길.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.domi.furnace.api.event.entity.DamagePreview;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.entity.damage.ServerDamagePreview;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.Test;

class PlayerDamageModifiersTest {

    /** 이벤트마다 preview 를 받아 두고, mods 가 있으면 처리기가 단계 값을 바꾼 것처럼 배열에 적는다. */
    private static Player newPlayer(java.util.List<ServerDamagePreview> seen, java.util.function.Function<Float, double[]> mods) {
        var p = new Player(7, UUID.randomUUID(), "Steve", new ConcurrentEmbeddedChannel());
        var env = new PlayerVitalsTest.TestEnv();
        env.difficulty = Difficulty.NORMAL;
        env.events = new org.domi.furnace.server.plugin.GameEvents() {
            @Override public boolean wantsEntityDamage() { return true; }

            @Override
            public boolean playerDamage(Player pl, String cause, Rider causing, Rider direct, ServerDamagePreview preview, double[] m) {
                seen.add(preview);
                if (mods != null) System.arraycopy(mods.apply((float) m[DamagePreview.BASE]), 0, m, 0, DamagePreview.COUNT);
                return true;
            }
        };
        p.vitals().env(env);
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        return p;
    }

    private static double[] mods(double base, double armor) {
        double[] m = new double[DamagePreview.COUNT];
        m[DamagePreview.BASE] = base;
        m[DamagePreview.ARMOR] = armor;
        return m;
    }

    @Test
    void previewDescribesThePlayerAtEventTime() {
        var seen = new java.util.ArrayList<ServerDamagePreview>();
        var p = newPlayer(seen, null);
        float hp = p.vitals().health();
        assertTrue(p.vitals().hurt(DamageType.FALL, 4.0F));
        assertEquals(1, seen.size());
        var pv = seen.get(0);
        assertTrue(pv.human(), "플레이어는 방패 단계가 붙는다");
        assertFalse(pv.freezeType());
        assertFalse(pv.helmetType());
        assertFalse(pv.blocked());
        assertFalse(pv.resistanceApplies());
        assertEquals(-1, pv.resistanceAmplifier());
        assertEquals(7.5F, pv.afterArmor(7.5F), "방어구 없음 → 그대로");
        assertEquals(0.0F, pv.afterMagic(-1.0F), "마법 단계: 0 이하는 0(바닐라 getDamageAfterMagicAbsorb)");
        assertEquals(0.0F, pv.absorption());
        assertEquals(hp - 4.0F, p.vitals().health(), 1e-4F, "방어구·효과 없으면 단계 합 = 받은 값");
    }

    @Test
    void directlyChangedModifiersFinishWithTheirSum() {
        var seen = new java.util.ArrayList<ServerDamagePreview>();
        var p = newPlayer(seen, a -> mods(a, -2.0));   // 처리기가 ARMOR 를 -2 로
        float hp = p.vitals().health();
        assertTrue(p.vitals().hurt(DamageType.FALL, 6.0F));
        assertEquals(hp - 4.0F, p.vitals().health(), 1e-4F, "최종 피해 = 6 + (-2)");
        // lastHurt = BASE+BLOCKING+FREEZING+HARD_HAT = 6 → 같은 세기는 쿨다운에 막힌다
        assertFalse(p.vitals().hurt(DamageType.FALL, 6.0F));
        assertEquals(1, seen.size());
        // 더 센 피해: 앞서 받은 6 을 빼는 단계(INVULNERABILITY_REDUCTION)도 처리기가 지웠으니 8 - 2 가 다 빠진다
        assertTrue(p.vitals().hurt(DamageType.FALL, 8.0F));
        assertEquals(hp - 10.0F, p.vitals().health(), 1e-4F);
    }

    @Test
    void aHandlerZeroingRealDamageStillCountsAsAHit() {
        var seen = new java.util.ArrayList<ServerDamagePreview>();
        var p = newPlayer(seen, a -> mods(0.0, -0.0));   // 처리기가 BASE 를 0 으로 하고 ARMOR 도 직접 건드림
        float hp = p.vitals().health();
        assertTrue(p.vitals().hurt(DamageType.FALL, 3.0F), "Paper: 받은 값까지 0 일 때만 false");
        assertEquals(hp, p.vitals().health(), 1e-4F);
        assertEquals(1, seen.size());
        assertTrue(p.vitals().hurt(DamageType.FALL, 3.0F), "lastHurt 는 0 이라 무적 창 안에서도 통과한다");
        assertEquals(2, seen.size());
        assertFalse(p.vitals().hurt(DamageType.FALL, 0.0F));
    }

    @Test
    void wholeArmorReductionLeavesHealthButStartsTheCooldown() {
        var seen = new java.util.ArrayList<ServerDamagePreview>();
        var p = newPlayer(seen, a -> mods(a, -a));
        float hp = p.vitals().health();
        assertTrue(p.vitals().hurt(DamageType.FALL, 5.0F), "피해 0 이어도 BASE 가 0 이 아니면 맞은 것(Paper)");
        assertEquals(hp, p.vitals().health(), 1e-4F);
        assertFalse(p.vitals().hurt(DamageType.FALL, 5.0F), "무적 시간과 lastHurt 5 가 걸렸다");
    }
}
