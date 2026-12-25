package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.domi.furnace.api.event.EventPriority;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.packet.clientbound.ClientboundPlayerPositionPacket.Relative;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** NMS {@code ServerGamePacketListenerImpl.teleport} 가족 — Paper 몸통(이벤트·setTo·취소·상대 축)대로 서버에 이어진다. */
class NmsConnectionTeleportTest {

    @Test
    void teleportFamilyFollowsPaper() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(org.domi.furnace.compat.CompatTestPlugin.class).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            var tp = server.join("Nms");
            server.awaitPlayersTicking();   // 부하가 크면 정해진 틱 안에 region 에 안 붙어 텔레포트가 아직 적용되지 않는다
            ServerPlayer handle = ((CraftPlayer) Bukkit.getPlayer("Nms")).getHandle();
            var conn = handle.connection;
            var cp = (CraftPlayer) Bukkit.getPlayer("Nms");
            var plugin = server.plugin(org.domi.furnace.compat.CompatTestPlugin.class);
            var events = new AtomicInteger();
            var mode = new String[] {"none"};
            var sub = server.api().events().subscribe(plugin, org.domi.furnace.api.event.player.PlayerTeleportEvent.class, EventPriority.HIGH, false, e -> {
                events.incrementAndGet();
                if ("cancel".equals(mode[0])) e.setCancelled(true);
                if ("setTo".equals(mode[0])) e.to(new org.domi.furnace.api.world.Location(e.to().world(), 12.5, 70.0, 12.5, 0f, 0f));
            });
            double x0 = cp.getLocation().getX(), y0 = cp.getLocation().getY(), z0 = cp.getLocation().getZ();

            // 상대 축(X·Z): 서버 위치는 지금 값에 더하고 클라이언트에는 변위와 X·Z 깃발만
            tp.clearReceived();
            assertTrue(conn.teleport(new net.minecraft.world.entity.PositionMoveRotation(new net.minecraft.world.phys.Vec3(2.0, y0 + 4.0, 3.0), net.minecraft.world.phys.Vec3.ZERO, 20f, 5f), EnumSet.of(net.minecraft.world.entity.Relative.X, net.minecraft.world.entity.Relative.Z), TeleportCause.PLUGIN));
            tp.flushReceived();   // 텔레포트는 연결의 이벤트 루프가 적용한다 — 그 뒤에 틱
            server.tick(2);
            tp.flushReceived();
            var pk = tp.received(PacketTypes.Clientbound.PLAYER_POSITION).stream().filter(q -> q.x() == 2.0).findFirst().orElseThrow();
            assertEquals(EnumSet.of(Relative.X, Relative.Z), pk.relative());
            assertEquals(3.0, pk.z(), 1e-9);
            assertEquals(x0 + 2.0, cp.getLocation().getX(), 1e-6);
            assertEquals(z0 + 3.0, cp.getLocation().getZ(), 1e-6);
            assertEquals(y0 + 4.0, cp.getLocation().getY(), 1e-6);
            assertEquals(1, events.get());

            // 처리기가 setTo 로 바꾸면 그 자리로
            mode[0] = "setTo";
            assertTrue(conn.teleport(40.5, 90.0, 40.5, 0f, 0f, TeleportCause.COMMAND));
            tp.flushReceived();   // 텔레포트는 연결의 이벤트 루프가 적용한다 — 그 뒤에 틱
            server.tick(2);
            assertEquals(12.5, cp.getLocation().getX(), 1e-6);
            assertEquals(70.0, cp.getLocation().getY(), 1e-6);

            // 취소: false 를 돌려주고 출발 자리로 보정 텔레포트
            mode[0] = "cancel";
            assertFalse(conn.teleport(60.5, 95.0, 60.5, 0f, 0f, TeleportCause.COMMAND));
            tp.flushReceived();   // 텔레포트는 연결의 이벤트 루프가 적용한다 — 그 뒤에 틱
            server.tick(2);
            assertEquals(12.5, cp.getLocation().getX(), 1e-6);

