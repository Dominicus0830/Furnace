package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** Server.matchPlayer·getPlayerUniqueId·getOfflinePlayerIfCached·isTickingWorlds — Paper CraftServer 와 같은 검사·결과. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ServerPlayerLookupTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        server.join("Alice");
        server.join("Alicia");
        server.join("Bob");
        server.tick(3);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void matchPlayerPartialAndExact() {
        assertEquals(2, Bukkit.matchPlayer("ALI").size());
        var exact = Bukkit.matchPlayer("alice");
        assertEquals(1, exact.size());
        assertEquals("Alice", exact.get(0).getName());
        assertTrue(Bukkit.matchPlayer("zzz").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> Bukkit.matchPlayer(null));
    }

    @Test
    void playerUniqueId() {
        Player bob = Bukkit.getPlayerExact("Bob");
        assertEquals(bob.getUniqueId(), Bukkit.getPlayerUniqueId("Bob"));
        // 접속 안 한 이름: 프록시 온라인 모드가 꺼져 있으면 오프라인 UUID
        assertEquals(UUID.nameUUIDFromBytes("OfflinePlayer:Nobody".getBytes(StandardCharsets.UTF_8)), Bukkit.getPlayerUniqueId("Nobody"));
    }

    @Test
    void offlinePlayerIfCached() {
        assertSame(Bukkit.getPlayerExact("Bob"), Bukkit.getOfflinePlayerIfCached("Bob"));
        assertThrows(IllegalArgumentException.class, () -> Bukkit.getOfflinePlayerIfCached(null));
        assertThrows(IllegalArgumentException.class, () -> Bukkit.getOfflinePlayerIfCached(""));
    }

    @Test
    void notTickingWorldsFromPlugin() {
        assertFalse(Bukkit.isTickingWorlds());
    }
}
