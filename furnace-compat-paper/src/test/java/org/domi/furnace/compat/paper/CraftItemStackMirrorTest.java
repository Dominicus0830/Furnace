package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Field;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import org.bukkit.Material;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;

/** 서버에서 꺼낸 아이템은 Paper 처럼 CraftItemStack 이고, 고치면(Bukkit 메서드·handle) 칸에 반영된다. 속성 모음의 supplier 필드도 여기서 본다. */
class CraftItemStackMirrorTest {

    private FurnaceTestServer server;

    private <T> T on(java.util.function.Supplier<T> task) {
        var f = java.util.concurrent.CompletableFuture.supplyAsync(task);
        for (int i = 0; i < 200 && !f.isDone(); i++) {
            server.tick(1);
            try { Thread.sleep(5); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
        return f.join();
    }

    @Test
    void inventoryItemsAreCraftItemStacksThatWriteThrough() throws Exception {
        try (FurnaceTestServer s = FurnaceTestServer.builder().failFast(false).start()) {
            this.server = s;
            TestPlayer tp = server.join("Mira");
            server.awaitPlayersTicking();
            server.tick(2);
            Player p = Compat.player(tp.player());
            var inv = p.getInventory();
            assertInstanceOf(CraftItemStack.class, on(() -> inv.getItemInMainHand()), "빈 손도 CraftItemStack");
            on(() -> { inv.setItem(1, new ItemStack(Material.STONE, 5)); return null; });

            CraftItemStack got = assertInstanceOf(CraftItemStack.class, on(() -> inv.getItem(1)));
            assertInstanceOf(CraftItemStack.class, on(() -> inv.getContents()[1]));
            net.minecraft.world.item.ItemStack handle = got.handle;
            assertNotNull(handle);
            assertEquals(5, handle.getCount());

            on(() -> { got.setAmount(7); return null; });
            assertEquals(7, on(() -> inv.getItem(1).getAmount()));
            assertEquals(7, handle.getCount(), "handle 도 따라간다");
            on(() -> { handle.setCount(3); return null; });
            assertEquals(3, on(() -> inv.getItem(1).getAmount()), "handle 을 고치면 칸이 바뀐다");
            on(() -> { got.setType(Material.DIRT); return null; });
            assertEquals(Material.DIRT, on(() -> inv.getItem(1).getType()));
            assertSame(Items.DIRT, handle.getItem());

            // 리플렉션으로 handle 을 바꿔 끼우면 칸에서 떨어진다(Paper 와 같다)
            Field f = CraftItemStack.class.getDeclaredField("handle");
            f.set(got, new net.minecraft.world.item.ItemStack(Items.APPLE, 2));
            assertEquals(Material.APPLE, got.getType());
            assertEquals(Material.DIRT, on(() -> inv.getItem(1).getType()));
        }
    }

    @Test
    void attributeMapHoldsSupplierWithTypeDefaults() throws Exception {
        try (FurnaceTestServer s = FurnaceTestServer.builder().failFast(false).start()) {
            this.server = s;
            TestPlayer tp = server.join("Mira");
            server.awaitPlayersTicking();
            var map = net.minecraft.world.entity.ai.attributes.AttributeMap.furnaceOf(tp.player());
            Field f = map.getClass().getDeclaredField("supplier");
            f.setAccessible(true);
            AttributeSupplier supplier = (AttributeSupplier) f.get(map);
            assertEquals(20.0, supplier.getBaseValue(Attributes.MAX_HEALTH));
            assertFalse(supplier.hasAttribute(Attributes.FLYING_SPEED));
        }
    }

    @Test
    void packetTypeByClass() {
        assertSame(net.minecraft.network.protocol.game.GamePacketTypes.SERVERBOUND_INTERACT,
                org.domi.furnace.compat.nms.PacketTypesByClass.of(net.minecraft.network.protocol.game.ServerboundInteractPacket.class));
    }
}
