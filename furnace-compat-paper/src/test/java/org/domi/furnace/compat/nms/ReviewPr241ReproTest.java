package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.Art;
import org.bukkit.FireworkEffect;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.potion.PotionType;
import org.junit.jupiter.api.Test;

/** PR #241 독립 검토 재현(R1~R10) — 각 단언은 Paper 1.20.1 동작이다. */
class ReviewPr241ReproTest {

    /** R1: CraftWorld 가 10인자(extra, data) 판을 override 해 force=false 로 부른다(인터페이스 default 의 true 는 쓰이지 않음). */
    @Test
    void r1_worldSpawnParticleDefaultForceIsFalse() {
        AtomicReference<Boolean> force = new AtomicReference<>();
        InvocationHandler h = (proxy, m, args) -> {
            if (m.getName().equals("spawnParticle") && m.getParameterCount() == 13) { force.set((Boolean) args[12]); return null; }
            if (m.isDefault()) return InvocationHandler.invokeDefault(proxy, m, args);
            return null;
        };
        World w = (World) Proxy.newProxyInstance(World.class.getClassLoader(), new Class<?>[]{World.class}, h);
        w.spawnParticle(Particle.FLAME, 0, 64, 0, 1);
        assertEquals(Boolean.FALSE, force.get(), "Paper World#spawnParticle(…) 기본 force");
    }

    /** R4: 1.20.1 은 색 없는 FireworkEffect 를 만들지 못한다(허용은 뒤 판의 Paper). */
    @Test
    void r4_fireworkWithoutColors() {
        var e = assertThrows(IllegalStateException.class, () -> FireworkEffect.builder().with(FireworkEffect.Type.STAR).build());
        assertEquals("Cannot make FireworkEffect without any color", e.getMessage());
    }

    /** R6: 1.20.1 Bukkit 열거형 순서·Art 번호. */
    @Test
    void r6_ordinalsAndArtIds() {
        assertEquals(0, Particle.EXPLOSION_NORMAL.ordinal());
        assertEquals(11, PotionType.WATER_BREATHING.ordinal());
        assertEquals(29, Art.FIRE.getId());
        assertEquals(Art.FIRE, Art.getById(29));
    }
}
