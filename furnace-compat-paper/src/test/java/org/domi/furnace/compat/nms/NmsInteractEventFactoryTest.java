package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.RegisteredListener;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper CraftEventFactory 6부 1: 상호작용·발사기 전/실패·알 수 없는 엔티티 사용 — Paper 1.21.1 바이트코드대로 값을 싣는다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsInteractEventFactoryTest {

    FurnaceTestServer server;
    ServerLevel level;
    ServerPlayer player;
    final org.bukkit.plugin.Plugin plugin = NmsBlockPlaceTest.fakePlugin();

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("Clicker");
        server.tick(3);
        CraftPlayer cp = (CraftPlayer) Compat.player(tp.player());
        player = cp.getHandle();
        level = ((CraftWorld) cp.getWorld()).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    private List<Event> listen(org.bukkit.event.HandlerList list) {
        List<Event> seen = new ArrayList<>();
        list.register(new RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> seen.add(e), EventPriority.NORMAL, plugin, false));
        return seen;
    }

    @Test
    void interactInTheAirHasNoBlockAndAnEmptyHandIsNull() {
        var seen = listen(org.bukkit.event.player.PlayerInteractEvent.getHandlerList());
        try {
            var e = CraftEventFactory.callPlayerInteractEvent(player, Action.RIGHT_CLICK_AIR, ItemStack.EMPTY, InteractionHand.OFF_HAND);
            assertEquals(1, seen.size());
            assertSame(e, seen.get(0));
            assertEquals(Action.RIGHT_CLICK_AIR, e.getAction());
            assertNull(e.getClickedBlock());
            assertNull(e.getItem(), "빈 손은 null");
            assertEquals(EquipmentSlot.OFF_HAND, e.getHand());
            assertEquals(org.bukkit.block.BlockFace.SOUTH, e.getBlockFace());
            assertThrows(AssertionError.class, () -> CraftEventFactory.callPlayerInteractEvent(player, Action.LEFT_CLICK_BLOCK, ItemStack.EMPTY,
                    InteractionHand.MAIN_HAND), "공기 오버로드에 블록 동작은 Paper 처럼 AssertionError");
            // 칸 없는 블록 동작은 공기 동작이 된다
            var air = CraftEventFactory.callPlayerInteractEvent(player, Action.LEFT_CLICK_BLOCK, null, Direction.UP, new ItemStack(Items.STICK, 1), InteractionHand.MAIN_HAND);
            assertEquals(Action.LEFT_CLICK_AIR, air.getAction());
            assertEquals(Material.STICK, air.getItem().getType());
        } finally {
            org.bukkit.event.player.PlayerInteractEvent.getHandlerList().unregisterAll(plugin);
        }
    }

    @Test
    void interactOnABlockCarriesTheClickedPositionAndDeniedUses() {
        var e = CraftEventFactory.callPlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, new BlockPos(3, 64, -2), Direction.NORTH,
                new ItemStack(Items.STONE, 2), true, true, InteractionHand.MAIN_HAND, new Vec3(3.25, 64.5, -1.75));
        assertEquals(3, e.getClickedBlock().getX());
        assertEquals(-2, e.getClickedBlock().getZ());
        assertEquals(org.bukkit.block.BlockFace.NORTH, e.getBlockFace());
        assertEquals(new org.bukkit.util.Vector(0.25, 0.5, 0.25), e.getClickedPosition());
        assertEquals(Event.Result.DENY, e.useInteractedBlock());
        assertEquals(Event.Result.DENY, e.useItemInHand());
        assertEquals(EquipmentSlot.HAND, e.getHand());
    }

    @Test
    void dispenseEventsReportWhetherTheyWereLetThrough() {
        var pre = listen(io.papermc.paper.event.block.BlockPreDispenseEvent.getHandlerList());
        var failed = listen(io.papermc.paper.event.block.BlockFailedDispenseEvent.getHandlerList());
        try {
            assertTrue(CraftEventFactory.handleBlockPreDispenseEvent(level, new BlockPos(1, 70, 1), new ItemStack(Items.ARROW, 5), 4));
            var p = (io.papermc.paper.event.block.BlockPreDispenseEvent) pre.get(0);
            assertEquals(4, p.getSlot());
            assertEquals(Material.ARROW, p.getItemStack().getType());
            assertEquals(70, p.getBlock().getY());
            assertTrue(CraftEventFactory.handleBlockFailedDispenseEvent(level, new BlockPos(1, 70, 1)));
            assertEquals(1, failed.size());
        } finally {
            io.papermc.paper.event.block.BlockPreDispenseEvent.getHandlerList().unregisterAll(plugin);
            io.papermc.paper.event.block.BlockFailedDispenseEvent.getHandlerList().unregisterAll(plugin);
        }
    }

    @Test
    void unknownEntityUseCarriesTheIdAndAttackFlag() throws Exception {
        var ctor = ServerboundInteractPacket.class.getDeclaredConstructors()[0];
        ctor.setAccessible(true);
        var attackField = ServerboundInteractPacket.class.getDeclaredField("ATTACK_ACTION");
        attackField.setAccessible(true);
        var packet = (ServerboundInteractPacket) ctor.newInstance(4242, attackField.get(null), false);
        assertEquals(4242, packet.getEntityId());
        assertTrue(packet.isAttack());
        var seen = listen(com.destroystokyo.paper.event.player.PlayerUseUnknownEntityEvent.getHandlerList());
        try {
            CraftEventFactory.callPlayerUseUnknownEntityEvent(player, packet, InteractionHand.MAIN_HAND, null);
            var e = (com.destroystokyo.paper.event.player.PlayerUseUnknownEntityEvent) seen.get(0);
            assertEquals(4242, e.getEntityId());
            assertTrue(e.isAttack());
            assertEquals(EquipmentSlot.HAND, e.getHand());
            assertNull(e.getClickedRelativePosition());
        } finally {
            com.destroystokyo.paper.event.player.PlayerUseUnknownEntityEvent.getHandlerList().unregisterAll(plugin);
        }
    }
}
