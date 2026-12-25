package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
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

/** 이식 줄의 {@code players} 표시: {@code Entity}·{@code LivingEntity} 메서드를 접속한 플레이어에게 불러도 거절되지 않고 서버 플레이어 값이 나온다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PortBridgePlayerReceiverTest {

    FurnaceTestServer server;
    ServerLevel level;
    BlockPos at;
    CraftPlayer bukkit;
    ServerPlayer player;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).gameRule("doMobSpawning", "false").plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("Receiver");
        server.awaitPlayersTicking();
        tp.sync();
        bukkit = (CraftPlayer) Compat.player(tp.player());
        player = bukkit.getHandle();
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
        level = ((CraftWorld) bukkit.getWorld()).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    org.domi.furnace.server.entity.Player serverPlayer() {
        return org.domi.furnace.api.internal.Internals.get().entityNow(bukkit.furnaceHandle(), org.domi.furnace.server.entity.Player.class);
    }

    @Test
    void readsMatchTheServerPlayer() {
        on(() -> {
            var p = serverPlayer();
            assertEquals(new Vec3(p.x(), p.eyeY(), p.z()), EntityCorePorts.Entity$getEyePosition(player));
            assertEquals(p.motion().isInWater(), EntityCorePorts.Entity$isInWater(player));
            assertFalse(EntityCorePorts.Entity$isInvulnerable(player));
            assertFalse(EntityCorePorts.LivingEntity$isSleeping(player));
            assertFalse(EntityCorePorts.Entity$isVehicle(player));
            assertFalse(EntityCorePorts.LivingEntity$isDeadOrDying(player));
            assertNull(EntityCorePorts.Entity$getFirstPassenger(player));
            assertSame(player, EntityCorePorts.Entity$getRootVehicle(player));
            assertNull(EntityCorePorts.LivingEntity$getKillCredit(player));
            var look = EntityCorePorts.Entity$getViewVector(player, 1.0F);
            assertEquals(bukkit.getLocation().getDirection().getX(), look.x, 1.0E-4);
            assertEquals(bukkit.getLocation().getDirection().getZ(), look.z, 1.0E-4);
            return null;
        });
    }

    @Test
    void writesReachTheServerPlayer() {
        on(() -> {
            EntityCorePorts.Entity$setRemainingFireTicks(player, 40);
            assertEquals(40, bukkit.getFireTicks());
            assertEquals(40, EntityCorePorts.Entity$getRemainingFireTicks(player));
            EntityCorePorts.Entity$clearFire(player);
            assertEquals(0, bukkit.getFireTicks());
            EntityCorePorts.Entity$setInvulnerable(player, true);
            assertTrue(bukkit.isInvulnerable());
            EntityCorePorts.Entity$setInvulnerable(player, false);
            EntityCorePorts.Entity$setShiftKeyDown(player, true);
            assertTrue(bukkit.isSneaking());
            assertTrue(EntityCorePorts.Entity$isDiscrete(player));
            EntityCorePorts.Entity$setShiftKeyDown(player, false);
            EntityCorePorts.LivingEntity$skipDropExperience(player);
            assertTrue(EntityCorePorts.LivingEntity$wasExperienceConsumed(player));
            return null;
        });
    }

    /** 손 shim 의 깃발·칸 쓰기와 이어진 필드 읽기가 접속한 플레이어에게 된다. */
    @Test
    void handWrittenWritesAndFieldReadsReachTheServerPlayer() {
        on(() -> {
            player.setInvisible(true);
            assertTrue(bukkit.isInvisible());
            player.setInvisible(false);
            assertFalse(bukkit.isInvisible());
            player.setGlowingTag(true);
            assertTrue(bukkit.isGlowing());
            player.setGlowingTag(false);
            player.setTicksFrozen(30);
            assertEquals(30, bukkit.getFreezeTicks());
            player.setTicksFrozen(0);
            var p = serverPlayer();
            assertEquals(p.motion().oldX(), org.domi.furnace.compat.nms.NmsEntityServerFields.entityXOld(player));
            return null;
        });
    }

    /** {@code Entity}·{@code LivingEntity} 스텁을 플레이어에게 전부 불러 본다: 하나도 거절되지 않는다. */
    @Test
    void everyEntityStubAcceptsAPlayer() {
        Entity pig = EntityType.PIG.create(level, EntitySpawnReason.COMMAND);
        pig.setPos(new Vec3(at.x() + 1.5, at.y() + 1, at.z() + 0.5));
        assertTrue(on(() -> level.addFreshEntity(pig, SpawnReason.CUSTOM)));
        server.tick(1);
        Set<String> notFlagged = Set.of("Entity$distanceToSqr");   // 줄을 빼고 Paper 몸통 복사에 맡기는 다른 PR 의 몫
        List<String> refused = on(() -> {
            List<String> out = new ArrayList<>();
            for (Method m : EntityCorePorts.class.getMethods()) {
                String n = m.getName();
                if (!Modifier.isStatic(m.getModifiers()) || !(n.startsWith("Entity$") || n.startsWith("LivingEntity$")) || notFlagged.contains(n)) continue;
                Class<?>[] types = m.getParameterTypes();
                Object[] args = new Object[types.length];
                args[0] = player;
                for (int i = 1; i < types.length; i++) {
                    Class<?> t = types[i];
                    args[i] = n.equals("LivingEntity$setLastHurtByPlayer") ? player : t == boolean.class ? false : t == int.class ? 1 : t == float.class ? 1.0F : t == double.class ? 1.0 : pig;
                }
                try {
                    m.invoke(null, args);
                } catch (java.lang.reflect.InvocationTargetException e) {
                    out.add(n + ": " + e.getCause());
                } catch (ReflectiveOperationException e) {
                    out.add(n + ": " + e);
                }
            }
            return out;
        });
        assertEquals(List.of(), refused);
    }

    /** 자리·각도 쓰기는 Paper 처럼 서버 값만 바꾼다. */
    @Test
    void movementWritesReachTheServerPlayer() {
        on(() -> {
            var p = serverPlayer();
            double x = p.x(), y = p.y(), z = p.z();
            float yaw = p.yaw(), pitch = p.pitch();
            boolean ground = p.onGround();
            player.setPos(x + 0.25, y, z);
            assertEquals(x + 0.25, p.x());
            player.setPosRaw(x, y, z + 0.25);
            assertEquals(z + 0.25, p.z());
            player.setYRot(33.0F);
            player.setXRot(12.0F);
            assertEquals(33.0F, p.yaw());
            assertEquals(12.0F, p.pitch());
            player.setRot(45.0F, -10.0F);
            assertEquals(45.0F, p.yaw());
            player.setYHeadRot(5.0F);   // 거절하지 않는다(머리 각도 = 몸 각도)
            player.setOnGround(!ground);
            assertEquals(!ground, p.onGround());
            player.absMoveTo(x, y, z, 370.0F, 100.0F);
            assertEquals(10.0F, p.yaw(), 1.0E-4F);
            assertEquals(90.0F, p.pitch());
            assertEquals(x, p.motion().oldX());
            player.setPos(x, y, z);
            player.setYRot(yaw);
            player.setXRot(pitch);
            player.setOnGround(ground);
            player.teleportTo(x, y, z);
            return null;
        });
    }
}
