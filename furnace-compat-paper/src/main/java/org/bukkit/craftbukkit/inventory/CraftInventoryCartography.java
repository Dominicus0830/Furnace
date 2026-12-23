package org.bukkit.craftbukkit.inventory;

/** 지도 제작대(Paper 와 같은 이름). */
public class CraftInventoryCartography extends CraftResultInventory implements org.bukkit.inventory.CartographyInventory {
    public CraftInventoryCartography(org.domi.furnace.api.inventory.Inventory handle) {
        super(handle, org.bukkit.event.inventory.InventoryType.CARTOGRAPHY, () -> null);
    }

    /** Paper: 플러그인이 만든 NMS 창의 재료 칸과 결과 칸. */
    public CraftInventoryCartography(net.minecraft.world.Container ingredients, net.minecraft.world.Container result) {
        this(new org.domi.furnace.compat.nms.NmsContainerInventory(ingredients, result));
    }
}
