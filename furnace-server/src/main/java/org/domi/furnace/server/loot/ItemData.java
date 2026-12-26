// 전리품이 보는 아이템 종류의 값(있는 아이템인지, 인챈트 수치). 원본은 item/ItemProps.
package org.domi.furnace.server.loot;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.item.ItemProps;

@VanillaPort("net.minecraft.world.item.Item")
public final class ItemData {

    private static final ItemData VANILLA = new ItemData();

    private ItemData() {}

    public static ItemData vanilla() { return VANILLA; }

    public boolean exists(String item) { return ItemProps.exists(item); }

    /** Item.getEnchantmentValue. */
    public int enchantmentValue(String item) { return ItemProps.of(item).enchantmentValue(); }
}
