package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.nms.port.gen.EntityCorePorts;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.server.entity.LivingEntity;
import org.domi.furnace.server.entity.Mob;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 이식 다리 entity 받는 쪽(check=entity): 호환 스텁이 NMS 엔티티 shim 으로 서버 몹을 부른 값이 서버 엔티티를 직접 부른 값과 같고, 쓰기가 서버 엔티티에 닿는가.
 * 스레드 규칙(주인 스레드·틱 스레드가 아닌 스레드·다른 region 의 틱 스레드)과 정직한 거절(월드 밖·다른 종류·엔티티 아님)도 본다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PortBridgeEntityTest {

    FurnaceTestServer server;
    ServerLevel level;
    BlockPos at;
    Entity pig;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("EntityPorter");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 2, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 2);
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
        pig = EntityType.PIG.create(level, EntitySpawnReason.COMMAND);
        pig.setPos(new Vec3(at.x() + 0.5, at.y(), at.z() + 0.5));
        assertTrue(on(() -> level.addFreshEntity(pig, SpawnReason.CUSTOM)));
        server.tick(2);
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    Mob serverPig() {
        return on(() -> org.domi.furnace.api.internal.Internals.get().entityNow(((CraftEntity) pig.getBukkitEntity()).furnaceHandle(), Mob.class));
    }

    @Test
    void readsMatchTheServerEntity() {
        Mob s = serverPig();
        assertEquals(on(s::hasRestriction), on(() -> EntityCorePorts.Mob$hasRestriction(pig)));
        assertFalse(on(() -> EntityCorePorts.Mob$hasRestriction(pig)), "a fresh pig is not restricted");
        on(() -> {
            s.restrictTo(new org.domi.furnace.server.block.Pos(at.x(), at.y(), at.z()), 8);
            return null;
        });
        assertTrue(on(() -> EntityCorePorts.Mob$hasRestriction(pig)), "restricted on the server, seen through the port");
        assertEquals(on(s::hasRestriction), on(() -> EntityCorePorts.Mob$hasRestriction(pig)));
        // 죽음 판정: 체력이 0 이하(바닐라 getHealth() <= 0)
        assertFalse(on(() -> EntityCorePorts.LivingEntity$isDeadOrDying(pig)));
        boolean dying = on(() -> {
            float h = ((LivingEntity) s).health();
            ((LivingEntity) s).setHealth(0.0F);
            boolean r = EntityCorePorts.LivingEntity$isDeadOrDying(pig) && ((LivingEntity) s).isDeadOrDying();
            ((LivingEntity) s).setHealth(h);
            return r;
        });
        assertTrue(dying);
    }

    @Test
    void writeReachesTheServerEntity() {
        Mob s = serverPig();
        on(() -> {
            EntityCorePorts.Mob$setAggressive(pig, true);
            return null;
        });
        assertTrue(on(s::isAggressive));
        on(() -> {
            EntityCorePorts.Mob$setAggressive(pig, false);
            return null;
        });
        assertFalse(on(s::isAggressive));
    }

    /**
     * 틱 스레드가 아닌 스레드는 주인 region 에 넘겨 기다린다 — 값도 쓰기도 서버 엔티티에 닿는다. 시험 서버는 시계를 손으로 돌리므로
     * 부르는 쪽은 다른 스레드에서 기다리게 하고 시험 스레드가 틱을 돌린다.
     */
    @Test
    void offThreadCallWaitsForTheOwner() throws Exception {
        Mob s = serverPig();
        var pool = java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            var write = pool.submit(() -> EntityCorePorts.Mob$setAggressive(pig, true));
            for (int i = 0; i < 100 && !write.isDone(); i++) server.tick(1);
            write.get(5, java.util.concurrent.TimeUnit.SECONDS);
            assertTrue(on(s::isAggressive));
            var read = pool.submit(() -> EntityCorePorts.Mob$hasRestriction(pig));
            for (int i = 0; i < 100 && !read.isDone(); i++) server.tick(1);
            assertEquals(on(s::hasRestriction), read.get(5, java.util.concurrent.TimeUnit.SECONDS));
            var off = pool.submit(() -> EntityCorePorts.Mob$setAggressive(pig, false));
            for (int i = 0; i < 100 && !off.isDone(); i++) server.tick(1);
            off.get(5, java.util.concurrent.TimeUnit.SECONDS);
            assertFalse(on(s::isAggressive));
        } finally {
            pool.shutdownNow();
        }
    }

    /** 2차 줄: 값 읽기는 서버 엔티티와 같고, 쓰기는 서버 엔티티에 닿는다. */
    @Test
    void secondBatchMatchesTheServerEntity() {
        Mob s = serverPig();
        assertEquals(on(((LivingEntity) s)::isSleeping), on(() -> EntityCorePorts.LivingEntity$isSleeping(pig)));
        assertEquals(on(((LivingEntity) s)::canBeSeenAsEnemy), on(() -> EntityCorePorts.LivingEntity$canBeSeenAsEnemy(pig)));
        assertEquals(on(((LivingEntity) s)::getAgeScale), on(() -> EntityCorePorts.LivingEntity$getAgeScale(pig)));
        on(() -> {
            EntityCorePorts.Mob$setLeftHanded(pig, true);
            return null;
        });
        assertTrue(on(s::isLeftHanded));
        on(() -> {
            EntityCorePorts.Mob$setLeftHanded(pig, false);
            return null;
        });
        assertFalse(on(s::isLeftHanded));
        on(() -> {
            EntityCorePorts.Mob$setSpeed(pig, 0.25F);
            return null;
        });
        assertEquals(0.25F, on(s::getSpeed), 0.0F);
        on(() -> {
            s.restrictTo(new org.domi.furnace.server.block.Pos(at.x(), at.y(), at.z()), 8);
            EntityCorePorts.Mob$clearRestriction(pig);
            return null;
        });
        assertFalse(on(s::hasRestriction));
    }

    /** 월드에서 빠진(죽은) 몹도 Paper 처럼 마지막 값으로 답한다(예외 아님) — 소유 스레드가 없으니 어느 스레드에서나. */
    @Test
    void removedMobAnswersWithItsLastValues() {
        Entity gone = EntityType.PIG.create(level, EntitySpawnReason.COMMAND);
        gone.setPos(new Vec3(at.x() + 0.5, at.y(), at.z() + 0.5));
        assertTrue(on(() -> level.addFreshEntity(gone, SpawnReason.CUSTOM)));
        server.tick(2);
        on(() -> {
            gone.discard();
            return null;
        });
        server.tick(2);
        assertFalse(on(() -> EntityCorePorts.Mob$hasRestriction(gone)));
        assertFalse(EntityCorePorts.LivingEntity$isDeadOrDying(gone), "빠진 몹은 체력 그대로(off-thread 도 바로 답)");
        EntityCorePorts.Mob$setAggressive(gone, true);
        assertTrue(((Mob) serverOf(gone)).isAggressive());
    }

    Object serverOf(Entity e) {
        return org.domi.furnace.api.internal.Internals.get() == null ? null
                : ((org.domi.furnace.server.plugin.EntityHandle) ((CraftEntity) e.getBukkitEntity()).furnaceHandle()).removedServerEntity();
    }

    /** 전역 스레드(틱 스레드)가 그 엔티티의 region 이 아니면 교착을 피해 ThreadOwnershipException — NmsEntityOwner 와 같은 규칙. */
    @Test
    void tickThreadOfAnotherRegionIsRefused() {
        RuntimeException e = server.onGlobal(() -> {
            try {
                EntityCorePorts.Mob$hasRestriction(pig);
                return null;
            } catch (RuntimeException x) {
                return x;
            }
        });
        assertTrue(e instanceof ThreadOwnershipException, "expected ThreadOwnershipException, got " + e);
        assertTrue(e.getMessage().contains("Mob#hasRestriction"), e.getMessage());
    }

    /** 그 줄의 서버 클래스가 아닌 엔티티(갑옷 거치대에 몹 줄)는 조용히 다른 동작을 돌리지 않고 UnsupportedNmsCall. */
    @Test
    void anotherEntityKindIsALoudError() {
        Entity stand = EntityType.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
        stand.setPos(new Vec3(at.x() + 1.5, at.y(), at.z() + 0.5));
        assertTrue(on(() -> level.addFreshEntity(stand, SpawnReason.CUSTOM)));
        UnsupportedNmsCall e = assertThrows(UnsupportedNmsCall.class, () -> on(() -> EntityCorePorts.Mob$hasRestriction(stand)));
        assertTrue(e.getMessage().contains("Mob#hasRestriction") && e.getMessage().contains("not a Mob"), e.getMessage());
    }

    /** 아직 월드에 없는 엔티티: detached 표시가 없는 줄(월드가 있어야 하는 것)은 정직하게 UnsupportedNmsCall. 표시가 있는 줄은 {@code NmsDetachedPortsTest}. */
    @Test
    void detachedEntityIsALoudErrorOnWorldLines() {
        Entity fresh = EntityType.PIG.create(level, EntitySpawnReason.COMMAND);
        UnsupportedNmsCall e = assertThrows(UnsupportedNmsCall.class, () -> EntityCorePorts.Entity$getOnPos(fresh));
        assertTrue(e.getMessage().contains("not in a world"), e.getMessage());
    }

    @Test
    void notAnEntityIsALoudError() {
        assertThrows(UnsupportedNmsCall.class, () -> EntityCorePorts.Mob$hasRestriction(new Object()));
        assertThrows(NullPointerException.class, () -> EntityCorePorts.Mob$hasRestriction(null));
    }
}
