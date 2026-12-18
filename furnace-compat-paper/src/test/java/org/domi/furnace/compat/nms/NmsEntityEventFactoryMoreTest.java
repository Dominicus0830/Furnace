package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.event.EventPriority;
import org.bukkit.plugin.RegisteredListener;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper CraftEventFactory 의 덩어리 2 — 넉백(Bukkit 이벤트 → Paper 이벤트 순서·취소 이어받기), 경험치 대기·폭발 준비·일반 callEvent·노트 연주. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsEntityEventFactoryMoreTest {

    FurnaceTestServer server;
    ServerLevel level;
    ServerPlayer player;
    CraftPlayer craft;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.start();
        Bukkit.setServer(CraftServer.INSTANCE);
        var tp = server.join("Knocked");
        server.tick(3);
        craft = (CraftPlayer) Compat.player(tp.player());
        player = craft.getHandle();
        level = ((CraftWorld) craft.getWorld()).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void knockbackRunsBukkitEventThenPaperEventAndCarriesCancel() {
        List<String> order = new ArrayList<>();
        var rl = new RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> {
            order.add(e.getClass().getSimpleName());
            if (e instanceof org.bukkit.event.entity.EntityKnockbackEvent k) k.setCancelled(true);
        }, EventPriority.NORMAL, NmsBlockPlaceTest.fakePlugin(), false);
        org.bukkit.event.entity.EntityKnockbackEvent.getHandlerList().register(rl);
        io.papermc.paper.event.entity.EntityKnockbackEvent.getHandlerList().register(rl);
        try {
            var result = CraftEventFactory.callEntityKnockbackEvent(craft, null, null, io.papermc.paper.event.entity.EntityKnockbackEvent.Cause.EXPLOSION, 0.5,
                    new net.minecraft.world.phys.Vec3(0.25, 0.5, 0));
            assertEquals(List.of("EntityKnockbackEvent", "EntityKnockbackEvent"), order);
            assertTrue(result.isCancelled());
            assertEquals(0.25, result.getKnockback().getX(), 1e-9);
        } finally {
            org.bukkit.event.entity.EntityKnockbackEvent.getHandlerList().unregister(rl);
            io.papermc.paper.event.entity.EntityKnockbackEvent.getHandlerList().unregister(rl);
        }
    }

    @Test
    void smallEventsReachListeners() {
        var cooldown = CraftEventFactory.callPlayerXpCooldownEvent(player, 7, org.bukkit.event.player.PlayerExpCooldownChangeEvent.ChangeReason.PICKUP_ORB);
        assertEquals(7, cooldown.getNewCooldown());
        var prime = CraftEventFactory.callExplosionPrimeEvent(player, 3f, true);
        assertEquals(3f, prime.getRadius());
        assertTrue(prime.getFire());
        var event = new org.bukkit.event.player.PlayerExpCooldownChangeEvent(craft, 1, org.bukkit.event.player.PlayerExpCooldownChangeEvent.ChangeReason.PLUGIN);
        assertSame(event, CraftEventFactory.callEvent(event));
        var note = CraftEventFactory.callNotePlayEvent(level, net.minecraft.core.BlockPos.ZERO, net.minecraft.world.level.block.state.properties.NoteBlockInstrument.HARP, 5);
        assertEquals(5, note.getNote().getId());
        assertNotNull(note.getBlock());
    }
}
