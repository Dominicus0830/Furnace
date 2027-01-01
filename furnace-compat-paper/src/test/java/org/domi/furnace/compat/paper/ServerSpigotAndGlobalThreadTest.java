package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.Bukkit;
import org.domi.furnace.server.config.PaperSettings;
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

    /** 플러그인이 설정 객체를 바꾸면 켜진 서버에 적용되고, 서버 값이 바뀌면 객체와 설정 보기에 보인다. */
    @Test
    void pluginConfigObjectsAreWiredToTheServer() {
        PaperConfigBinding.install(org.domi.furnace.api.Furnace.server());   // Bukkit 플러그인이 있으면 CompatFormat 이 부른다
        var spigot = Bukkit.spigot();
        var global = io.papermc.paper.configuration.GlobalConfiguration.get();
        assertFalse(spigot.getPaperConfig().getBoolean("unsupported-settings.allow-piston-duplication", true));
        assertEquals(10.0, spigot.getSpigotConfig().getDouble("settings.moved-too-quickly-multiplier"));
        assertEquals("The server is full!", spigot.getSpigotConfig().getString("messages.server-full"));
        try {
            server.onGlobal(() -> {
                global.unsupportedSettings.allowPistonDuplication = true;
                org.spigotmc.SpigotConfig.serverFullMessage = "\u00a7cFull";
                return null;
            });
            server.tickUntil(() -> PaperSettings.current().allowPistonDuplication(), "객체 → 서버");
            assertEquals("\u00a7cFull", PaperSettings.current().serverFullMessage());
            PaperSettings.change("block-updates.disable-noteblock-updates", "true");
            server.tickUntil(() -> global.blockUpdates.disableNoteblockUpdates, "서버 → 객체");
            assertTrue(spigot.getPaperConfig().getBoolean("block-updates.disable-noteblock-updates"));
        } finally {
            PaperSettings.install(null);
            server.tick(2);
        }
    }
}
