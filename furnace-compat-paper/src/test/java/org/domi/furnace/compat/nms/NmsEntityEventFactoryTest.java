package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockDispenseLootEvent;
import org.bukkit.plugin.RegisteredListener;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper CraftEventFactory 의 투사체 맞음·상자 전리품 이벤트 — 빗나감은 이벤트 없이 null, 전리품은 Bukkit 복사본으로 이벤트에 실린다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsEntityEventFactoryTest {

    FurnaceTestServer server;
    ServerLevel level;
    ServerPlayer player;

    @BeforeAll
    void start() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("Looter");
        server.tick(3);
        CraftPlayer cp = (CraftPlayer) Compat.player(tp.player());
        player = cp.getHandle();
        level = ((CraftWorld) cp.getWorld()).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void missHitReturnsNullWithoutEvent() {
        var miss = BlockHitResult.miss(Vec3.ZERO, net.minecraft.core.Direction.UP, BlockPos.ZERO);
        assertNull(CraftEventFactory.callProjectileHitEvent(player, miss));
    }

    @Test
    void dispenseLootCarriesBukkitCopies() {
        List<BlockDispenseLootEvent> seen = new ArrayList<>();
        var rl = new RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> {
            if (e instanceof BlockDispenseLootEvent ev) seen.add(ev);
        }, EventPriority.NORMAL, NmsBlockPlaceTest.fakePlugin(), false);
        BlockDispenseLootEvent.getHandlerList().register(rl);
        try {
            var stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 3);
            var event = CraftEventFactory.callBlockDispenseLootEvent(level, BlockPos.ZERO, player, List.of(stack));
            assertEquals(1, seen.size());
            assertSame(event, seen.get(0));
            assertEquals(Material.DIAMOND, event.getDispensedLoot().get(0).getType());
            assertEquals(3, event.getDispensedLoot().get(0).getAmount());
        } finally {
            BlockDispenseLootEvent.getHandlerList().unregister(rl);
        }
    }

    @Test
    void levelChangeAndItemBreakEventsReachListeners() {
        List<org.bukkit.event.Event> seen = new ArrayList<>();
        var rl = new RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> seen.add(e), EventPriority.NORMAL, NmsBlockPlaceTest.fakePlugin(), false);
        org.bukkit.event.player.PlayerLevelChangeEvent.getHandlerList().register(rl);
        org.bukkit.event.player.PlayerItemBreakEvent.getHandlerList().register(rl);
        try {
            var level = CraftEventFactory.callPlayerLevelChangeEvent(player.getBukkitEntity(), 3, 4);
            assertEquals(3, level.getOldLevel());
            assertEquals(4, level.getNewLevel());
            CraftEventFactory.callPlayerItemBreakEvent(player, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE, 1));
            assertEquals(2, seen.size());
            assertEquals(Material.DIAMOND_PICKAXE, ((org.bukkit.event.player.PlayerItemBreakEvent) seen.get(1)).getBrokenItem().getType());
        } finally {
            org.bukkit.event.player.PlayerLevelChangeEvent.getHandlerList().unregister(rl);
            org.bukkit.event.player.PlayerItemBreakEvent.getHandlerList().unregister(rl);
        }
    }

    @Test
    void exhaustionEventCarriesReasonAndAmount() {
        var event = CraftEventFactory.callPlayerExhaustionEvent(player, org.bukkit.event.entity.EntityExhaustionEvent.ExhaustionReason.JUMP, 0.05f);
        assertEquals(org.bukkit.event.entity.EntityExhaustionEvent.ExhaustionReason.JUMP, event.getExhaustionReason());
        assertEquals(0.05f, event.getExhaustion());
    }
}
