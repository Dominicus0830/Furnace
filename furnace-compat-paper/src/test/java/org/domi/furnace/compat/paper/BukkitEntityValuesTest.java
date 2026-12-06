package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.block.PistonMoveReaction;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/**
 * Paper 1.21.1 Entity 값(바닥·물·틱·낙하·차원문·얼음·불·투명·저장·크기·방향·옛 탑승). 몸통은 Paper CraftEntity(바닐라 필드 그대로)와 같다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityValuesTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("Val");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), -20, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    Entity spawn(EntityType type) {
        return owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5, 90.0F, 10.0F), type));
    }

    @Test
    void mobValuesFollowVanillaFields() {
        Entity z = spawn(EntityType.ZOMBIE);
        try {
            owner(() -> {
                assertEquals(origin.x() + 0.5, z.getX(), 1e-9);
                assertEquals(origin.z() + 0.5, z.getZ(), 1e-9);
                assertEquals(0.6, z.getWidth(), 1e-6);
                assertEquals(1.95, z.getHeight(), 1e-6);
                assertFalse(z.isInWater());
                assertFalse(z.isInLava());
                assertFalse(z.isInPowderedSnow());
                assertFalse(z.isInWaterOrRainOrBubbleColumn());

                z.setTicksLived(77);
                assertEquals(77, z.getTicksLived());
                assertThrows(IllegalArgumentException.class, () -> z.setTicksLived(0));
                z.setFallDistance(3.5F);
                assertEquals(3.5F, z.getFallDistance());
                z.setPortalCooldown(12);
                assertEquals(12, z.getPortalCooldown());

                assertEquals(140, z.getMaxFreezeTicks());
                z.setFreezeTicks(140);
                assertTrue(z.isFrozen());
                assertThrows(IllegalArgumentException.class, () -> z.setFreezeTicks(-1));
                z.lockFreezeTicks(true);
                assertTrue(z.isFreezeTickingLocked());
                assertEquals(1, z.getMaxFireTicks());

                assertFalse(z.isVisualFire());
                z.setVisualFire(true);
                assertTrue(z.isVisualFire());

                assertFalse(z.isInvisible());
                z.setInvisible(true);
                assertTrue(z.isInvisible());

                assertTrue(z.isPersistent());
                z.setPersistent(false);
                assertFalse(z.isPersistent());

                assertFalse(z.isSneaking());
                z.setSneaking(true);
                assertTrue(z.isSneaking());

                z.setRotation(180.0F + 90.0F, 100.0F);
                assertEquals(-90.0F, z.getYaw(), 1e-4, "정규화(Location.normalizeYaw)");
                assertEquals(90.0F, z.getPitch(), 1e-4, "고개는 ±90 으로 자른다");
                assertEquals(BlockFace.EAST, z.getFacing(), "yaw -90 = 동쪽");
                assertEquals(PistonMoveReaction.MOVE, z.getPistonMoveReaction());
                return null;
            });
            server.tick(2);
            owner(() -> {
                assertEquals(140, z.getFreezeTicks(), "잠근 언 틱은 가루눈 밖에서도 줄지 않는다(Paper)");
                assertTrue(z.isInvisible(), "고정 투명은 상태 효과 갱신이 지우지 않는다");
                return null;
            });
        } finally {
            owner(() -> { z.remove(); return null; });
        }
    }

    @Test
    void ignoredByPistonsAndOldPassengerApi() {
        Entity cloud = spawn(EntityType.AREA_EFFECT_CLOUD);
        Entity pig = spawn(EntityType.PIG);
        Entity chicken = spawn(EntityType.CHICKEN);
        try {
            owner(() -> {
                assertEquals(PistonMoveReaction.IGNORE, cloud.getPistonMoveReaction());
                assertNull(pig.getPassenger());
                assertThrows(IllegalArgumentException.class, () -> pig.setPassenger(pig));
                assertTrue(pig.setPassenger(chicken));
                assertEquals(chicken, pig.getPassenger());
                return null;
            });
        } finally {
            owner(() -> { cloud.remove(); pig.remove(); chicken.remove(); return null; });
        }
    }

    @Test
    void playerValuesComeFromThePlayer() {
        Player p = Compat.player(tp.player());
        assertEquals(0.6, p.getWidth(), 1e-6);
        assertEquals(1.8, p.getHeight(), 1e-6);
        assertEquals(20, p.getMaxFireTicks(), "바닐라 Player.getFireImmuneTicks");
        assertTrue(p.getTicksLived() > 0);
        p.setFallDistance(2.0F);
        assertEquals(2.0F, p.getFallDistance());
        p.setFreezeTicks(30);
        assertEquals(30, p.getFreezeTicks());
        p.setFreezeTicks(0);
        p.setVisualFire(true);
        assertTrue(p.isVisualFire());
        p.setVisualFire(false);
        assertFalse(p.isInvisible());
        p.setInvisible(true);
        assertTrue(p.isInvisible());
        p.setInvisible(false);
        assertFalse(p.isInvisible());
        assertEquals(PistonMoveReaction.MOVE, p.getPistonMoveReaction());
    }
}
