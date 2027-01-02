// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface Equippable extends io.papermc.paper.datacomponent.BuildableDataComponent<Equippable, Equippable.Builder> {
    static io.papermc.paper.datacomponent.item.Equippable.Builder equippable(org.bukkit.inventory.EquipmentSlot equipmentSlot) { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.equippable(equipmentSlot); }
    org.bukkit.inventory.EquipmentSlot slot();
    net.kyori.adventure.key.Key equipSound();
    net.kyori.adventure.key.Key assetId();
    net.kyori.adventure.key.Key cameraOverlay();
    io.papermc.paper.registry.set.RegistryKeySet<org.bukkit.entity.EntityType> allowedEntities();
    boolean dispensable();
    boolean swappable();
    boolean damageOnHurt();
    boolean equipOnInteract();
    boolean canBeSheared();
    net.kyori.adventure.key.Key shearSound();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.Equippable> {
        io.papermc.paper.datacomponent.item.Equippable.Builder equipSound(net.kyori.adventure.key.Key key);
        io.papermc.paper.datacomponent.item.Equippable.Builder assetId(net.kyori.adventure.key.Key key);
        io.papermc.paper.datacomponent.item.Equippable.Builder cameraOverlay(net.kyori.adventure.key.Key key);
        io.papermc.paper.datacomponent.item.Equippable.Builder allowedEntities(io.papermc.paper.registry.set.RegistryKeySet<org.bukkit.entity.EntityType> registryKeySet);
        io.papermc.paper.datacomponent.item.Equippable.Builder dispensable(boolean flag);
        io.papermc.paper.datacomponent.item.Equippable.Builder swappable(boolean flag);
        io.papermc.paper.datacomponent.item.Equippable.Builder damageOnHurt(boolean flag);
        io.papermc.paper.datacomponent.item.Equippable.Builder equipOnInteract(boolean equipOnInteract);
        io.papermc.paper.datacomponent.item.Equippable.Builder canBeSheared(boolean canBeSheared);
        io.papermc.paper.datacomponent.item.Equippable.Builder shearSound(net.kyori.adventure.key.Key shearSound);
    }
}
