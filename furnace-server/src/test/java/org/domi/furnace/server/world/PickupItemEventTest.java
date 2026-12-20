// 깔때기의 땅 아이템 빨아들이기 InventoryPickupItemEvent(Paper): 넣기 전에 불리고, 취소하면 아이템이 그대로 남는다.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.HopperBlockEntity;
import org.domi.furnace.server.entity.ItemEntity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PickupItemEventTest {

    @BeforeAll
    static void install() { ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"))); }

    static final class Lvl extends PoiManagerTest.Lvl {
        boolean cancel;
        final List<String> log = new ArrayList<>();
        @Override public GameEvents gameEvents() {
            return new GameEvents() {
                @Override public boolean inventoryPickupItem(String dimension, HopperBlockEntity.Inv inventory, double x, double y, double z, ItemEntity item) {
                    log.add(inventory.typeKey() + ":" + x + "," + y + "," + z);
                    return !cancel;
                }
            };
        }
    }

    @Test
    void cancelLeavesTheItemOnTheGround() {
        var l = new Lvl();
        Pos hp = new Pos(0, -50, 0);
        l.setBlock(hp, B.prop("facing").with(B.defaultState("hopper"), "down"), 3);
        var h = (HopperBlockEntity) l.getBlockEntity(hp);
        var ie = new ItemEntity(l, l.nextEntityId(), 0.5, -49.5, 0.5, new ItemStack(ItemContext.id("minecraft:item", "minecraft:stone"), 3));
        l.addFreshEntity(ie);
        var inv = h.hopperInv(l);

        l.cancel = true;
        assertFalse(HopperBlockEntity.addItem(inv, ie, h.levelX(), h.levelY(), h.levelZ()));
        assertEquals(3, ie.getItem().count(), "취소하면 아이템이 그대로");
        assertTrue(h.items[0].isEmpty());

        l.cancel = false;
        assertTrue(HopperBlockEntity.addItem(inv, ie, h.levelX(), h.levelY(), h.levelZ()));
        assertEquals(3, h.items[0].count());
        assertEquals(2, l.log.size());
        assertTrue(l.log.get(0).startsWith("minecraft:hopper:"), l.log.get(0));
    }
}
