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
