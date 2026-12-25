// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface ItemArmorTrim extends io.papermc.paper.datacomponent.item.ShownInTooltip<ItemArmorTrim> {
    static io.papermc.paper.datacomponent.item.ItemArmorTrim itemArmorTrim(org.bukkit.inventory.meta.trim.ArmorTrim armorTrim, boolean flag) { return itemArmorTrim(armorTrim).showInTooltip(flag).build(); }
    static io.papermc.paper.datacomponent.item.ItemArmorTrim.Builder itemArmorTrim(org.bukkit.inventory.meta.trim.ArmorTrim armorTrim) { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.itemArmorTrim(armorTrim); }
    org.bukkit.inventory.meta.trim.ArmorTrim armorTrim();

    interface Builder extends io.papermc.paper.datacomponent.item.ShownInTooltip.Builder<Builder>, io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.ItemArmorTrim> {
        io.papermc.paper.datacomponent.item.ItemArmorTrim.Builder armorTrim(org.bukkit.inventory.meta.trim.ArmorTrim armorTrim);
    }
}
