package org.bukkit.craftbukkit.inventory;

/** 숫돌(Paper 와 같은 이름): 0 위, 1 아래, 2 결과. */
public class CraftInventoryGrindstone extends CraftResultInventory implements org.bukkit.inventory.GrindstoneInventory {

    public CraftInventoryGrindstone(org.domi.furnace.api.inventory.Inventory handle) {
        super(handle, org.bukkit.event.inventory.InventoryType.GRINDSTONE, () -> null);
    }

    /** Paper: 플러그인이 만든 NMS 숫돌 창의 재료 칸과 결과 칸. */
    public CraftInventoryGrindstone(net.minecraft.world.Container ingredients, net.minecraft.world.Container result) {
        this(new org.domi.furnace.compat.nms.NmsContainerInventory(ingredients, result));
    }
}
