package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

    /**
     * 껍데기 제어·내비게이션 클래스는 전체 껍데기 jar(서명표 필요)에만 있어 일반 시험 클래스패스에 없다. 받는 쪽 짝 찾기는 바닐라 제어·내비게이션이 다 쓰는
     * {@code mob} 필드만 읽으므로 같은 모양의 시험 객체로 규칙(묶임·몹 찾기·서버 객체 라우팅)을 시험한다. 실제 껍데기에서의 모양은 fullShellsTest 가 올려 본다.
     */
    static final class FakeControl {
        protected final net.minecraft.world.entity.Mob mob;

        FakeControl(Entity mob) { this.mob = (net.minecraft.world.entity.Mob) mob; }
    }

    FakeControl moveControl() { return new FakeControl(pig); }

    @Test
    void boundChildReadsAndWritesTheServerObject() {
        var s = serverPig();
        var shell = Peers.bindChild(moveControl());
        on(() -> {
            s.getMoveControl().setWantedPosition(at.x() + 3.5, at.y(), at.z() + 0.5, 1.25);
            return null;
        });
        assertEquals(on(() -> s.getMoveControl().hasWanted()), on(() -> EntityAiPorts.MoveControl$hasWanted(shell)));
        assertTrue(on(() -> EntityAiPorts.MoveControl$hasWanted(shell)));
        assertEquals(at.x() + 3.5, on(() -> EntityAiPorts.MoveControl$getWantedX(shell)), 0.0);
        assertEquals(1.25, on(() -> EntityAiPorts.MoveControl$getSpeedModifier(shell)), 0.0);
        var nav = Peers.bindChild(new FakeControl(pig));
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
        assertEquals(on(() -> s.getNavigation().getMaxDistanceToWaypoint()), on(() -> EntityAiPorts.PathNavigation$getMaxDistanceToWaypoint(nav)), 0.0F);
    }

    /** new 로 만든(몹이 돌려준 것이 아닌) 제어 객체는 서버 객체와 짝이 없다 — 서버 값으로 대신 답하지 않고 정직하게 거절. */
    @Test
    void unboundChildIsALoudError() {
        var fresh = moveControl();
        UnsupportedNmsCall e = assertThrows(UnsupportedNmsCall.class, () -> on(() -> EntityAiPorts.MoveControl$hasWanted(fresh)));
        assertTrue(e.getMessage().contains("not handed out"), e.getMessage());
    }

    @Test
    void childOfAMobNotInAWorldIsALoudError() {
        Entity loose = EntityType.PIG.create(level);
        var shell = Peers.bindChild(new FakeControl(loose));
        assertThrows(UnsupportedNmsCall.class, () -> EntityAiPorts.MoveControl$hasWanted(shell));
    }

    @Test
    void nullAndForeignReceiversAreRefused() {
        assertThrows(NullPointerException.class, () -> EntityAiPorts.MoveControl$hasWanted(null));
        assertThrows(UnsupportedNmsCall.class, () -> EntityAiPorts.MoveControl$hasWanted("not a control"));
    }

    @Test
    void tickThreadOfAnotherRegionIsRefused() {
        var shell = Peers.bindChild(moveControl());
        RuntimeException e = server.onGlobal(() -> {
            try {
                EntityAiPorts.MoveControl$hasWanted(shell);
                return null;
            } catch (RuntimeException x) {
                return x;
            }
        });
        assertTrue(e instanceof ThreadOwnershipException, String.valueOf(e));
    }
}
