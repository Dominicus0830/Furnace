package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** Paper World 의 차원 타입 값(hasSkyLight·isNatural·getCoordinateScale…)·isDayTime — 바닐라 overworld 값. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitWorldDimensionApiTest {

    FurnaceTestServer server;
    World world;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        server.join("Mira");
        server.tick(3);
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void overworldValuesMatchTheVanillaDimensionType() {
        assertTrue(world.hasSkyLight());
        assertFalse(world.hasCeiling());
        assertFalse(world.isUltraWarm());
        assertTrue(world.isNatural());
        assertTrue(world.isBedWorks());
        assertFalse(world.isRespawnAnchorWorks());
        assertFalse(world.isPiglinSafe());
        assertTrue(world.hasRaids());
        assertEquals(1.0, world.getCoordinateScale());
        assertEquals(384, world.getLogicalHeight());
        assertFalse(world.isFixedTime());
    }

    @Test
    void dayTimeFollowsTheSkyDarkness() {
        server.onGlobal(() -> { world.setTime(1000); return null; });
        server.tick(2);
        assertTrue(world.isDayTime());
    }
}