            // 지금 자리와 같으면 이벤트 없이 보정만 하고 true
            mode[0] = "none";
            int before = events.get();
            var here = cp.getLocation();
            assertTrue(conn.teleport(here.getX(), here.getY(), here.getZ(), here.getYaw(), here.getPitch(), TeleportCause.PLUGIN));
            assertEquals(before, events.get());

            // 이벤트 없는 두 판은 이벤트를 부르지 않는다(Location 판·internalTeleport), NaN 각도는 0
            conn.internalTeleport(new net.minecraft.world.entity.PositionMoveRotation(new net.minecraft.world.phys.Vec3(5.5, 66.0, 5.5), net.minecraft.world.phys.Vec3.ZERO, Float.NaN, Float.NaN), Set.of());
            tp.flushReceived();   // 텔레포트는 연결의 이벤트 루프가 적용한다 — 그 뒤에 틱
            server.tick(2);
            assertEquals(5.5, cp.getLocation().getX(), 1e-6);
            assertEquals(before, events.get());

            // 도착 속도와 속도 쪽 상대 깃발이 클라이언트까지 간다
            tp.clearReceived();
            conn.internalTeleport(new net.minecraft.world.entity.PositionMoveRotation(new net.minecraft.world.phys.Vec3(6.5, 66.0, 6.5), new net.minecraft.world.phys.Vec3(0.25, 0.5, -0.75), 0f, 0f),
                    EnumSet.of(net.minecraft.world.entity.Relative.DELTA_X, net.minecraft.world.entity.Relative.ROTATE_DELTA));
            tp.flushReceived();
            server.tick(2);
            tp.flushReceived();
            pk = tp.received(PacketTypes.Clientbound.PLAYER_POSITION).stream().filter(q -> q.x() == 6.5).findFirst().orElseThrow();
            assertEquals(EnumSet.of(Relative.DELTA_X, Relative.ROTATE_DELTA), pk.relative());
            assertEquals(0.25, pk.deltaX());
            assertEquals(0.5, pk.deltaY());
            assertEquals(-0.75, pk.deltaZ());

            // ServerPlayer.teleport(전이): 처리기가 두면 전이 그대로, 옮기면 그 자리에 속도 0, 취소면 null
            var level = handle.serverLevel();
            var arrived = new AtomicInteger();
            var go = new net.minecraft.world.level.portal.TeleportTransition(level, new net.minecraft.world.phys.Vec3(1.0, 67.0, 8.5),
                    new net.minecraft.world.phys.Vec3(0.0, 0.5, 0.0), 0f, 0f, false, false, EnumSet.of(net.minecraft.world.entity.Relative.X),
                    e -> arrived.incrementAndGet(), TeleportCause.PLUGIN);
            tp.clearReceived();
            assertSame(handle, handle.teleport(go));
            tp.flushReceived();
            server.tick(2);
            tp.flushReceived();
            pk = tp.received(PacketTypes.Clientbound.PLAYER_POSITION).stream().filter(q -> q.y() == 67.0).findFirst().orElseThrow();
            assertEquals(EnumSet.of(Relative.X), pk.relative());
            assertEquals(0.5, pk.deltaY());
            assertEquals(7.5, cp.getLocation().getX(), 1e-6);
            assertEquals(before + 1, events.get());
            mode[0] = "setTo";
            tp.clearReceived();
            assertSame(handle, handle.teleport(go));
            tp.flushReceived();
            server.tick(2);
            tp.flushReceived();
            pk = tp.received(PacketTypes.Clientbound.PLAYER_POSITION).stream().filter(q -> q.y() == 70.0).findFirst().orElseThrow();
            assertEquals(Set.of(), pk.relative());
            assertEquals(0.0, pk.deltaY());
            mode[0] = "cancel";
            assertNull(handle.teleport(go));
            assertEquals(2, arrived.get(), "도착 뒤 처리는 옮긴 때만");
            sub.unsubscribe();
        }
    }
}
