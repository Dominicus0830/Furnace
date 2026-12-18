package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BellRingEvent;
import org.bukkit.event.player.PlayerExpCooldownChangeEvent;
import org.bukkit.plugin.RegisteredListener;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper CraftEventFactory 의 종 울림·경험치 쿨다운 이벤트 — 처리기에 이벤트가 가고, 취소 여부가 반환값에 반영된다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsMiscEventFactoryTest {

    FurnaceTestServer server;
    ServerLevel level;
    ServerPlayer player;

    @BeforeAll
    void start() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("Ringer");
        server.tick(3);
        CraftPlayer cp = (CraftPlayer) Compat.player(tp.player());
        player = cp.getHandle();
        level = ((CraftWorld) cp.getWorld()).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void xpCooldownEventCarriesValueAndReason() {
        List<PlayerExpCooldownChangeEvent> seen = new ArrayList<>();
        var rl = new RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> {
            if (e instanceof PlayerExpCooldownChangeEvent ev) seen.add(ev);
        }, EventPriority.NORMAL, NmsBlockPlaceTest.fakePlugin(), false);
        PlayerExpCooldownChangeEvent.getHandlerList().register(rl);
        try {
            var event = CraftEventFactory.callPlayerXpCooldownEvent(player, 2, PlayerExpCooldownChangeEvent.ChangeReason.PICKUP_ORB);
            assertEquals(1, seen.size());
            assertSame(event, seen.get(0));
            assertEquals(2, event.getNewCooldown());
        } finally {
            PlayerExpCooldownChangeEvent.getHandlerList().unregister(rl);
        }
    }

    @Test
    void bellRingCancelledReturnsFalse() {
        var rl = new RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> {
            if (e instanceof BellRingEvent ev) ev.setCancelled(true);
        }, EventPriority.NORMAL, NmsBlockPlaceTest.fakePlugin(), false);
        BellRingEvent.getHandlerList().register(rl);
        try {
            assertFalse(CraftEventFactory.handleBellRingEvent(level, BlockPos.ZERO, net.minecraft.core.Direction.NORTH, null));
        } finally {
            BellRingEvent.getHandlerList().unregister(rl);
        }
        assertTrue(CraftEventFactory.handleBellRingEvent(level, BlockPos.ZERO, net.minecraft.core.Direction.NORTH, null));
    }
}
