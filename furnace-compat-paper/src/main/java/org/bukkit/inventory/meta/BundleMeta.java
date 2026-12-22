package org.bukkit.inventory.meta;

import java.util.List;
import org.bukkit.inventory.ItemStack;

/** 꾸러미에 든 아이템. */
public interface BundleMeta extends ItemMeta {

    boolean hasItems();

    List<ItemStack> getItems();

    void setItems(List<ItemStack> items);

    void addItem(ItemStack item);

    @Override
    BundleMeta clone();
}
