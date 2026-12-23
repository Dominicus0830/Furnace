package org.bukkit.craftbukkit.inventory.view;

import org.bukkit.craftbukkit.inventory.CraftInventoryView;
import org.bukkit.entity.HumanEntity;
import org.domi.furnace.compat.nms.NmsMenuCalls;

/** BrewingStandMenu 의 창(Paper 와 같은 이름): 값은 창의 Paper 몸통이 읽고 쓴다. 플러그인이 만든 창의 {@code getBukkitView()} 가 만든다. */
public class CraftBrewingStandView extends CraftInventoryView implements org.bukkit.inventory.view.BrewingStandView {

    public CraftBrewingStandView(HumanEntity player, org.bukkit.inventory.BrewerInventory viewing, net.minecraft.world.inventory.BrewingStandMenu container) {
        super(player, viewing, container);
    }

    /** 서버가 연 창(그리고 창 이벤트)의 보기: 값은 그 플레이어의 열린 창에 묻는다. */
    public CraftBrewingStandView(org.bukkit.craftbukkit.entity.CraftPlayer player, org.bukkit.inventory.BrewerInventory top, String title, org.domi.furnace.api.item.ItemStack cursor) {
        super(player, top, org.bukkit.event.inventory.InventoryType.BREWING, title, cursor);
    }

    @Override
    public org.bukkit.inventory.BrewerInventory getTopInventory() { return (org.bukkit.inventory.BrewerInventory) super.getTopInventory(); }

    @Override
    public int getFuelLevel() { return NmsMenuCalls.data(getHandle(), 1, "getFuel"); }

    @Override
    public int getBrewingTicks() { return NmsMenuCalls.data(getHandle(), 0, "getBrewingTicks"); }

    @Override
    public void setFuelLevel(int level) {
        if (level <= 0) throw new IllegalArgumentException("Fuel level must be greater than 0");
        NmsMenuCalls.setData(getHandle(), 1, level);
    }

    @Override
    public void setBrewingTicks(int brewingTicks) {
        if (brewingTicks <= 0) throw new IllegalArgumentException("Brewing ticks must be greater than 0");
        NmsMenuCalls.setData(getHandle(), 0, brewingTicks);
    }

    @Override
    public void setRecipeBrewTime(int recipeBrewTime) {
        if (recipeBrewTime <= 0) throw new IllegalArgumentException("Recipe brew time must be greater than 0");
        NmsMenuCalls.containerData(getHandle(), "brewingStandData").set(2, recipeBrewTime);
    }

    @Override
    public int getRecipeBrewTime() { return NmsMenuCalls.containerData(getHandle(), "brewingStandData").get(2); }
}
