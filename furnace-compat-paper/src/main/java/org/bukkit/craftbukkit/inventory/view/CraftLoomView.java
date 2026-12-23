package org.bukkit.craftbukkit.inventory.view;

import org.bukkit.craftbukkit.inventory.CraftInventoryView;
import org.bukkit.entity.HumanEntity;
import org.domi.furnace.compat.nms.NmsMenuCalls;

/** LoomMenu 의 창(Paper 와 같은 이름): 값은 창의 Paper 몸통이 읽고 쓴다. 플러그인이 만든 창의 {@code getBukkitView()} 가 만든다. */
public class CraftLoomView extends CraftInventoryView implements org.bukkit.inventory.view.LoomView {

    public CraftLoomView(HumanEntity player, org.bukkit.inventory.LoomInventory viewing, net.minecraft.world.inventory.LoomMenu container) {
        super(player, viewing, container);
    }

    @Override
    public org.bukkit.inventory.LoomInventory getTopInventory() { return (org.bukkit.inventory.LoomInventory) super.getTopInventory(); }

    @Override
    public java.util.List<org.bukkit.block.banner.PatternType> getSelectablePatterns() {
        var out = new java.util.ArrayList<org.bukkit.block.banner.PatternType>();
        for (Object holder : (java.util.List<?>) NmsMenuCalls.call(getHandle(), "getSelectablePatterns")) {
            out.add((org.bukkit.block.banner.PatternType) NmsMenuCalls.invokeStatic(org.bukkit.craftbukkit.block.banner.CraftPatternType.class,
                    "minecraftHolderToBukkit", net.minecraft.core.Holder.class, holder));
        }
        return out;
    }

    @Override
    public int getSelectedPatternIndex() { return NmsMenuCalls.data(getHandle(), 0, "getSelectedBannerPatternIndex"); }
}
