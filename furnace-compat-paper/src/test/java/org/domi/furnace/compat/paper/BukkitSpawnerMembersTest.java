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
