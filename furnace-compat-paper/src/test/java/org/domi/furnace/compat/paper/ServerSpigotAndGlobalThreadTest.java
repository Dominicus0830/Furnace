package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Server#isGlobalTickThread(Folia)·Server#spigot()(설정은 빈 설정, 기본값을 돌려준다). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ServerSpigotAndGlobalThreadTest {
    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void globalTickThreadIsOnlyTheGlobalThread() {
        assertFalse(Bukkit.isGlobalTickThread(), "시험 스레드는 전역 스레드가 아니다");
        assertTrue(server.onGlobal(Bukkit::isGlobalTickThread));
        // 호환 계층이 옛 코드용으로 표시한 스레드는 주 스레드이지만 전역 틱 스레드는 아니다
        try (var ignored = org.domi.furnace.compat.thread.PrimaryThread.enter()) {
            assertTrue(Bukkit.isPrimaryThread());
            assertFalse(Bukkit.isGlobalTickThread());
        }
    }

    @Test
    void spigotConfigsAreEmptyAndGiveDefaults() {
        var spigot = Bukkit.spigot();
        assertNotNull(spigot);
        assertSame(spigot, Bukkit.getServer().spigot());
        assertTrue(spigot.getPaperConfig().getBoolean("settings.nothing", true));
        assertEquals(7, spigot.getSpigotConfig().getInt("settings.nothing", 7));
        assertEquals("d", spigot.getBukkitConfig().getString("x.y", "d"));
    }
}
