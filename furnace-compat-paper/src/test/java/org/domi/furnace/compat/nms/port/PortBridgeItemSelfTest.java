package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** kind=item: NMS ItemStack 의 그 순간 값 복사본을 서버 정적 메서드에 넘긴다. write 줄의 되쓰기(Peers.itemBack)는 그 스택만 고친다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PortBridgeItemSelfTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    static ItemStack stack(String id, int n) { return ItemStack.fromFurnace(new org.domi.furnace.api.item.ItemStack(id, n, Map.of(), Set.of()), n); }

    @Test
    void readsTheStackAsItIsNow() {
        ItemStack pick = stack("minecraft:diamond_pickaxe", 1);
        assertTrue(ItemInventoryPorts.ItemStack$isDamageableItem(pick));
        assertFalse(ItemInventoryPorts.ItemStack$isDamageableItem(stack("minecraft:stick", 1)));
        assertFalse(ItemInventoryPorts.ItemStack$isDamageableItem(ItemStack.EMPTY));
        assertEquals(8.0F, ItemInventoryPorts.ItemStack$getDestroySpeed(pick, Blocks.STONE.defaultBlockState()));
        assertEquals(1.0F, ItemInventoryPorts.ItemStack$getDestroySpeed(pick, Blocks.DIRT.defaultBlockState()));
        assertEquals(1.0F, ItemInventoryPorts.ItemStack$getDestroySpeed(stack("minecraft:stick", 1), Blocks.STONE.defaultBlockState()));
        // 그 순간 값: 바뀐 뒤 부르면 바뀐 값으로
        pick.furnaceSet(new org.domi.furnace.api.item.ItemStack("minecraft:stick", 1, Map.of(), Set.of()));
        assertFalse(ItemInventoryPorts.ItemStack$isDamageableItem(pick));
        assertThrows(NullPointerException.class, () -> ItemInventoryPorts.ItemStack$isDamageableItem(null));
    }

    @Test
    void writeBackChangesOnlyThatStack() {
        ItemStack s = stack("minecraft:stick", 1);
        Peers.itemBack(s, new org.domi.furnace.api.item.ItemStack("minecraft:diamond", 3, Map.of(), Set.of()));
        assertSame(Items.DIAMOND, s.getItem());
        assertEquals(3, s.getCount());
        Peers.itemBack(s, org.domi.furnace.api.item.ItemStack.EMPTY);
        assertTrue(s.isEmpty());
        Peers.itemBack(ItemStack.EMPTY, new org.domi.furnace.api.item.ItemStack("minecraft:diamond", 3, Map.of(), Set.of()));
        assertTrue(ItemStack.EMPTY.isEmpty(), "EMPTY is never written");
    }
}
