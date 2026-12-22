package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ExperienceOrb;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Paper 1.21.1 ExperienceOrb: 값·개수 읽고 쓰기, 생긴 까닭(플러그인이 낸 구슬은 UNKNOWN)·원인 UUID. 몸통은 CraftExperienceOrb 그대로 필드. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitExperienceOrbTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("Orb");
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
    void valueCountAndReason() {
        var e = owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), EntityType.EXPERIENCE_ORB));
        assertInstanceOf(ExperienceOrb.class, e);
        ExperienceOrb orb = (ExperienceOrb) e;
        try {
            owner(() -> {
                orb.setExperience(17);
                orb.setCount(3);
                assertEquals(17, orb.getExperience());
                assertEquals(3, orb.getCount());
                assertEquals(ExperienceOrb.SpawnReason.CUSTOM, orb.getSpawnReason());   // Paper CraftEntityTypes: 플러그인 소환은 CUSTOM
                assertFalse(orb.isFromBottle());
                assertNull(orb.getTriggerEntityId());
                assertNull(orb.getSourceEntityId());
                assertEquals("CraftExperienceOrb", orb.toString());
                return null;
            });
        } finally {
            owner(() -> { orb.remove(); return null; });
        }
    }
}
