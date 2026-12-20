package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.memory.MemoryKey;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Paper LivingEntity#getMemory·setMemory(두뇌 기억, CraftMemoryMapper 값 변환). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EntityMemoryApiTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("McMem");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), -20, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    @Test
    void villagerMemoriesRoundTripAndOthersAreIgnored() {
        var villager = (LivingEntity) owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), EntityType.VILLAGER));
        var zombie = (LivingEntity) owner(() -> world.spawnEntity(new Location(world, origin.x() + 3.5, origin.y(), origin.z() + 0.5), EntityType.ZOMBIE));
        owner(() -> {
            assertNull(villager.getMemory(MemoryKey.HOME));
            villager.setMemory(MemoryKey.HOME, new Location(world, origin.x() + 7.9, origin.y() + 1.2, origin.z() - 3.1));
            Location home = villager.getMemory(MemoryKey.HOME);
            assertNotNull(home);
            assertEquals(origin.x() + 7, home.getX());      // 칸 좌표로 저장(소수는 버린다)
            assertEquals(origin.y() + 1, home.getY());
            assertEquals(origin.z() - 4, home.getZ());
            assertSame(world, home.getWorld());
            villager.setMemory(MemoryKey.LAST_SLEPT, 123L);
            assertEquals(123L, villager.getMemory(MemoryKey.LAST_SLEPT));
            villager.setMemory(MemoryKey.HOME, null);
            assertNull(villager.getMemory(MemoryKey.HOME));
            // 두뇌에 등록되지 않은 기억은 쓰기 무시·읽기 null
            villager.setMemory(MemoryKey.PLAY_DEAD_TICKS, 5);
            assertNull(villager.getMemory(MemoryKey.PLAY_DEAD_TICKS));
            // 두뇌 없는 몹
            zombie.setMemory(MemoryKey.HOME, new Location(world, origin.x(), origin.y(), origin.z()));
            assertNull(zombie.getMemory(MemoryKey.HOME));
            return null;
        });
    }
}
