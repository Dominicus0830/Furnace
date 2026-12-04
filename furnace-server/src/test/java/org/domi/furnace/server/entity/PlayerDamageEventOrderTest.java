// Paper 순서: 플러그인 피해 이벤트는 무적·피해 쿨다운 확인 뒤에 낸다(틱마다 두 번 도는 서버 move 의 불·모닥불이 쿨다운 중에 이벤트를 또 내지 않게).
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
}
