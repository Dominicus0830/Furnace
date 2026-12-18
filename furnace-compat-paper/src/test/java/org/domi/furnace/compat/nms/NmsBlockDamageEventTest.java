package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper CraftEventFactory 의 블록 때리기 시작·중단 이벤트 — Paper 의 BlockDamageEvent(블록면 포함) 와 같은 값을 싣는다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsBlockDamageEventTest {

    FurnaceTestServer server;
    ServerPlayer player;

    @BeforeAll
    void start() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("Digger");
        server.tick(3);
        player = ((CraftPlayer) Compat.player(tp.player())).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void damageEventCarriesFaceAndInstaBreak() {
        var item = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE, 1);
        var event = CraftEventFactory.callBlockDamageEvent(player, new BlockPos(1, 64, 2), Direction.NORTH, item, true);
        assertEquals(BlockFace.NORTH, event.getBlockFace());
        assertTrue(event.getInstaBreak());
        assertEquals(Material.DIAMOND_PICKAXE, event.getItemInHand().getType());
        assertEquals(1, event.getBlock().getX());
        var abort = CraftEventFactory.callBlockDamageAbortEvent(player, new BlockPos(1, 64, 2), item);
        assertEquals(Material.DIAMOND_PICKAXE, abort.getItemInHand().getType());
    }
}
