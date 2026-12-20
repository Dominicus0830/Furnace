package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** NMS shim: {@code Player#drop(stack, includeThrower)}(InvSee++) — 서버의 playerDrop 으로 던지고 그 아이템 엔티티를 돌려준다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsPlayerDropTest {

    FurnaceTestServer server;
    TestPlayer tp;
    CraftPlayer bukkit;
    org.domi.furnace.api.world.BlockPos at;
    volatile boolean cancel;
    volatile int events;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Dropper");
        server.tick(3);
        bukkit = (CraftPlayer) Compat.player(tp.player());
        var loc = tp.player().location();
        at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
        server.api().events().subscribe(server.plugin(CompatTestPlugin.class), org.domi.furnace.api.event.player.PlayerDropItemEvent.class,
                org.domi.furnace.api.event.EventPriority.NORMAL, false, e -> { events++; if (cancel) e.setCancelled(true); });
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void dropThrowsTheStackAndReturnsTheEntity() {
        cancel = false;
        ItemEntity ie = server.onRegion(at, () -> bukkit.getHandle().drop(new ItemStack(Items.STONE, 3), true));
        assertNotNull(ie);
        assertEquals(Items.STONE, ie.getItem().getItem());
        assertEquals(3, ie.getItem().getCount());
        assertTrue(events > 0, "PlayerDropItemEvent 를 낸다");
        assertTrue(ie.isAlive());
    }

    @Test
    void emptyStackAndCancelledEventGiveNull() {
        assertNull(server.onRegion(at, () -> bukkit.getHandle().drop(ItemStack.EMPTY, false)));
        cancel = true;
        assertNull(server.onRegion(at, () -> bukkit.getHandle().drop(new ItemStack(Items.DIRT, 1), false, false, true)));
    }
}
