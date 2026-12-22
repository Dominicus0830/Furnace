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
}
