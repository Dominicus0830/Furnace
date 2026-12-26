package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Explosion;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper CraftEventFactory 의 폭발·교배 이벤트와 CraftExplosionResult 매핑(KEEP·DESTROY·DESTROY_WITH_DECAY·TRIGGER_BLOCK). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsEntityEventFactoryBlastTest {

    FurnaceTestServer server;
    ServerPlayer player;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.start();
        Bukkit.setServer(CraftServer.INSTANCE);
        var tp = server.join("Blaster");
        server.tick(3);
        player = ((CraftPlayer) Compat.player(tp.player())).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void entityExplodeEventCarriesYield() {
        var event = CraftEventFactory.callEntityExplodeEvent(player, new java.util.ArrayList<>(), 0.5f, Explosion.BlockInteraction.DESTROY);
        assertEquals(0.5f, event.getYield());
        assertSame(player.getBukkitEntity(), event.getEntity());
        assertEquals(List.of(), event.blockList());
    }
}
