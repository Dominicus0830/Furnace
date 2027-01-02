package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.server.MinecraftServer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** {@code MinecraftServer.processQueue}·{@code addTickable}: 넣은 일이 전역 스레드에서 돈다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsServerQueueTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void queuedTasksAndTickablesRun() {
        var once = new AtomicInteger();
        var ticks = new AtomicInteger();
        MinecraftServer.getServer().processQueue.add(once::incrementAndGet);
        MinecraftServer.getServer().addTickable(ticks::incrementAndGet);
        server.tick(5);
        assertEquals(1, once.get(), "대기열의 일은 한 번");
        assertTrue(ticks.get() >= 3, "틱마다: " + ticks.get());
    }

    @Test
    void statusSaveAndShutdownHelpers() {
        server.tick(1);
        MinecraftServer s = MinecraftServer.getServer();
        var status = s.getStatus();
        assertEquals(Bukkit.getMaxPlayers(), status.players().orElseThrow() instanceof net.minecraft.network.protocol.status.ServerStatus.Players p ? p.max() : -1);
        assertTrue(s.isReady());
        var saved = s.submit(() -> s.saveEverything(true, false, false));
        server.tick(3);
        assertTrue(saved.join());
        assertTrue(s.getPlayerList().isWhiteListed(new net.minecraft.server.players.NameAndId(java.util.UUID.randomUUID(), "Nobody")), "허용 목록을 안 쓰면 누구나");
        Runnable r = () -> {};
        assertTrue(s.wrapRunnable(r).getTick() > 0);
    }
}
