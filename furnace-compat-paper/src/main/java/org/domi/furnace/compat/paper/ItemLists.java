// 아이템 목록 컴포넌트(bundle_contents·charged_projectiles) ↔ Bukkit 아이템 목록.
package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.api.nbt.Snbt;

public final class ItemLists {
    private ItemLists() {}

    public static List<ItemStack> read(org.domi.furnace.api.item.ItemStack holder, String component) {
        List<ItemStack> out = new ArrayList<>();
        String raw = holder.components().get(component);
        if (raw != null && Snbt.parse(raw) instanceof NbtList l) {
            for (Object o : l.values()) {
                if (!(o instanceof NbtCompound c)) continue;
                org.domi.furnace.api.item.ItemStack item = org.domi.furnace.api.item.ItemStack.fromNbt(c);
                if (!item.isEmpty()) out.add(CompatItems.copyOf(item));
            }
        }
        return out;
    }

    public static String write(List<ItemStack> items) {
        NbtList l = new NbtList();
        for (ItemStack item : items) {
            org.domi.furnace.api.item.ItemStack f = CompatItems.toFurnace(item);
            if (!f.isEmpty()) l.add(f.toNbt());
        }
        return Snbt.write(l);
    }
}
