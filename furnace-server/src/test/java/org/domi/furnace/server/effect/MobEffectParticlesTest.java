// 효과 입자 색(바닐라 1.20.1 PotionUtils.getColor·LivingEntity.updateInvisibilityStatus): 색 하나로 섞어 엔티티 데이터 INT 칸에 싣는다.
package org.domi.furnace.server.effect;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class MobEffectParticlesTest {

    private static MobEffectInstance of(MobEffect e, int amplifier, boolean ambient, boolean visible) { return new MobEffectInstance(e, 100, amplifier, ambient, visible); }

    @Test
    void noVisibleEffectIsZero() {
        assertEquals(0, MobEffectInstance.particleColor(List.of()));
        assertEquals(0, MobEffectInstance.particleColor(List.of(of(MobEffect.SPEED, 0, false, false))));
    }

    @Test
    void singleEffectKeepsItsOwnColour_hiddenOnesAreIgnored() {
        assertEquals(MobEffect.SPEED.color(), MobEffectInstance.particleColor(List.of(of(MobEffect.SPEED, 0, false, true))));
        assertEquals(MobEffect.POISON.color(), MobEffectInstance.particleColor(List.of(of(MobEffect.POISON, 0, true, true), of(MobEffect.SPEED, 0, false, false))));
    }

    /** 무게는 증폭+1. 채널마다 (w1*c1 + w2*c2)/(w1+w2) 를 버림 — 부동소수 반올림 때문에 1 까지는 봐준다. */
    @Test
    void coloursAreMixedByAmplifierPlusOne() {
        int a = MobEffect.SPEED.color(), b = MobEffect.POISON.color();
        int mixed = MobEffectInstance.particleColor(List.of(of(MobEffect.SPEED, 0, false, true), of(MobEffect.POISON, 2, false, true)));
        for (int shift : new int[] {16, 8, 0}) {
            int want = ((a >> shift & 255) + 3 * (b >> shift & 255)) / 4;
            assertEquals(want, mixed >> shift & 255, 1, "채널 " + shift);
        }
    }

    @Test
    void ambientNeedsAllEffects() {
        var ambient = of(MobEffect.POISON, 0, true, true);
        assertTrue(MobEffectInstance.allAmbient(List.of(ambient)));
        assertTrue(MobEffectInstance.allAmbient(List.of(ambient, of(MobEffect.SPEED, 0, false, false))), "안 보이는 효과는 세지 않는다");
        assertFalse(MobEffectInstance.allAmbient(List.of(ambient, of(MobEffect.SPEED, 0, false, true))));
        assertTrue(MobEffectInstance.allAmbient(List.of()), "비어 있으면 true(바닐라 areAllEffectsAmbient)");
    }
}
