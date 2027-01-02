// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder; // api-copy:import
import java.util.Map; // api-copy:import
import org.bukkit.enchantments.Enchantment; // api-copy:import
import org.checkerframework.common.value.qual.IntRange; // api-copy:import
import org.jetbrains.annotations.ApiStatus; // api-copy:import
import org.jetbrains.annotations.Contract; // api-copy:import
import org.jetbrains.annotations.Unmodifiable; // api-copy:import
import org.jspecify.annotations.NullMarked; // api-copy:import
public interface ItemEnchantments extends io.papermc.paper.datacomponent.item.ShownInTooltip<ItemEnchantments> {
    static io.papermc.paper.datacomponent.item.ItemEnchantments itemEnchantments(java.util.Map<org.bukkit.enchantments.Enchantment, Integer> map, boolean flag) { return itemEnchantments().addAll(map).showInTooltip(flag).build(); }
    static io.papermc.paper.datacomponent.item.ItemEnchantments.Builder itemEnchantments() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.itemEnchantments(); }
    java.util.Map<org.bukkit.enchantments.Enchantment, Integer> enchantments();

    interface Builder extends io.papermc.paper.datacomponent.item.ShownInTooltip.Builder<Builder>, io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.ItemEnchantments> {
        io.papermc.paper.datacomponent.item.ItemEnchantments.Builder add(org.bukkit.enchantments.Enchantment enchantment, int value);
        io.papermc.paper.datacomponent.item.ItemEnchantments.Builder addAll(java.util.Map<org.bukkit.enchantments.Enchantment, Integer> map);
    }

    // api-copy:begin m11
    @Contract(value = "_, _ -> new", pure = true)
    static ItemEnchantments itemEnchantments(final Map<Enchantment, @IntRange(from = 1, to = 255) Integer> enchantments) {
        return itemEnchantments().addAll(enchantments).build();
    }
    // api-copy:end m11
}
