package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.bukkit.Material;
import org.bukkit.World;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** 비동기 작업의 블록 읽기 — Paper 는 막지 않는다(안전한 텔레포트 위치 검사 등). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AsyncBlockReadTest {

    FurnaceTestServer server;
    World world;
    BlockPos origin = new BlockPos(3, -20, 3);

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        org.bukkit.Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
        server.onRegion(origin, () -> {
            world.getBlockAt(origin.x(), origin.y(), origin.z()).setType(Material.STONE);
            return null;
        });
        server.tick(2);
    }

    @AfterAll
    void stop() { server.close(); }

    /** 다른 스레드에서 읽는 동안 서버 틱을 돌린다(공개본은 주인이 낸다). */
    <T> T offThread(Supplier<T> task) throws Exception {
        CompletableFuture<T> f = CompletableFuture.supplyAsync(task);
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        while (!f.isDone() && System.nanoTime() < until) {
            server.tick();
            Thread.sleep(5);
        }
        return f.get(1, TimeUnit.SECONDS);
    }

    @Test
    void asyncThreadReadsBlocks() throws Exception {
        assertEquals(Material.STONE, offThread(() -> world.getBlockAt(origin.x(), origin.y(), origin.z()).getType()));
        assertEquals(Material.STONE, offThread(() -> world.getBlockAt(origin.x(), origin.y(), origin.z()).getBlockData().getMaterial()));
        assertEquals(Material.VOID_AIR, offThread(() -> world.getBlockAt(origin.x(), 1000, origin.z()).getType()));
    }

    @Test
    void asyncThreadSeesLaterWrites() throws Exception {
        assertEquals(Material.STONE, offThread(() -> world.getBlockAt(origin.x(), origin.y(), origin.z()).getType()));
        server.onRegion(origin, () -> {
            world.getBlockAt(origin.x(), origin.y(), origin.z() + 1).setType(Material.DIRT);
            return null;
        });
        server.tick(2);
        assertEquals(Material.DIRT, offThread(() -> world.getBlockAt(origin.x(), origin.y(), origin.z() + 1).getType()));
    }

    @Test
    void asyncThreadLoadsUnloadedChunk() throws Exception {
        assertEquals(Material.AIR, offThread(() -> world.getBlockAt(1600, -20, 1600).getType()));
    }
}
