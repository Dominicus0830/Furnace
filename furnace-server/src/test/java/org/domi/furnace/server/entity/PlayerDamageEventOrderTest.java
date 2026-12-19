// Paper 순서: 플러그인 피해 이벤트는 무적·피해 쿨다운 확인 뒤에 낸다(틱마다 두 번 도는 서버 move 의 불·모닥불이 쿨다운 중에 이벤트를 또 내지 않게).
// 단계 값(Bukkit DamageModifier)을 직접 바꾼 피해의 Paper 규칙 시험은 PlayerDamageModifiersTest.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.Test;

class PlayerDamageEventOrderTest {

    @Test
    void damageEventIsNotFiredWhileTheDamageCooldownRejectsTheHit() {
        var p = new Player(7, UUID.randomUUID(), "Steve", new ConcurrentEmbeddedChannel());
        var env = new PlayerVitalsTest.TestEnv();
        env.difficulty = Difficulty.NORMAL;
        int[] calls = {0};
        env.events = new org.domi.furnace.server.plugin.GameEvents() {
            @Override public float playerDamage(Player pl, String cause, float amount, org.domi.furnace.server.entity.Rider causing, org.domi.furnace.server.entity.Rider direct) {
                calls[0]++;
                return amount;
            }
        };
        p.vitals().env(env);
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        var fire = DamageType.FALL;
        assertTrue(p.vitals().hurt(fire, 3.0F));
        assertEquals(1, calls[0]);
        assertFalse(p.vitals().hurt(fire, 3.0F), "쿨다운 중 같은 세기는 막힌다");
        assertEquals(1, calls[0], "막힌 피해는 이벤트를 내지 않는다(Paper)");
        assertTrue(p.vitals().hurt(fire, 5.0F), "더 센 피해는 차이만큼 들어간다");
        assertEquals(2, calls[0]);
    }

    private static Player newPlayer(PlayerVitalsTest.TestEnv env, java.util.List<Float> seen, float replace) {
        var p = new Player(7, UUID.randomUUID(), "Steve", new ConcurrentEmbeddedChannel());
        env.events = new org.domi.furnace.server.plugin.GameEvents() {
            @Override public float playerDamage(Player pl, String cause, float amount, org.domi.furnace.server.entity.Rider causing, org.domi.furnace.server.entity.Rider direct) {
                seen.add(amount);
                return replace >= 0 ? replace : amount;
            }
        };
        p.vitals().env(env);
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        return p;
    }

    @Test
    void cooldownBranchGivesTheEventTheWholeAmountAndHealthLosesOnlyTheDifference() {
        // Paper 1.21.1(빌드 133) LivingEntity.hurt 바이트코드: 쿨다운 갈래도 handleEntityDamage(source, amount) — 이벤트 값은 받은 값 전부,
        // 체력에는 최종 피해 - lastHurt, lastHurt 는 이벤트 뒤 BASE+BLOCKING+FREEZING+HARD_HAT
        var env = new PlayerVitalsTest.TestEnv();
        env.difficulty = Difficulty.NORMAL;
        var seen = new java.util.ArrayList<Float>();
        var p = newPlayer(env, seen, -1);
        float hp = p.vitals().health();
        assertTrue(p.vitals().hurt(DamageType.FALL, 3.0F));
        assertTrue(p.vitals().hurt(DamageType.FALL, 5.0F));
        assertEquals(java.util.List.of(3.0F, 5.0F), seen, "쿨다운 갈래의 이벤트 값도 5 (Paper)");
        assertEquals(hp - 5.0F, p.vitals().health(), 1e-4F, "3 뒤에 차이 2 만 더 들어간다");
        assertFalse(p.vitals().hurt(DamageType.FALL, 5.0F), "lastHurt 는 5 로 갱신되어 같은 세기는 막힌다");
        assertEquals(2, seen.size());
    }

