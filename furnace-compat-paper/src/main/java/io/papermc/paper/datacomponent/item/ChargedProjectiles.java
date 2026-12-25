// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface ChargedProjectiles {
    static io.papermc.paper.datacomponent.item.ChargedProjectiles chargedProjectiles(java.util.List<org.bukkit.inventory.ItemStack> list) { return chargedProjectiles().addAll(list).build(); }
    static io.papermc.paper.datacomponent.item.ChargedProjectiles.Builder chargedProjectiles() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.chargedProjectiles(); }
    java.util.List<org.bukkit.inventory.ItemStack> projectiles();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.ChargedProjectiles> {
        io.papermc.paper.datacomponent.item.ChargedProjectiles.Builder add(org.bukkit.inventory.ItemStack itemStack);
        io.papermc.paper.datacomponent.item.ChargedProjectiles.Builder addAll(java.util.List<org.bukkit.inventory.ItemStack> list);
    }
}
