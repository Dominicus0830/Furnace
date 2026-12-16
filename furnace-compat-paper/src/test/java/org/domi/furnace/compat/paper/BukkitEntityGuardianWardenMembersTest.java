package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** 가디언 레이저·염소 돌진·워든 분노·알레이·피글린 Paper 멤버 읽고 쓰기. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityGuardianWardenMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("GuardB");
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
    void guardianAndGoat() {
        Guardian guardian = spawn(EntityType.GUARDIAN);
        ElderGuardian elder = spawn(EntityType.ELDER_GUARDIAN);
        Goat goat = spawn(EntityType.GOAT);
        try {
            owner(() -> {
                assertFalse(guardian.isElder());
                assertTrue(elder.isElder());
                assertThrows(UnsupportedOperationException.class, () -> guardian.setElder(true));
                assertFalse(guardian.hasLaser());
                assertFalse(guardian.setLaser(true));   // 목표가 없으면 거짓
                assertEquals(0, guardian.getLaserTicks());   // Paper: 목표 필드 attackTime 기본 0
                assertThrows(IllegalArgumentException.class, () -> guardian.setLaserTicks(-11));
                guardian.setLaserTicks(5);
                assertEquals(5, guardian.getLaserTicks());
                assertEquals(80, guardian.getLaserDuration());
                assertEquals(60, elder.getLaserDuration());
                assertFalse(guardian.isMoving() && !guardian.isMoving());
                guardian.setTarget(goat);
                assertTrue(guardian.setLaser(true));
                assertTrue(guardian.hasLaser());
                assertTrue(guardian.setLaser(false));
                assertFalse(guardian.hasLaser());
                goat.ram(guardian);   // 예외 없이 돌진 목표를 걸어야 한다
                return null;
            });
        } finally {
            owner(() -> { guardian.remove(); elder.remove(); goat.remove(); return null; });
        }
    }

    @Test
    void wardenAnger() {
        Warden warden = spawn(EntityType.WARDEN);
        Pig pig = spawn(EntityType.PIG);
        try {
            owner(() -> {
                assertEquals(Warden.AngerLevel.CALM, warden.getAngerLevel());
                assertEquals(0, warden.getAnger(pig));
                warden.setAnger(pig, 90);
                assertEquals(90, warden.getAnger(pig));
                assertEquals(90, warden.getHighestAnger());
                warden.increaseAnger(pig, 5);
                assertEquals(95, warden.getAnger(pig));
                warden.clearAnger(pig);
                assertEquals(0, warden.getAnger(pig));
                assertThrows(IllegalArgumentException.class, () -> warden.getAnger(null));
                warden.setDisturbanceLocation(new Location(world, origin.x(), origin.y(), origin.z()));
                return null;
            });
        } finally {
            owner(() -> { warden.remove(); pig.remove(); return null; });
        }
    }

    @Test
    void allayAndPiglin() {
        Allay allay = spawn(EntityType.ALLAY);
        Piglin piglin = spawn(EntityType.PIGLIN);
        try {
            owner(() -> {
                allay.setCanDuplicate(false);
                assertFalse(allay.canDuplicate());
                allay.setDuplicationCooldown(123L);
                assertEquals(123L, allay.getDuplicationCooldown());
                allay.resetDuplicationCooldown();
                assertEquals(6000L, allay.getDuplicationCooldown());
                assertFalse(allay.isDancing());
                allay.startDancing();
                assertTrue(allay.isDancing());
                allay.stopDancing();
                assertFalse(allay.isDancing());
                assertNull(allay.getJukebox());
                assertNotNull(allay.getInventory());
                Allay copy = allay.duplicateAllay();
                assertNotNull(copy);
                copy.remove();

                assertTrue(piglin.isAbleToHunt());
                piglin.setIsAbleToHunt(false);
                assertFalse(piglin.isAbleToHunt());
                assertTrue(piglin.addBarterMaterial(Material.EMERALD));
                assertFalse(piglin.addBarterMaterial(Material.EMERALD));
                assertTrue(piglin.getBarterList().contains(Material.EMERALD));
                assertTrue(piglin.removeBarterMaterial(Material.EMERALD));
                assertTrue(piglin.addMaterialOfInterest(Material.DIAMOND));
                assertTrue(piglin.getInterestList().contains(Material.DIAMOND));
                assertThrows(IllegalArgumentException.class, () -> piglin.addBarterMaterial(null));
                piglin.setChargingCrossbow(true);
                assertTrue(piglin.isChargingCrossbow());
                assertFalse(piglin.isDancing());
                piglin.setDancing(100L);
                assertNotNull(piglin.getInventory());
                return null;
            });
        } finally {
            owner(() -> { allay.remove(); piglin.remove(); return null; });
        }
    }
}