    @Test
    void lastHurtTakesTheValueThePluginSet() {
        var env = new PlayerVitalsTest.TestEnv();
        env.difficulty = Difficulty.NORMAL;
        var seen = new java.util.ArrayList<Float>();
        var p = newPlayer(env, seen, 1.0F);   // 플러그인이 피해를 1 로 줄인다
        float hp = p.vitals().health();
        assertTrue(p.vitals().hurt(DamageType.FALL, 6.0F));
        assertEquals(hp - 1.0F, p.vitals().health(), 1e-4F);
        // lastHurt = 1(이벤트 뒤 값, Paper computeAmountFromEntityDamageEvent) — 6 은 1 보다 커서 이벤트가 다시 나간다
        // Paper: 창 검사는 이벤트 앞 받은 값(6 > 1)으로만 한다 — 플러그인이 다시 1 로 줄이면 체력에는 1 - 1 = 0, 그래도 맞은 것(true)
        assertTrue(p.vitals().hurt(DamageType.FALL, 6.0F), "Paper 는 이벤트 뒤 값으로 창 검사를 다시 하지 않는다");
        assertEquals(java.util.List.of(6.0F, 6.0F), seen);
        assertEquals(hp - 1.0F, p.vitals().health(), 1e-4F);
    }

    @Test
    void eventReceivesTheDifficultyScaledAmountOnceAndPluginValueIsNotScaledAgain() {
        DamageType scaled = null;
        for (var t : java.util.List.of(DamageType.GENERIC, DamageType.MAGIC, DamageType.CAMPFIRE, DamageType.WITHER, DamageType.EXPLOSION))
            if (t.scalesAlways() && !t.bypassesInvulnerability()) { scaled = t; break; }
        assertNotNull(scaled, "항상 난이도 배율이 붙는 피해 종류");
        var env = new PlayerVitalsTest.TestEnv();
        env.difficulty = Difficulty.HARD;
        var seen = new java.util.ArrayList<Float>();
        var p = newPlayer(env, seen, 4.0F);
        try {   // 스폰 무적 해제(바닐라는 60틱 뒤)
            var f = PlayerVitals.class.getDeclaredField("spawnInvulnerableTime");
            f.setAccessible(true);
            f.setInt(p.vitals(), 0);
        } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
        float before = p.vitals().health();
        boolean res = p.vitals().hurt(scaled, 4.0F);
        assertTrue(res, "type=" + scaled.key() + " seen=" + seen + " hp=" + p.vitals().health());
        assertEquals(java.util.List.of(6.0F), seen, "어려움: 4*3/2=6 을 이벤트에 준다");
        assertEquals(before - 4.0F, p.vitals().health(), 1e-4F, "플러그인이 정한 4 가 그대로 들어간다(배율 이중 적용 없음)");
    }

    @Test
    void cancelledEventLeavesTheCooldownStateUntouched() {
        var env = new PlayerVitalsTest.TestEnv();
        env.difficulty = Difficulty.NORMAL;
        var seen = new java.util.ArrayList<Float>();
        var p = newPlayer(env, seen, -1.0F);
        env.events = new org.domi.furnace.server.plugin.GameEvents() {
            @Override public float playerDamage(Player pl, String cause, float amount, org.domi.furnace.server.entity.Rider causing, org.domi.furnace.server.entity.Rider direct) {
                return -1.0F;   // 취소
            }
        };
        assertFalse(p.vitals().hurt(DamageType.FALL, 3.0F));
        env.events = new org.domi.furnace.server.plugin.GameEvents() {
            @Override public float playerDamage(Player pl, String cause, float amount, org.domi.furnace.server.entity.Rider causing, org.domi.furnace.server.entity.Rider direct) {
                seen.add(amount);
                return amount;
            }
        };
        assertTrue(p.vitals().hurt(DamageType.FALL, 3.0F), "취소된 피해는 무적 시간을 갱신하지 않으므로 다음 피해가 바로 들어간다");
    }
}
