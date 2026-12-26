package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.minecart.SpawnerMinecart;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** 스포너 수레(SpawnerMinecart)와 Paper Spawner 추가분(isActivated·resetTimer·setSpawnedItem). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitSpawnerMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("McSpawner");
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
    void spawnerMinecart() {
        SpawnerMinecart m = (SpawnerMinecart) owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), EntityType.MINECART_MOB_SPAWNER));
        try {
            owner(() -> {
                // Delay 는 비교하지 않는다: 플러그인 스폰이 /summon 길(빈 태그 load → 0)이라 Paper 새 객체(20)와 다르다 — 스폰 경로 몫
                assertEquals(200, m.getMinSpawnDelay());
                assertEquals(800, m.getMaxSpawnDelay());
                assertEquals(4, m.getSpawnCount());
                assertEquals(6, m.getMaxNearbyEntities());
                assertEquals(16, m.getRequiredPlayerRange());
                assertEquals(4, m.getSpawnRange());
                assertNull(m.getSpawnedType());
                m.setSpawnedType(EntityType.ZOMBIE);
                assertEquals(EntityType.ZOMBIE, m.getSpawnedType());
                assertThrows(IllegalArgumentException.class, () -> m.setSpawnedType(EntityType.UNKNOWN));
                assertThrows(IllegalArgumentException.class, () -> m.setMinSpawnDelay(900));
                assertThrows(IllegalArgumentException.class, () -> m.setMaxSpawnDelay(0));
                m.setMinSpawnDelay(30);
                m.setMaxSpawnDelay(40);
                m.setSpawnCount(2);
                m.setMaxNearbyEntities(9);
                m.setSpawnRange(3);
                assertEquals(30, m.getMinSpawnDelay());
                assertEquals(40, m.getMaxSpawnDelay());
                m.resetTimer();
                assertTrue(m.getDelay() >= 30 && m.getDelay() < 40, "delay " + m.getDelay());
                m.setRequiredPlayerRange(-1);   // 바닐라: 음수면 거리와 상관없이 플레이어가 있으면 참
                assertTrue(m.isActivated());
                m.setSpawnedItem(new ItemStack(Material.DIAMOND, 3));
                assertEquals(EntityType.DROPPED_ITEM, m.getSpawnedType());
                assertThrows(IllegalArgumentException.class, () -> m.setSpawnedItem(new ItemStack(Material.AIR)));
                m.setSpawnedType(null);
                assertNull(m.getSpawnedType());
                return null;
            });
        } finally {
            owner(() -> { m.remove(); return null; });
        }
    }

    @Test
    void creatureSpawnerBlock() {
        owner(() -> {
            var block = world.getBlockAt(origin.x() + 2, origin.y(), origin.z());
            block.setType(Material.SPAWNER);
            CreatureSpawner s = (CreatureSpawner) block.getState();
            s.setMinSpawnDelay(50);
            s.setMaxSpawnDelay(60);
            s.resetTimer();
            assertTrue(s.getDelay() >= 50 && s.getDelay() < 60, "delay " + s.getDelay());
            s.setSpawnedItem(new ItemStack(Material.EMERALD));
            assertEquals(EntityType.DROPPED_ITEM, s.getSpawnedType());
            s.setRequiredPlayerRange(-1);
            assertTrue(s.isActivated());
            s.update(true);
            CreatureSpawner again = (CreatureSpawner) block.getState();
            assertEquals(EntityType.DROPPED_ITEM, again.getSpawnedType());
            assertEquals(50, again.getMinSpawnDelay());
            assertTrue(again.getDelay() >= 50 && again.getDelay() < 60);
            return null;
        });
    }
}
