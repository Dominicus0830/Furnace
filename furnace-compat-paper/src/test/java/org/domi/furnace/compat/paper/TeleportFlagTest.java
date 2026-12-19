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

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(org.domi.furnace.compat.CompatTestPlugin.class).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        var tp = server.join("Flag");
        server.tick(3);
        p = (org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player());
        var loc = tp.player().location();
        at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 3);
        w = p.getWorld();
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void relativeFlagsAddToCurrentPositionAndShowInEvent() {
        var flagsSeen = new java.util.concurrent.CopyOnWriteArrayList<Integer>();
        server.api().events().subscribe(server.plugin(org.domi.furnace.compat.CompatTestPlugin.class), org.domi.furnace.api.event.player.PlayerTeleportEvent.class,
                org.domi.furnace.api.event.EventPriority.NORMAL, false, e -> flagsSeen.add(e.relativeFlags()));
        double x0 = p.getLocation().getX();
        double y0 = p.getLocation().getY();
        assertTrue(p.teleport(new Location(w, 2.0, 0.0, 0.0), PlayerTeleportEvent.TeleportCause.PLUGIN, TeleportFlag.Relative.X, TeleportFlag.Relative.Y, TeleportFlag.Relative.Z));
        server.tick(2);
        assertEquals(x0 + 2.0, p.getLocation().getX(), 1e-6);
        assertEquals(y0, p.getLocation().getY(), 1e-6);
        assertFalse(flagsSeen.isEmpty());
        int bits = flagsSeen.get(flagsSeen.size() - 1);
        assertEquals(org.domi.furnace.api.entity.Entity.TP_RELATIVE_X | org.domi.furnace.api.entity.Entity.TP_RELATIVE_Y | org.domi.furnace.api.entity.Entity.TP_RELATIVE_Z, bits);
        assertEquals(java.util.Set.of(TeleportFlag.Relative.X, TeleportFlag.Relative.Y, TeleportFlag.Relative.Z), Mappings.relativeFlagSet(bits));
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
}
