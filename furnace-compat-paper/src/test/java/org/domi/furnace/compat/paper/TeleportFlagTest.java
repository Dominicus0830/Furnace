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

    /** Paper 1.20.1 CraftPlayer#teleport: 상대 깃발을 줘도 값은 목적지이고, 이벤트에는 깃발이 실리지 않는다. */
    @Test
    void relativeFlagsKeepTheDestinationAndAreNotInTheEvent() {
        var flagsSeen = new java.util.concurrent.CopyOnWriteArrayList<Integer>();
        server.api().events().subscribe(server.plugin(org.domi.furnace.compat.CompatTestPlugin.class), org.domi.furnace.api.event.player.PlayerTeleportEvent.class,
                org.domi.furnace.api.event.EventPriority.NORMAL, false, e -> flagsSeen.add(e.relativeFlags()));
        var to = p.getLocation().add(2.0, 0.0, 1.0);
        assertTrue(p.teleport(to, PlayerTeleportEvent.TeleportCause.PLUGIN, TeleportFlag.Relative.X, TeleportFlag.Relative.Y, TeleportFlag.Relative.Z));
        server.tick(2);
        assertEquals(to.getX(), p.getLocation().getX(), 1e-6);
        assertEquals(to.getY(), p.getLocation().getY(), 1e-6);
        assertEquals(to.getZ(), p.getLocation().getZ(), 1e-6);
        assertEquals(java.util.List.of(0), flagsSeen);
        assertEquals(java.util.Set.of(TeleportFlag.Relative.X, TeleportFlag.Relative.Y), Mappings.relativeFlagSet(
                org.domi.furnace.api.entity.Entity.TP_RELATIVE_X | org.domi.furnace.api.entity.Entity.TP_RELATIVE_Y));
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
    void relativeAxesGoToClientAsPerAxisFlags() {
        tpl.clearReceived();
        double x0 = p.getLocation().getX(), y0 = p.getLocation().getY(), z0 = p.getLocation().getZ();
        assertTrue(p.teleport(new Location(w, x0 + 2.0, y0 + 5.0, z0 + 1.0, 30f, 10f), PlayerTeleportEvent.TeleportCause.PLUGIN, TeleportFlag.Relative.X, TeleportFlag.Relative.Z));
        server.tick(2);
        tpl.flushReceived();
        var pk = tpl.received(org.domi.furnace.api.packet.PacketTypes.Clientbound.PLAYER_POSITION).stream()
                .filter(q -> Math.abs(q.x() - 2.0) < 1e-9).findFirst().orElseThrow();   // 지금 값과의 차이
        assertEquals(1.0, pk.z(), 1e-9);
        assertEquals(java.util.EnumSet.of(org.domi.furnace.api.packet.clientbound.ClientboundPlayerPositionPacket.Relative.X,
                org.domi.furnace.api.packet.clientbound.ClientboundPlayerPositionPacket.Relative.Z), pk.relative(), "X·Z 만 상대, Y·회전은 절대");
        assertEquals(y0 + 5.0, pk.y(), 1e-6);
        assertEquals(30f, pk.yRot());
        assertEquals(x0 + 2.0, p.getLocation().getX(), 1e-6);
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
