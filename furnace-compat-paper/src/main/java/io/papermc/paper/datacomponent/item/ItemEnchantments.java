// Paper 1.21.8 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder; // api-copy:import
import java.util.Map; // api-copy:import
import org.bukkit.enchantments.Enchantment; // api-copy:import
import org.checkerframework.common.value.qual.IntRange; // api-copy:import
public interface ItemEnchantments {
    static io.papermc.paper.datacomponent.item.ItemEnchantments itemEnchantments(java.util.Map<org.bukkit.enchantments.Enchantment, Integer> enchantments) { return itemEnchantments().addAll(enchantments).build(); }
    static io.papermc.paper.datacomponent.item.ItemEnchantments.Builder itemEnchantments() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.itemEnchantments(); }
    java.util.Map<org.bukkit.enchantments.Enchantment, Integer> enchantments();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.ItemEnchantments> {
        io.papermc.paper.datacomponent.item.ItemEnchantments.Builder add(org.bukkit.enchantments.Enchantment enchantment, int value);
        io.papermc.paper.datacomponent.item.ItemEnchantments.Builder addAll(java.util.Map<org.bukkit.enchantments.Enchantment, Integer> map);
    }
}
