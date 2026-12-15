package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.AreaEffectCloud;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Paper 1.21.1 AreaEffectCloud: 반경·지속·대기·재적용 간격 읽고 쓰기(바닐라 기본값, 반경은 0~32 로 자름). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitAreaEffectCloudTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("Cloud");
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
    void numbersReadAndWrite() {
        var e = owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), EntityType.AREA_EFFECT_CLOUD));
        AreaEffectCloud c = assertInstanceOf(AreaEffectCloud.class, e);
        try {
            owner(() -> {
                assertEquals(3.0F, c.getRadius());
                assertEquals(600, c.getDuration());
                assertEquals(20, c.getWaitTime());
                assertEquals(20, c.getReapplicationDelay());
                assertEquals(0, c.getDurationOnUse());
                assertEquals(0.0F, c.getRadiusOnUse());
                assertEquals(0.0F, c.getRadiusPerTick());
                c.setRadius(5.5F);
                c.setDuration(100);
                c.setWaitTime(7);
                c.setReapplicationDelay(9);
                c.setDurationOnUse(-3);
                c.setRadiusOnUse(-0.5F);
                c.setRadiusPerTick(-0.01F);
                assertEquals(5.5F, c.getRadius());
                assertEquals(100, c.getDuration());
                assertEquals(7, c.getWaitTime());
                assertEquals(9, c.getReapplicationDelay());
                assertEquals(-3, c.getDurationOnUse());
                assertEquals(-0.5F, c.getRadiusOnUse());
                assertEquals(-0.01F, c.getRadiusPerTick());
                c.setRadius(99F);
                assertEquals(32.0F, c.getRadius());
                c.setRadius(-4F);
                assertEquals(0.0F, c.getRadius());
                return null;
            });
        } finally {
            owner(() -> { c.remove(); return null; });
        }
    }
}
