package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Supplier;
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
import org.domi.furnace.compat.nms.port.Peers;
import org.domi.furnace.api.internal.port.PortBridges;
import org.domi.furnace.api.internal.port.EntityAiPort;
import org.domi.furnace.compat.nms.port.gen.EntityAiPorts;
import org.domi.furnace.compat.paper.Compat;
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
class PortBridgeChildTest {

    FurnaceTestServer server;
    ServerLevel level;
    BlockPos at;
    Entity pig;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("ChildPorter");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 2, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 2);
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
        pig = EntityType.PIG.create(level);
        pigStatic = pig;
        pig.setPos(new Vec3(at.x() + 0.5, at.y(), at.z() + 0.5));
        assertTrue(on(() -> level.addFreshEntity(pig, SpawnReason.CUSTOM)));
        server.tick(2);
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    org.domi.furnace.server.entity.Mob serverPig() {
        return on(() -> org.domi.furnace.api.internal.Internals.get().entityNow(((CraftEntity) pig.getBukkitEntity()).furnaceHandle(), org.domi.furnace.server.entity.Mob.class));
    }

    static final String FAKE = "org.domi.furnace.compat.nms.port.fake.";

    EntityAiPort bridge() { return PortBridges.get(EntityAiPort.class); }

    org.domi.furnace.api.entity.Entity handle() { return ((CraftEntity) pig.getBukkitEntity()).furnaceHandle(); }

    /** 전체 껍데기 jar 가 없는 시험 클래스패스라 같은 모양의 시험 클래스(fake 꾸러미)로 규칙을 본다. 실제 껍데기 모양은 fullShellsTest 가 본다. */
    Object shell(String nms, String serverSimple) { return Peers.childShell(pig, "test", FAKE + nms, serverSimple); }

    @Test
    void serverNamesTheChildAndTheShellIsCachedAndBound() {
        assertEquals("GroundPathNavigation", on(() -> bridge().mob$getNavigation(handle())));
        var a = shell("PathNavigation", "GroundPathNavigation");
        assertSame(a, shell("PathNavigation", "GroundPathNavigation"));
        assertTrue(Peers.isBound(a));
    }

    @Test
    void boundChildReadsAndWritesTheServerObject() {
        var s = serverPig();
        var nav = shell("PathNavigation", "GroundPathNavigation");
        on(() -> {
            EntityAiPorts.PathNavigation$setSpeedModifier(nav, 0.75);
            EntityAiPorts.PathNavigation$setCanFloat(nav, true);
            return null;
        });
        assertTrue(on(() -> s.getNavigation().canFloat()));
        assertTrue(on(() -> EntityAiPorts.PathNavigation$canFloat(nav)));
        assertEquals(on(() -> s.getNavigation().isDone()), on(() -> EntityAiPorts.PathNavigation$isDone(nav)));
        on(() -> {
            EntityAiPorts.PathNavigation$stop(nav);
            return null;
        });
        assertTrue(on(() -> EntityAiPorts.PathNavigation$isDone(nav)));
    }

    /** 몹이 돌려준 것이 아닌(할당만 한) 제어 객체는 서버 객체와 짝이 없다 — 서버 값으로 대신 답하지 않고 정직하게 거절. */
    @Test
    void unboundChildIsALoudError() throws Exception {
        var fresh = unsafeAllocate(Class.forName(FAKE + "MoveControl"));
        assertFalse(Peers.isBound(fresh));
        UnsupportedNmsCall e = assertThrows(UnsupportedNmsCall.class, () -> on(() -> EntityAiPorts.MoveControl$hasWanted(fresh)));
        assertTrue(e.getMessage().contains("not handed out"), e.getMessage());
    }

    static Object unsafeAllocate(Class<?> k) throws Exception {
        var f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        var u = (sun.misc.Unsafe) f.get(null);
        var o = u.allocateInstance(k);
        var m = k.getDeclaredField("mob");
        m.setAccessible(true);
        m.set(o, pig0());
        return o;
    }

    static Entity pigStatic;

    static Entity pig0() { return pigStatic; }

    @Test
    void shellForAMobNotInAWorldIsALoudError() {
        Entity loose = EntityType.PIG.create(level);
        assertThrows(UnsupportedNmsCall.class, () -> EntityAiPorts.Mob$getNavigation(loose));
    }

    @Test
    void nullAndForeignReceiversAreRefused() {
        assertThrows(NullPointerException.class, () -> EntityAiPorts.MoveControl$hasWanted(null));
        assertThrows(UnsupportedNmsCall.class, () -> EntityAiPorts.MoveControl$hasWanted("not a control"));
    }

    @Test
    void tickThreadOfAnotherRegionIsRefused() {
        var shell = shell("PathNavigation", "GroundPathNavigation");
        RuntimeException e = server.onGlobal(() -> {
            try {
                EntityAiPorts.PathNavigation$isDone(shell);
                return null;
            } catch (RuntimeException x) {
                return x;
            }
        });
        assertTrue(e instanceof ThreadOwnershipException, String.valueOf(e));
    }
}
