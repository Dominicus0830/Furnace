package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.port.gen.EntityCorePorts;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * K5 엔티티 인자·반환(설계 port-kinds-batch-2026-12-05): 탈것·승객 줄을 스텁으로 부른 결과가 서버를 직접 부른 결과와 같고, 돌려받은 엔티티는 Paper 처럼
 * 그 엔티티의 같은 NMS 객체다. 플레이어 인자(서버 Rider)와 다른 region 의 엔티티 인자(빌림)도 된다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PortBridgeEntityArgsTest {

    FurnaceTestServer server;
    ServerLevel level;
    BlockPos at;
    TestPlayer tp;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("EntityArgPorter");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 3);
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    Entity spawn(EntityType<?> type, double dx) {
        Entity e = type.create(level, EntitySpawnReason.COMMAND);
        e.setPos(new Vec3(at.x() + 0.5 + dx, at.y() + 3, at.z() + 0.5));
        assertTrue(on(() -> level.addFreshEntity(e, SpawnReason.CUSTOM)));
        server.tick(1);
        return e;
    }

    <T extends org.domi.furnace.server.entity.Entity> T serverOf(Entity e, Class<T> c) {
        var h = ((CraftEntity) e.getBukkitEntity()).furnaceHandle();
        return on(() -> org.domi.furnace.api.internal.Internals.get().entityNow(h, c));
    }

    @Test
    void ridingReadsMatchTheServerAndReturnTheSameNmsObject() {
        Entity pig = spawn(EntityType.PIG, 0);
        Entity zombie = spawn(EntityType.ZOMBIE, 1);
        Entity cow = spawn(EntityType.COW, 2);
        var sPig = serverOf(pig, org.domi.furnace.server.entity.Pig.class);
        var sZombie = serverOf(zombie, org.domi.furnace.server.entity.Entity.class);
        var sCow = serverOf(cow, org.domi.furnace.server.entity.Entity.class);
        assertTrue(on(() -> sZombie.startRiding(sPig, true)));

        assertTrue(on(() -> EntityCorePorts.Entity$hasPassenger(pig, zombie)));
        assertFalse(on(() -> EntityCorePorts.Entity$hasPassenger(pig, cow)));
        assertEquals(on(() -> sPig.hasPassenger(sCow)), on(() -> EntityCorePorts.Entity$hasPassenger(pig, cow)));
        assertTrue(on(() -> EntityCorePorts.Entity$hasIndirectPassenger(pig, zombie)));
        assertTrue(on(() -> EntityCorePorts.Entity$isPassengerOfSameVehicle(zombie, pig)));
        assertEquals(on(() -> sZombie.canCollideWith(sPig)), on(() -> EntityCorePorts.Entity$canCollideWith(zombie, pig)));
        assertEquals(on(() -> sCow.canCollideWith(sPig)), on(() -> EntityCorePorts.Entity$canCollideWith(cow, pig)));
        assertEquals(on(() -> sCow.canRide(sPig)), on(() -> EntityCorePorts.Entity$canRide(cow, pig)));

        // 반환: 같은 엔티티는 같은 NMS 객체(Paper 와 같다 — 플러그인이 == 로 견준다)
        assertSame(zombie, on(() -> EntityCorePorts.Entity$getFirstPassenger(pig)));
        assertSame(pig, on(() -> EntityCorePorts.Entity$getRootVehicle(zombie)));
        assertSame(pig, on(() -> EntityCorePorts.Entity$getRootVehicle(pig)));
        assertNull(on(() -> EntityCorePorts.Entity$getFirstPassenger(cow)));
        assertEquals(on(() -> sZombie.getControlledVehicle() == null), on(() -> EntityCorePorts.Entity$getControlledVehicle(zombie) == null));
        assertEquals(on(() -> sPig.getControllingPassenger() == null), on(() -> EntityCorePorts.Pig$getControllingPassenger(pig) == null));
        on(() -> {
            sZombie.stopRiding();
            return null;
        });
        assertFalse(on(() -> EntityCorePorts.Entity$hasPassenger(pig, zombie)));
    }

    @Test
    void playerArgumentsGoToTheServerRider() {
        Entity pig = spawn(EntityType.PIG, -1);
        Entity player = ((CraftEntity) Compat.player(tp.player())).getHandle();
        var sPig = serverOf(pig, org.domi.furnace.server.entity.Pig.class);
        org.domi.furnace.server.entity.Player sp = ((org.domi.furnace.server.plugin.PlayerHandle) tp.player()).handle();
        assertEquals(on(() -> sPig.hasPassenger(sp)), on(() -> EntityCorePorts.Entity$hasPassenger(pig, player)));
        assertEquals(on(() -> sPig.isPassengerOfSameVehicle(sp)), on(() -> EntityCorePorts.Entity$isPassengerOfSameVehicle(pig, player)));
    }

    @Test
    void entityInAnotherRegionIsBorrowed() {
        Entity pig = spawn(EntityType.PIG, -2);
        // 다른 region(멀리 — 청크를 불러 둔다)의 소: 받는 쪽 돼지 주인 스레드가 소의 region 을 빌려 읽는다
        BlockPos far = new BlockPos(at.x() + 2048, at.y(), at.z() + 2048);
        server.loadChunk(far.x() >> 4, far.z() >> 4);
        Entity cow = EntityType.COW.create(level, EntitySpawnReason.COMMAND);
        cow.setPos(new Vec3(far.x() + 0.5, at.y() + 3, far.z() + 0.5));
        assertTrue(server.onRegion(far, () -> level.addFreshEntity(cow, SpawnReason.CUSTOM)));
        server.tick(1);
        assertFalse(on(() -> EntityCorePorts.Entity$hasPassenger(pig, cow)));
        assertFalse(on(() -> EntityCorePorts.Entity$isPassengerOfSameVehicle(pig, cow)));
    }
}
