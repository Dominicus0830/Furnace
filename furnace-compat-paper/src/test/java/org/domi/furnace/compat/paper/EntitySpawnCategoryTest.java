package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.SpawnCategory;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** Paper CraftEntity#getSpawnCategory·getScoreboardEntryName. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EntitySpawnCategoryTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void categoriesAndEntryNames() {
        var tp = server.join("Cat");
        server.tick(5);
        var p = Compat.player(tp.player());
        var loc = tp.player().location();
        var at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 3);
        var w = p.getWorld();
        var l = new Location(w, at.x() + 0.5, at.y(), at.z() + 0.5);
        var zombie = server.onRegion(at, () -> w.spawnEntity(l, EntityType.ZOMBIE));
        var cow = server.onRegion(at, () -> w.spawnEntity(l, EntityType.COW));
        var squid = server.onRegion(at, () -> w.spawnEntity(l, EntityType.SQUID));
        var axolotl = server.onRegion(at, () -> w.spawnEntity(l, EntityType.AXOLOTL));
        assertEquals(SpawnCategory.MONSTER, server.onRegion(at, zombie::getSpawnCategory));
        assertEquals(SpawnCategory.ANIMAL, server.onRegion(at, cow::getSpawnCategory));
        assertEquals(SpawnCategory.WATER_ANIMAL, server.onRegion(at, squid::getSpawnCategory));
        assertEquals(SpawnCategory.AXOLOTL, server.onRegion(at, axolotl::getSpawnCategory));
        assertEquals(SpawnCategory.MISC, p.getSpawnCategory());
        assertEquals("Cat", p.getScoreboardEntryName());
        assertEquals(cow.getUniqueId().toString(), cow.getScoreboardEntryName());
    }
}
