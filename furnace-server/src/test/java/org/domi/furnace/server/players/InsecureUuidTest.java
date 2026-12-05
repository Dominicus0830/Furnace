package org.domi.furnace.server.players;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** 바닐라 Mth.createInsecureUUID·UUIDUtil.createOfflinePlayerUUID 와 같은 값 규칙. */
class InsecureUuidTest {
    @Test
    void insecureUuidIsVersion4Variant2() {
        for (int i = 0; i < 50; i++) {
            UUID u = InsecureUuid.createInsecureUUID();
            assertEquals(4, u.version());
            assertEquals(2, u.variant());
        }
    }

    @Test
    void offlineUuidMatchesVanillaFormula() {
        UUID expected = UUID.nameUUIDFromBytes("OfflinePlayer:Steve".getBytes(StandardCharsets.UTF_8));
        assertEquals(expected, GameProfile.offlineUuid("Steve"));
    }

    @Test
    void lerp3MatchesNestedLerp() {
        double v = InsecureUuid.lerp3(0.25, 0.5, 0.75, 1, 2, 3, 4, 5, 6, 7, 8);
        double a = lerp(0.5, lerp(0.25, 1, 2), lerp(0.25, 3, 4));
        double b = lerp(0.5, lerp(0.25, 5, 6), lerp(0.25, 7, 8));
        assertEquals(lerp(0.75, a, b), v, 1e-12);
    }

    private static double lerp(double t, double a, double b) { return a + t * (b - a); }

    @Test
    void magicAbsorbClampsProtection() {
        assertEquals(10.0f * (1.0f - 20.0f / 25.0f), org.domi.furnace.server.entity.damage.CombatRules.getDamageAfterMagicAbsorb(10f, 99f));
        assertEquals(10.0f, org.domi.furnace.server.entity.damage.CombatRules.getDamageAfterMagicAbsorb(10f, -3f));
    }
}
