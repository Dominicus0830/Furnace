package org.bukkit.craftbukkit.inventory;

import org.bukkit.inventory.ItemStack;

/** 작업대(3×3)·플레이어 2×2 제작 칸(Paper 와 같은 이름 — T-264): 칸 0 결과, 1.. 격자. */
public class CraftInventoryCrafting extends CraftInventory implements org.bukkit.inventory.CraftingInventory {
    private final org.bukkit.inventory.Recipe recipe;

    /** recipe: 이벤트가 알린 레시피(모르면 null). */
    public CraftInventoryCrafting(org.domi.furnace.api.inventory.Inventory handle, org.bukkit.event.inventory.InventoryType type,
            org.bukkit.inventory.Recipe recipe) {
        super(handle, type, () -> null);
        this.recipe = recipe;
    }

    /** Paper: 플러그인이 만든 NMS 창의 격자와 결과 칸(칸 0 이 결과). */
    public CraftInventoryCrafting(net.minecraft.world.inventory.CraftingContainer matrix, net.minecraft.world.Container result) {
        this(new org.domi.furnace.compat.nms.NmsContainerInventory(result, matrix),
                matrix.getContainerSize() >= 9 ? org.bukkit.event.inventory.InventoryType.WORKBENCH : org.bukkit.event.inventory.InventoryType.CRAFTING,
                org.domi.furnace.compat.nms.NmsContainerInventory.currentRecipe(matrix));
        this.resultContainer = result;
    }

    private net.minecraft.world.Container resultContainer;

    /** Paper: 결과 칸 컨테이너(플러그인이 만든 창이면 그 컨테이너, 아니면 이 창의 칸 0). */
    public net.minecraft.world.Container getResultInventory() {
        if (resultContainer == null) {
            resultContainer = org.domi.furnace.compat.nms.NmsHandleResultContainer.of(
                    new org.domi.furnace.compat.nms.NmsHandleContainer(this, 0, 1), () -> recipe);
        }
        return resultContainer;
    }

    private org.domi.furnace.compat.nms.NmsHandleCraftingContainer matrix;

    /** Paper: 격자만(결과 칸은 다른 컨테이너). */
    @Override
    public net.minecraft.world.Container getInventory() {
        if (handle instanceof org.domi.furnace.compat.nms.NmsContainerInventory c && c.more() != null) return c.more();   // 결과 칸 뒤에 이은 격자
        var own = super.getInventory();
        if (own instanceof net.minecraft.world.inventory.CraftingContainer) return own;   // NMS 격자를 감싼 것
        if (matrix == null) matrix = new org.domi.furnace.compat.nms.NmsHandleCraftingContainer(this);
        return matrix;
    }

    /** Paper 와 같은 좁은 반환형. */
    @Override
    public CraftItemStack getItem(int index) { return (CraftItemStack) super.getItem(index); }

    @Override
    public ItemStack getResult() { return getItem(0); }   // Paper: 결과 칸 거울(그 자리 고침이 결과에 남는다)

    @Override
    public ItemStack[] getMatrix() {
        ItemStack[] m = new ItemStack[getSize() - 1];
        for (int i = 0; i < m.length; i++) m[i] = getItem(i + 1);   // 거울: 그 자리 쓰기는 UnsupportedFeature 로 드러난다
        return m;
    }

    @Override
    public void setResult(ItemStack newResult) { setItem(0, newResult); }

    @Override
    public void setMatrix(ItemStack[] contents) {
        if (contents.length > getSize() - 1) throw new IllegalArgumentException("Invalid inventory size (" + contents.length + "); expected " + (getSize() - 1) + " or less");
        for (int i = 0; i < getSize() - 1; i++) setItem(i + 1, i < contents.length ? contents[i] : null);
    }

    @Override
    public org.bukkit.inventory.Recipe getRecipe() { return recipe; }
}
