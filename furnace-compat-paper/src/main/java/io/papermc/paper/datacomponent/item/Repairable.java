// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface Repairable {
    static io.papermc.paper.datacomponent.item.Repairable repairable(io.papermc.paper.registry.set.RegistryKeySet<org.bukkit.inventory.ItemType> registryKeySet) { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.repairable(registryKeySet); }
    io.papermc.paper.registry.set.RegistryKeySet<org.bukkit.inventory.ItemType> types();
}
