package org.bukkit.craftbukkit.inventory;

import org.bukkit.inventory.InventoryHolder;

/** 결과 칸이 있는 창의 인벤토리(Paper 와 같은 이름 — T-264): 모루·숫돌·석재 절단기 등의 상위. */
public class CraftResultInventory extends CraftInventory {
    public CraftResultInventory(org.domi.furnace.api.inventory.Inventory handle, org.bukkit.event.inventory.InventoryType type,
            java.util.function.Supplier<InventoryHolder> holder) {
        super(handle, type, holder);
    }

    private net.minecraft.world.Container ingredients;
    private net.minecraft.world.Container result;

    /** Paper: 플러그인이 만든 재료 칸과 결과 칸. */
    public CraftResultInventory(net.minecraft.world.Container inventory, net.minecraft.world.Container resultInventory) {
        this(inventory, resultInventory, org.bukkit.event.inventory.InventoryType.CHEST);
    }

    /** 위와 같되 창 종류를 정한다(Paper getType 은 하위 클래스를 보고 정한다). */
    protected CraftResultInventory(net.minecraft.world.Container inventory, net.minecraft.world.Container resultInventory, org.bukkit.event.inventory.InventoryType type) {
        this(new org.domi.furnace.compat.nms.NmsContainerInventory(inventory, resultInventory), type, inventory::getOwner);
    }

    /** Paper: 재료 칸만(결과 칸 — 맨 뒤 — 은 다른 컨테이너). */
    @Override
    public net.minecraft.world.Container getInventory() {
        if (handle instanceof org.domi.furnace.compat.nms.NmsContainerInventory c && c.more() != null) return c.container();
        if (ingredients == null) ingredients = new org.domi.furnace.compat.nms.NmsHandleContainer(this, 0, getSize() - 1);
        return ingredients;
    }

    public net.minecraft.world.Container getIngredientsInventory() { return getInventory(); }

    /** Paper: 결과 칸 컨테이너. 플러그인이 준 것이면 그 객체, 서버 창이면 그 창의 결과 칸을 읽고 쓰는 ResultContainer. */
    public net.minecraft.world.Container getResultInventory() {
        if (handle instanceof org.domi.furnace.compat.nms.NmsContainerInventory c && c.more() != null) return c.more();
        if (result == null) result = org.domi.furnace.compat.nms.NmsHandleResultContainer.of(new org.domi.furnace.compat.nms.NmsHandleContainer(this, getSize() - 1, 1), this::furnaceRecipe);
        return result;
    }

    /** 지금 재료에 맞는 레시피(레시피를 고르는 창만 — 대장장이 작업대). */
    protected org.bukkit.inventory.Recipe furnaceRecipe() { return null; }
}
