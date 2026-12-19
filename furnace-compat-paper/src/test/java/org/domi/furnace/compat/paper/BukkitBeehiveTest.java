package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Beehive;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** Beehive: 꽃 위치는 사본 NBT 에 쓰고 읽고 지운다, 놓이지 않은 상태는 진정 아님. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitBeehiveTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        org.bukkit.Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        server.tick(3);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void flowerRoundTripsInTheSnapshot() {
        var hive = (Beehive) Material.BEE_NEST.createBlockData().createBlockState();
        assertNull(hive.getFlower());
        assertFalse(hive.isSedated());
        hive.setFlower(new Location(null, 3, 70, -4));
        Location f = hive.getFlower();
        assertEquals(3, f.getBlockX());
        assertEquals(70, f.getBlockY());
        assertEquals(-4, f.getBlockZ());
        hive.setFlower(null);
        assertNull(hive.getFlower());
    }

    @Test
    void entityStorageCountsMaxAndClearsInTheSnapshot() {
        var hive = (Beehive) Material.BEE_NEST.createBlockData().createBlockState();
        assertEquals(0, hive.getEntityCount());
        assertEquals(3, hive.getMaxEntities());
        assertFalse(hive.isFull());
        hive.setMaxEntities(5);
        assertEquals(5, hive.getMaxEntities());
        assertThrows(IllegalArgumentException.class, () -> hive.setMaxEntities(0));
        hive.clearEntities();
        assertEquals(0, hive.getEntityCount());
        assertTrue(hive.releaseEntities().isEmpty());   // 놓이지 않은 상태
    }
}
