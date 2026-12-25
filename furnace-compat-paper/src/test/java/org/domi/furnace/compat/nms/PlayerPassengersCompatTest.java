package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** 플레이어 위에 태우기의 Bukkit(CraftEntity)·NMS(startRiding·ejectPassengers) 길. 서버 동작은 furnace-test 의 PlayerPassengersTest. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PlayerPassengersCompatTest {

    FurnaceTestServer server;
    CraftPlayer base, rider;
    CraftWorld world;
    BlockPos at;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).gameRule("doMobSpawning", "false").plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer a = server.join("Base"), b = server.join("Rider");
        server.awaitPlayersTicking();   // 정해진 틱 수로는 Rider 가 아직 region 에 붙기 전일 때가 있었다(주인 스레드가 아니라는 예외)
        a.sync();
        b.sync();
        base = (CraftPlayer) Compat.player(a.player());
        rider = (CraftPlayer) Compat.player(b.player());
        var loc = a.player().location();
        at = new BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
        world = (CraftWorld) base.getWorld();
    }

    @AfterAll
    void stop() { server.close(); }

    private void on(Runnable task) {
        server.onRegion(at, () -> {
            task.run();
            return null;
        });
    }

    private CraftEntity pig() { return (CraftEntity) world.spawnEntity(new Location(world, at.x() + 1.5, at.y(), at.z() + 0.5), org.bukkit.entity.EntityType.PIG); }

    @Test
    void bukkitMethodsWorkOnAPlayer() {
        on(() -> {
            CraftEntity pig = pig();
            assertTrue(base.isEmpty());
            assertTrue(base.addPassenger(pig));
            assertTrue(base.addPassenger(rider), "승객 수 제한 없음(강제)");
            assertFalse(base.addPassenger(pig), "이미 타 있다");
            assertEquals(List.of(rider, pig), base.getPassengers(), "플레이어는 맨 앞");
            assertFalse(base.isEmpty());
            assertEquals(base, rider.getVehicle());
            assertEquals(base, pig.getVehicle());
            assertTrue(rider.isInsideVehicle());
            assertThrows(IllegalArgumentException.class, () -> base.addPassenger(base));

            assertFalse(base.teleport(base.getLocation().add(1, 0, 0)), "Paper: 승객이 있으면 텔레포트 거절");
            assertTrue(base.removePassenger(rider));
            assertNull(rider.getVehicle());
            assertEquals(List.of(pig), base.getPassengers());
            assertTrue(base.eject());
            assertFalse(base.eject());
            assertTrue(base.isEmpty());

            assertFalse(base.setPassenger(pig), "강제가 아니라 막 내린 돼지는 60틱을 기다린다(바닐라 boardingCooldown)");
            CraftEntity fresh = pig();
            assertFalse(base.setPassenger(fresh), "1.21.2~: 저장하지 않는 종류(플레이어)에는 강제가 아니면 못 탄다");
            assertTrue(base.addPassenger(fresh));
            assertEquals(fresh, base.getPassenger());
            assertTrue(fresh.leaveVehicle());
            assertTrue(base.isEmpty());
            pig.remove();
            fresh.remove();
        });
    }

    @Test
    void nmsStartRidingOnAPlayer() {
        on(() -> {
            CraftEntity pig = pig();
            var vehicle = base.getHandle();
            assertTrue(pig.getHandle().startRiding(vehicle, true));
            assertTrue(rider.getHandle().startRiding(pig.getHandle(), true));
            assertEquals(vehicle, pig.getHandle().getVehicle());
            assertEquals(List.of(pig.getHandle()), vehicle.furnacePassengersField());
            assertTrue(vehicle.hasPassenger(e -> e.equals(pig.getHandle())));
            assertEquals(3, vehicle.getSelfAndPassengers().count());
            assertFalse(vehicle.startRiding(rider.getHandle(), true), "자기 승객 위에는 못 탄다");
            rider.getHandle().stopRiding();
            vehicle.ejectPassengers();
            assertEquals(List.of(), vehicle.furnacePassengersField());
            assertNull(pig.getHandle().getVehicle());
            pig.remove();
        });
    }
}
