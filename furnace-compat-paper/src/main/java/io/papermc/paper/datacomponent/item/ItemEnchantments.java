// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface ItemEnchantments extends io.papermc.paper.datacomponent.item.ShownInTooltip<ItemEnchantments> {
    static io.papermc.paper.datacomponent.item.ItemEnchantments itemEnchantments(java.util.Map<org.bukkit.enchantments.Enchantment, Integer> map, boolean flag) { return itemEnchantments().addAll(map).showInTooltip(flag).build(); }
    static io.papermc.paper.datacomponent.item.ItemEnchantments.Builder itemEnchantments() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.itemEnchantments(); }
    java.util.Map<org.bukkit.enchantments.Enchantment, Integer> enchantments();

    interface Builder extends io.papermc.paper.datacomponent.item.ShownInTooltip.Builder<Builder>, io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.ItemEnchantments> {
        io.papermc.paper.datacomponent.item.ItemEnchantments.Builder add(org.bukkit.enchantments.Enchantment enchantment, int value);
        io.papermc.paper.datacomponent.item.ItemEnchantments.Builder addAll(java.util.Map<org.bukkit.enchantments.Enchantment, Integer> map);
    }
}
