package org.bukkit.inventory.meta;

import java.util.Map;
import org.bukkit.enchantments.Enchantment;

/** 마법이 부여된 책에 담긴 마법(아이템에 걸린 마법과 따로다). */
public interface EnchantmentStorageMeta extends ItemMeta {

    boolean hasStoredEnchants();

    boolean hasStoredEnchant(Enchantment ench);

    int getStoredEnchantLevel(Enchantment ench);

    Map<Enchantment, Integer> getStoredEnchants();

    boolean addStoredEnchant(Enchantment ench, int level, boolean ignoreLevelRestriction);

    boolean removeStoredEnchant(Enchantment ench) throws IllegalArgumentException;

    boolean hasConflictingStoredEnchant(Enchantment ench);

    @Override
    EnchantmentStorageMeta clone();
}
