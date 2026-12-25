package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import io.papermc.paper.entity.TeleportFlag;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** Entity.teleport(loc, cause, TeleportFlag...) — Paper CraftEntity·CraftPlayer 규칙. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TeleportFlagTest {

    FurnaceTestServer server;
    org.bukkit.craftbukkit.entity.CraftPlayer p;
    org.domi.furnace.api.world.BlockPos at;
    org.bukkit.World w;
    org.domi.furnace.test.TestPlayer tpl;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(org.domi.furnace.compat.CompatTestPlugin.class).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        var tp = server.join("Flag");
        tpl = tp;
        server.tick(3);
        p = (org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player());
        var loc = tp.player().location();
        at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 3);
        w = p.getWorld();
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void relativeFlagsKeepVelocityNotPosition() {
        var flagsSeen = new java.util.concurrent.CopyOnWriteArrayList<Integer>();
        server.api().events().subscribe(server.plugin(org.domi.furnace.compat.CompatTestPlugin.class), org.domi.furnace.api.event.player.PlayerTeleportEvent.class,
                org.domi.furnace.api.event.EventPriority.NORMAL, false, e -> flagsSeen.add(e.relativeFlags()));
        double y0 = p.getLocation().getY();
        // 옛 이름 X·Y 도 이 판에서는 속도 축이라 자리는 절대값이다
        assertTrue(p.teleport(new Location(w, 2.0, y0, 3.0), PlayerTeleportEvent.TeleportCause.PLUGIN, TeleportFlag.Relative.X, TeleportFlag.Relative.VELOCITY_ROTATION));
        server.tick(2);
        assertEquals(2.0, p.getLocation().getX(), 1e-6);
        assertEquals(y0, p.getLocation().getY(), 1e-6);
        assertFalse(flagsSeen.isEmpty());
        int bits = flagsSeen.get(flagsSeen.size() - 1);
        assertEquals(org.domi.furnace.api.entity.Entity.TP_RELATIVE_VELOCITY_X | org.domi.furnace.api.entity.Entity.TP_RELATIVE_VELOCITY_ROTATION, bits);
        assertEquals(java.util.Set.of(TeleportFlag.Relative.VELOCITY_X, TeleportFlag.Relative.VELOCITY_ROTATION), Mappings.relativeFlagSet(bits));
    }

    @Test
    void vehicleWithPassengerNeedsRetainPassengers() {
        var pig = server.onRegion(at, () -> w.spawnEntity(new Location(w, at.x() + 0.5, at.y(), at.z() + 0.5), EntityType.PIG));
        var zombie = server.onRegion(at, () -> w.spawnEntity(new Location(w, at.x() + 0.5, at.y(), at.z() + 0.5), EntityType.ZOMBIE));
        assertTrue(server.onRegion(at, () -> pig.addPassenger(zombie)));
        Location to = new Location(w, at.x() + 5.5, at.y(), at.z() + 0.5);
        assertFalse(server.onRegion(at, () -> pig.teleport(to, PlayerTeleportEvent.TeleportCause.PLUGIN)), "승객이 있으면 Paper 는 false");
        assertTrue(server.onRegion(at, () -> pig.teleport(to, PlayerTeleportEvent.TeleportCause.PLUGIN, TeleportFlag.EntityState.RETAIN_PASSENGERS)));
        assertEquals(to.getX(), server.onRegion(at, () -> pig.getLocation().getX()), 1e-6);
    }

    @Test
    void retainVehicleKeepsTheRide() {
        var pig = server.onRegion(at, () -> w.spawnEntity(new Location(w, at.x() + 0.5, at.y(), at.z() + 0.5), EntityType.PIG));
        var zombie = server.onRegion(at, () -> w.spawnEntity(new Location(w, at.x() + 0.5, at.y(), at.z() + 0.5), EntityType.ZOMBIE));
        assertTrue(server.onRegion(at, () -> pig.addPassenger(zombie)));
        Location to = new Location(w, at.x() + 2.5, at.y(), at.z() + 0.5);
        assertTrue(server.onRegion(at, () -> zombie.teleport(to, PlayerTeleportEvent.TeleportCause.PLUGIN, TeleportFlag.EntityState.RETAIN_VEHICLE)));
        assertNotNull(server.onRegion(at, zombie::getVehicle));
        assertTrue(server.onRegion(at, () -> zombie.teleport(to, PlayerTeleportEvent.TeleportCause.PLUGIN)));
        assertNull(server.onRegion(at, zombie::getVehicle));
    }

    @Test
    void velocityAxesGoToClientAsPerAxisFlags() {
        tpl.clearReceived();
        double y0 = p.getLocation().getY();
        assertTrue(p.teleport(new Location(w, 4.0, y0 + 5.0, 1.0, 30f, 10f), PlayerTeleportEvent.TeleportCause.PLUGIN, TeleportFlag.Relative.VELOCITY_X, TeleportFlag.Relative.VELOCITY_Z));
        server.tick(2);
        tpl.flushReceived();
        var pk = tpl.received(org.domi.furnace.api.packet.PacketTypes.Clientbound.PLAYER_POSITION).stream()
                .filter(q -> q.x() == 4.0).findFirst().orElseThrow();
        assertEquals(java.util.EnumSet.of(org.domi.furnace.api.packet.clientbound.ClientboundPlayerPositionPacket.Relative.DELTA_X,
                org.domi.furnace.api.packet.clientbound.ClientboundPlayerPositionPacket.Relative.DELTA_Z), pk.relative(), "X·Z 속도만 잇고 자리·회전은 절대");
        assertEquals(y0 + 5.0, pk.y(), 1e-6);
        assertEquals(30f, pk.yRot());
        assertEquals(4.0, p.getLocation().getX(), 1e-6);
        assertEquals(y0 + 5.0, p.getLocation().getY(), 1e-6);
    }

    @Test
    void handlerSetToDecidesDestination() {
        var sub = server.api().events().subscribe(server.plugin(org.domi.furnace.compat.CompatTestPlugin.class), org.domi.furnace.api.event.player.PlayerTeleportEvent.class,
                org.domi.furnace.api.event.EventPriority.HIGH, false, e -> {
                    if ("COMMAND".equals(e.cause())) e.to(new org.domi.furnace.api.world.Location(e.to().world(), 10.5, 70.0, 10.5, 0f, 0f));
                });
        assertTrue(p.teleport(new Location(w, 50.5, 80.0, 50.5), PlayerTeleportEvent.TeleportCause.COMMAND));
        server.tick(2);
        assertEquals(10.5, p.getLocation().getX(), 1e-6);
        assertEquals(70.0, p.getLocation().getY(), 1e-6);
    }

    @Test
    void bukkitTeleportEventAcceptsSetTo() {
        var ev = new PlayerTeleportEvent(p, new Location(w, 0, 0, 0), new Location(w, 1, 1, 1), PlayerTeleportEvent.TeleportCause.PLUGIN);
        ev.setTo(new Location(w, 5, 6, 7));
        assertEquals(5.0, ev.getTo().getX());
        var mv = new org.bukkit.event.player.PlayerMoveEvent(p, new Location(w, 0, 0, 0), new Location(w, 1, 1, 1));
        mv.setTo(new Location(w, 2, 2, 2));
        assertEquals(2.0, mv.getTo().getX());
    }

    @Test
    void moveEventSetToTeleportsThere() {
        var sub = server.api().events().subscribe(server.plugin(org.domi.furnace.compat.CompatTestPlugin.class), org.domi.furnace.api.event.player.PlayerMoveEvent.class,
                org.domi.furnace.api.event.EventPriority.HIGH, false, e -> e.to(new org.domi.furnace.api.world.Location(e.to().world(), 30.5, e.to().y(), 30.5, 0f, 0f)));
        var loc = p.getLocation();
        tpl.moveTo(loc.getX() + 3.0, loc.getY(), loc.getZ(), true);
        server.tick(4);
        assertEquals(30.5, p.getLocation().getX(), 1e-6, "setTo 로 바꾼 자리로 텔레포트");
        sub.unsubscribe();
    }
}
