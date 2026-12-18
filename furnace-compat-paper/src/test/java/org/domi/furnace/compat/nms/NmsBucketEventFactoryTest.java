package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.plugin.RegisteredListener;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper CraftEventFactory 의 양동이 이벤트 — 처리기가 보는 쪽 면·양동이 재질·손이 Paper 와 같다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsBucketEventFactoryTest {

    FurnaceTestServer server;
    ServerLevel level;
    ServerPlayer player;

    @BeforeAll
    void start() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("Bucketer");
        server.tick(3);
        CraftPlayer cp = (CraftPlayer) Compat.player(tp.player());
        player = cp.getHandle();
        level = ((CraftWorld) cp.getWorld()).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void bucketEmptyEventCarriesBucketMaterialAndFace() {
        List<PlayerBucketEmptyEvent> seen = new ArrayList<>();
        var rl = new RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> {
            if (e instanceof PlayerBucketEmptyEvent ev) seen.add(ev);
        }, EventPriority.NORMAL, NmsBlockPlaceTest.fakePlugin(), false);
        PlayerBucketEmptyEvent.getHandlerList().register(rl);
        try {
            var water = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WATER_BUCKET);
            var event = CraftEventFactory.callPlayerBucketEmptyEvent(level, player, new BlockPos(0, 64, 0), new BlockPos(0, 63, 0),
                    net.minecraft.core.Direction.UP, water, net.minecraft.world.InteractionHand.MAIN_HAND);
            assertEquals(1, seen.size());
            assertSame(event, seen.get(0));
            assertEquals(Material.WATER_BUCKET, event.getBucket());
            assertEquals(org.bukkit.block.BlockFace.UP, event.getBlockFace());
            assertEquals(org.bukkit.inventory.EquipmentSlot.HAND, event.getHand());
            assertNotNull(event.getItemStack());
        } finally {
            PlayerBucketEmptyEvent.getHandlerList().unregister(rl);
        }
    }
}
