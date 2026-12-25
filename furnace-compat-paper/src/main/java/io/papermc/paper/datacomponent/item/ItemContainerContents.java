// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface ItemContainerContents {
    static io.papermc.paper.datacomponent.item.ItemContainerContents containerContents(java.util.List<org.bukkit.inventory.ItemStack> list) { return containerContents().addAll(list).build(); }
    static io.papermc.paper.datacomponent.item.ItemContainerContents.Builder containerContents() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.containerContents(); }
    java.util.List<org.bukkit.inventory.ItemStack> contents();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.ItemContainerContents> {
        io.papermc.paper.datacomponent.item.ItemContainerContents.Builder add(org.bukkit.inventory.ItemStack itemStack);
        io.papermc.paper.datacomponent.item.ItemContainerContents.Builder addAll(java.util.List<org.bukkit.inventory.ItemStack> list);
    }
}
