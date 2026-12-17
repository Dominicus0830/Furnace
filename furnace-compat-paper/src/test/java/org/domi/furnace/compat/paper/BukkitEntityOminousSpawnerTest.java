package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** OminousItemSpawner 읽고 쓰기. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityOminousSpawnerTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("OminousSp");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), -20, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    @SuppressWarnings("unchecked")
    <T extends Entity> T spawn(EntityType type) {
        return (T) owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), type));
    }

    @Test
    void ominousItemSpawner() {
        OminousItemSpawner sp = spawn(EntityType.OMINOUS_ITEM_SPAWNER);
        try {
            owner(() -> {
                sp.setItem(new org.bukkit.inventory.ItemStack(org.bukkit.Material.ARROW, 3));
                assertEquals(org.bukkit.Material.ARROW, sp.getItem().getType());
                assertEquals(3, sp.getItem().getAmount());
                sp.setSpawnItemAfterTicks(1234L);
                assertEquals(1234L, sp.getSpawnItemAfterTicks());
                return null;
            });
        } finally {
            owner(() -> { sp.remove(); return null; });
        }
    }
}
