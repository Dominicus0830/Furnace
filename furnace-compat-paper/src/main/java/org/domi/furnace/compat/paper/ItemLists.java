// 아이템 목록 태그(꾸러미 Items·쇠뇌 ChargedProjectiles) ↔ Bukkit 아이템 목록.
package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.bukkit.inventory.ItemStack;

public final class ItemLists {
    private ItemLists() {}

    /** 목록의 아이템마다 사본 하나. 비었거나 모르는 아이템은 공기 스택으로 남는다(고르는 것은 부르는 쪽 — 꾸러미는 빼고 쇠뇌는 둔다). */
    public static List<ItemStack> read(ListTag list) {
        List<ItemStack> out = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            var item = org.domi.furnace.compat.nms.NmsChunks.bridge().itemFromNbt(list.getCompound(i).furnace());
            out.add(CompatItems.copyOf(item == null ? org.domi.furnace.api.item.ItemStack.EMPTY : item));
        }
        return out;
    }

    /** 바닐라 {@code ItemStack.save} 의 목록({@code {id, Count, tag?}}). 빈 스택은 {@code {id:"minecraft:air",Count:0b}}. */
    public static ListTag write(List<ItemStack> items) {
        ListTag out = new ListTag();
        for (ItemStack item : items) {
            org.domi.furnace.api.item.ItemStack f = CompatItems.toFurnace(item);
            if (!f.isEmpty()) {
                out.add(CompoundTag.fromFurnace(ItemNbtCodec.write(f)));
                continue;
            }
            CompoundTag air = new CompoundTag();
            air.putString("id", "minecraft:air");
            air.putByte("Count", (byte) 0);
            out.add(air);
        }
        return out;
    }
}
