package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;

/** Paper Player#storeCookie·retrieveCookie 인자 검사(CraftPlayer 와 같은 메시지). */
class BukkitPlayerCookieApiTest {

    @Test
    void argumentsAreChecked() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            TestPlayer a = server.join("Rhea");
            server.tick(2);
            Player p = Compat.player(a.player());
            NamespacedKey key = new NamespacedKey("test", "session");
            assertEquals("Cookie key cannot be null", assertThrows(IllegalArgumentException.class, () -> p.retrieveCookie(null)).getMessage());
            assertEquals("Cookie key cannot be null", assertThrows(IllegalArgumentException.class, () -> p.storeCookie(null, new byte[0])).getMessage());
            assertEquals("Cookie value cannot be null", assertThrows(IllegalArgumentException.class, () -> p.storeCookie(key, null)).getMessage());
            assertEquals("Cookie value too large, must be smaller than 5120 bytes", assertThrows(IllegalArgumentException.class, () -> p.storeCookie(key, new byte[5121])).getMessage());
        }
    }

    @Test
    void expCooldownIsReadAndWritten() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            TestPlayer a = server.join("Rhea");
            server.tick(2);
            Player p = Compat.player(a.player());
            assertEquals(0, p.getExpCooldown());
            p.setExpCooldown(5);
            assertEquals(5, p.getExpCooldown());
        }
    }

    @Test
    void breakBlockChecksArguments() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            TestPlayer a = server.join("Rhea");
            server.tick(2);
            Player p = Compat.player(a.player());
            assertEquals("Block cannot be null", assertThrows(IllegalArgumentException.class, () -> p.breakBlock(null)).getMessage());
        }
    }
}
