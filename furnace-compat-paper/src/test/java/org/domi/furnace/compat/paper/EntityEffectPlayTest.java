package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.EntityEffect;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** Entity.playEffect: Paper EntityEffect 상수 번호·적용 대상, 월드 엔티티와 플레이어에서 던지지 않는다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EntityEffectPlayTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void constantsMatchPaper() {
        assertEquals(2, EntityEffect.HURT.getData());
        assertEquals(3, EntityEffect.DEATH.getData());
        assertEquals(35, EntityEffect.TOTEM_RESURRECT.getData());
        assertEquals(org.bukkit.entity.Wolf.class, EntityEffect.WOLF_SHAKE.getApplicable());
    }

    @Test
    void playsOnWorldEntityAndPlayer() {
        var tp = server.join("Fx");
        server.tick(3);
        var p = (org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player());
        var loc = tp.player().location();
        var at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 3);
        var w = p.getWorld();
        var z = server.onRegion(at, () -> w.spawnEntity(new org.bukkit.Location(w, at.x() + 0.5, at.y(), at.z() + 0.5), org.bukkit.entity.EntityType.ZOMBIE));
        server.onRegion(at, () -> { z.playEffect(EntityEffect.HURT); return null; });
        assertDoesNotThrow(() -> p.playEffect(EntityEffect.HURT));
        assertThrows(IllegalArgumentException.class, () -> p.playEffect(null));
    }
}
