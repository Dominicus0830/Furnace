package org.bukkit.craftbukkit.inventory.view;

import org.bukkit.craftbukkit.inventory.CraftInventoryView;
import org.bukkit.entity.HumanEntity;
import org.domi.furnace.compat.nms.NmsMenuCalls;

/** AbstractFurnaceMenu 의 창(Paper 와 같은 이름): 값은 창의 Paper 몸통이 읽고 쓴다. 플러그인이 만든 창의 {@code getBukkitView()} 가 만든다. */
public class CraftFurnaceView extends CraftInventoryView implements org.bukkit.inventory.view.FurnaceView {

    public CraftFurnaceView(HumanEntity player, org.bukkit.inventory.FurnaceInventory viewing, net.minecraft.world.inventory.AbstractFurnaceMenu container) {
        super(player, viewing, container);
    }

    /** 서버가 연 창(그리고 창 이벤트)의 보기: 값은 그 플레이어의 열린 창에 묻는다. */
    public CraftFurnaceView(org.bukkit.craftbukkit.entity.CraftPlayer player, org.bukkit.inventory.FurnaceInventory top, org.bukkit.event.inventory.InventoryType type, String title, org.domi.furnace.api.item.ItemStack cursor) {
        super(player, top, type, title, cursor);
    }

    @Override
    public org.bukkit.inventory.FurnaceInventory getTopInventory() { return (org.bukkit.inventory.FurnaceInventory) super.getTopInventory(); }

    /** 바닐라 AbstractFurnaceMenu#getBurnProgress: 데이터 칸 2(굽기)·3(총 시간). */
    @Override
    public float getCookTime() {
        if (getHandle().furnaceServerView()) return (float) NmsMenuCalls.call(getHandle(), "getBurnProgress");
        int progress = getHandle().furnaceDataSlots().get(2).get(), total = getHandle().furnaceDataSlots().get(3).get();
        return total != 0 && progress != 0 ? Math.clamp(progress / (float) total, 0.0F, 1.0F) : 0.0F;
    }

    /** 바닐라 getLitProgress: 데이터 칸 0(남은 연료 시간)·1(연료 총 시간, 0 이면 200). */
    @Override
    public float getBurnTime() {
        if (getHandle().furnaceServerView()) return (float) NmsMenuCalls.call(getHandle(), "getLitProgress");
        int duration = getHandle().furnaceDataSlots().get(1).get();
        return Math.clamp(getHandle().furnaceDataSlots().get(0).get() / (float) (duration == 0 ? 200 : duration), 0.0F, 1.0F);
    }

    @Override
    public boolean isBurning() {
        if (getHandle().furnaceServerView()) return (boolean) NmsMenuCalls.call(getHandle(), "isLit");
        return getHandle().furnaceDataSlots().get(0).get() > 0;
    }

    @Override
    public void setCookTime(int cookProgress, int cookDuration) {
        NmsMenuCalls.setData(getHandle(), 2, cookProgress);
        NmsMenuCalls.setData(getHandle(), 3, cookDuration);
    }

    @Override
    public void setBurnTime(int burnProgress, int burnDuration) {
        NmsMenuCalls.setData(getHandle(), 0, burnProgress);
        NmsMenuCalls.setData(getHandle(), 1, burnDuration);
    }
}
