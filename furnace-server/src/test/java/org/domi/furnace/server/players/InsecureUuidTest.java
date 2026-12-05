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
}
