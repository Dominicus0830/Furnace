package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.event.EventPriority;
import org.bukkit.event.raid.RaidFinishEvent;
import org.bukkit.event.raid.RaidStopEvent;
import org.bukkit.event.raid.RaidTriggerEvent;
import org.bukkit.plugin.RegisteredListener;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.world.raid.Raid;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper CraftEventFactory 의 습격 이벤트 넷 — NMS 습격 보기(Raid)에서 CraftRaid·월드를 만들어 이벤트로 보낸다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsRaidEventFactoryTest {

    FurnaceTestServer server;
    ServerPlayer player;
    net.minecraft.world.entity.raid.Raid raid;
    final BlockPos spot = new BlockPos(8, -60, 8);

    @BeforeAll
    void start() {
        server = FurnaceTestServer.start();
        Bukkit.setServer(CraftServer.INSTANCE);
        var tp = server.join("RaidFan");
        server.tick(3);
        CraftPlayer cp = (CraftPlayer) Compat.player(tp.player());
        player = cp.getHandle();
        server.onRegion(spot, () -> {
            var level = server.internals().world().regionizer().ownerOf(0, 0).level();
            level.setBlock(new Pos(8, -60, 8), org.domi.furnace.server.block.B.defaultState(org.domi.furnace.server.block.B.id("minecraft:bell")), 3);
            level.poiManager().take(t -> true, (t, p) -> true, new Pos(8, -60, 8), 4);
            level.raids().all().put(51, new Raid(51, level, new Pos(8, -60, 8)));
            return null;
        });
        var nmsLevel = ((CraftWorld) cp.getWorld()).getHandle();
        raid = server.onRegion(spot, () -> nmsLevel.furnaceRaids().getNearbyRaid(new net.minecraft.core.BlockPos(8, -60, 8), 100));
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void triggerFinishAndStopReachListeners() {
        List<org.bukkit.event.Event> seen = new ArrayList<>();
        var rl = new RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> {
            seen.add(e);
            if (e instanceof RaidTriggerEvent t) t.setCancelled(true);
        }, EventPriority.NORMAL, NmsBlockPlaceTest.fakePlugin(), false);
        RaidTriggerEvent.getHandlerList().register(rl);
        RaidFinishEvent.getHandlerList().register(rl);
        RaidStopEvent.getHandlerList().register(rl);
        try {
            assertFalse(CraftEventFactory.callRaidTriggerEvent(raid, player));
            CraftEventFactory.callRaidFinishEvent(raid, List.of(player.getBukkitEntity()));
            CraftEventFactory.callRaidStopEvent(raid, RaidStopEvent.Reason.PEACE);
            assertEquals(3, seen.size());
            var trigger = (RaidTriggerEvent) seen.get(0);
            assertEquals(51, trigger.getRaid().getId());
            assertEquals(player.getBukkitEntity(), trigger.getPlayer());
            assertEquals(1, ((RaidFinishEvent) seen.get(1)).getWinners().size());
            assertEquals(RaidStopEvent.Reason.PEACE, ((RaidStopEvent) seen.get(2)).getReason());
            assertTrue(trigger.getWorld() == ((RaidFinishEvent) seen.get(1)).getWorld());
        } finally {
            RaidTriggerEvent.getHandlerList().unregister(rl);
            RaidFinishEvent.getHandlerList().unregister(rl);
            RaidStopEvent.getHandlerList().unregister(rl);
        }
    }
}
