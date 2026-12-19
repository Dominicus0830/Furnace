package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.potion.PotionEffectType;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** 수요 순 작은 API 멤버: 명령 권한 메시지 Component·상태 효과 색·SimpleCommandMap.getCommands. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ApiGapSmallMembersTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void permissionMessageComponentRoundTrips() {
        Command c = new Command("x") {
            @Override
            public boolean execute(org.bukkit.command.CommandSender s, String l, String[] a) { return true; }
        };
        assertNull(c.permissionMessage());
        c.permissionMessage(Component.text("no"));
        assertEquals("no", c.getPermissionMessage());
        c.setPermissionMessage(null);
        assertNull(c.permissionMessage());
    }

    @Test
    void effectColorIsTheVanillaValue() {
        assertEquals(0x33EBFF, PotionEffectType.SPEED.getColor().asRGB());
    }

    @Test
    void visibleByDefaultRoundTrips() {
        var tp = server.join("Viewer");
        server.tick(3);
        var p = (org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player());
        var loc = tp.player().location();
        var at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 3);
        var w = p.getWorld();
        var z = server.onRegion(at, () -> w.spawnEntity(new org.bukkit.Location(w, at.x() + 0.5, at.y(), at.z() + 0.5), org.bukkit.entity.EntityType.ZOMBIE));
        assertTrue(server.onRegion(at, z::isVisibleByDefault));
        server.onRegion(at, () -> { z.setVisibleByDefault(false); return null; });
        assertFalse(server.onRegion(at, z::isVisibleByDefault));
        server.onRegion(at, () -> { z.setVisibleByDefault(true); return null; });
        assertTrue(server.onRegion(at, z::isVisibleByDefault));
    }
}
