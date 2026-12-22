package org.bukkit.craftbukkit.enchantments;

import net.minecraft.core.Holder;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;

/** CraftBukkit CraftEnchantment 의 정적 변환 둘(플러그인이 직접 부른다): Bukkit 마법 ↔ NMS 손잡이. */
public final class CraftEnchantment {

    private CraftEnchantment() {}

    public static Holder<net.minecraft.world.item.enchantment.Enchantment> bukkitToMinecraftHolder(Enchantment bukkit) {
        return org.domi.furnace.compat.nms.NmsEnchantments.holder(bukkit.getKey().toString());
    }

    public static Enchantment minecraftHolderToBukkit(Holder<net.minecraft.world.item.enchantment.Enchantment> holder) {
        var key = holder.unwrapKey().orElseThrow(() -> new IllegalStateException("enchantment holder has no registry key")).location();
        Enchantment found = org.bukkit.Registry.ENCHANTMENT.get(new NamespacedKey(key.getNamespace(), key.getPath()));
        if (found == null) throw new IllegalStateException("no Bukkit enchantment for " + key);
        return found;
    }
}
