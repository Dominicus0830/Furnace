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

/** ComplexLivingEntity.getParts — 엔더 드래곤 몸통 8칸. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityDragonPartsTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("DragonParts");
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
    void dragonParts() {
        EnderDragon dragon = spawn(EntityType.ENDER_DRAGON);
        try {
            owner(() -> {
                var parts = dragon.getParts();
                assertEquals(8, parts.size());
                assertSame(parts, dragon.getParts());
                int i = 0;
                for (ComplexEntityPart p : parts) {
                    assertTrue(p instanceof EnderDragonPart);
                    assertEquals(dragon.getEntityId() + 1 + i, p.getEntityId());
                    assertSame(dragon, p.getParent());
                    assertEquals(EntityType.ENDER_DRAGON, p.getType());
                    assertTrue(p.isValid());
                    assertNotNull(p.getLocation());
                    assertNotNull(p.getBoundingBox());
                    i++;
                }
                EnderDragonPart head = (EnderDragonPart) parts.iterator().next();
                assertEquals(dragon.getHealth(), head.getHealth());
                head.setHealth(100.0);
                assertEquals(100.0, dragon.getHealth());
                assertSame(dragon, head.getParent());
                return null;
            });
        } finally {
            owner(() -> { dragon.remove(); return null; });
        }
    }
}
