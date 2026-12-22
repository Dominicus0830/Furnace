package org.bukkit.inventory.meta;

import java.util.List;
import org.bukkit.inventory.ItemStack;

/** 쇠뇌에 장전된 것. */
public interface CrossbowMeta extends ItemMeta {

    boolean hasChargedProjectiles();

    List<ItemStack> getChargedProjectiles();

    void setChargedProjectiles(List<ItemStack> projectiles);

    void addChargedProjectile(ItemStack item);

    @Override
    CrossbowMeta clone();
}
