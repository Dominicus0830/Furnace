package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Firework;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** Paper CraftFirework: 날아온 틱·터질 틱·터짐 여부·붙은 플레이어·각도 발사·아이템. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FireworkRocketMembersTest {

    FurnaceTestServer server;
    org.bukkit.craftbukkit.entity.CraftPlayer p;
    org.domi.furnace.api.world.BlockPos at;
    org.bukkit.World w;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        var tp = server.join("Rocket");
        server.tick(3);
        p = (org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player());
        var loc = tp.player().location();
        at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 3);
        w = p.getWorld();
    }

    @AfterAll
    void stop() { server.close(); }

    private <T> T on(java.util.function.Supplier<T> s) { return server.onRegion(at, s); }

    @Test
    void lifeCountersAndDetonation() {
        Firework fw = (Firework) on(() -> w.spawnEntity(new Location(w, at.x() + 0.5, at.y(), at.z() + 0.5), EntityType.FIREWORK_ROCKET));
        assertTrue(on(() -> fw.getMaxLife()) > 0);
        assertFalse(on(fw::isDetonated));
        assertTrue(on(() -> fw.setMaxLife(40)));
        assertEquals(40, on(fw::getTicksToDetonate));
        on(() -> { fw.setTicksFlown(5); return null; });
        assertEquals(5, on(fw::getLife));
        assertThrows(IllegalArgumentException.class, () -> on(() -> fw.setLife(-1)));
        assertThrows(IllegalArgumentException.class, () -> on(() -> fw.setMaxLife(0)));
        assertTrue(on(() -> fw.setLife(0)));
        assertFalse(on(fw::isShotAtAngle));
        on(() -> { fw.setShotAtAngle(true); return null; });
        assertTrue(on(fw::isShotAtAngle));
        on(() -> { fw.detonate(); return null; });
        assertTrue(on(fw::isDetonated));
        assertFalse(on(() -> fw.setLife(1)), "터진 뒤에는 바꿀 수 없다(Paper)");
    }

    @Test
    void attachToPlayerAndItem() {
        Firework fw = (Firework) on(() -> w.spawnEntity(new Location(w, at.x() + 0.5, at.y(), at.z() + 0.5), EntityType.FIREWORK_ROCKET));
        assertNull(on(fw::getAttachedTo));
        assertTrue(on(() -> fw.setAttachedTo(p)));
        assertEquals(p.getUniqueId(), on(() -> fw.getAttachedTo().getUniqueId()));
        assertTrue(on(() -> fw.setAttachedTo(null)));
        assertNull(on(fw::getAttachedTo));
        assertEquals(org.bukkit.Material.FIREWORK_ROCKET, on(() -> fw.getItem().getType()));
        on(() -> { fw.setItem(null); return null; });
        assertEquals(org.bukkit.Material.FIREWORK_ROCKET, on(() -> fw.getItem().getType()));
    }
}
