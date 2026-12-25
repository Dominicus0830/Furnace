// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface PotDecorations {
    static io.papermc.paper.datacomponent.item.PotDecorations potDecorations(org.bukkit.inventory.ItemType itemType, org.bukkit.inventory.ItemType itemType2, org.bukkit.inventory.ItemType itemType3, org.bukkit.inventory.ItemType itemType4) { return potDecorations().back(itemType).left(itemType2).right(itemType3).front(itemType4).build(); }
    static io.papermc.paper.datacomponent.item.PotDecorations.Builder potDecorations() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.potDecorations(); }
    org.bukkit.inventory.ItemType back();
    org.bukkit.inventory.ItemType left();
    org.bukkit.inventory.ItemType right();
    org.bukkit.inventory.ItemType front();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.PotDecorations> {
        io.papermc.paper.datacomponent.item.PotDecorations.Builder back(org.bukkit.inventory.ItemType itemType);
        io.papermc.paper.datacomponent.item.PotDecorations.Builder left(org.bukkit.inventory.ItemType itemType);
        io.papermc.paper.datacomponent.item.PotDecorations.Builder right(org.bukkit.inventory.ItemType itemType);
        io.papermc.paper.datacomponent.item.PotDecorations.Builder front(org.bukkit.inventory.ItemType itemType);
    }
}
