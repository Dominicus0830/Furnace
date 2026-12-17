package org.bukkit.entity.minecart;

/** Paper 1.21.1 HopperMinecart: 호퍼 수레. */
public interface HopperMinecart extends org.bukkit.entity.Minecart, org.bukkit.inventory.InventoryHolder, com.destroystokyo.paper.loottable.LootableEntityInventory {

    boolean isEnabled();

    void setEnabled(boolean enabled);

    /** Paper 는 호퍼 수레에 쿨다운이 없어 읽기·쓰기 모두 UnsupportedOperationException. */
    int getPickupCooldown();

    void setPickupCooldown(int cooldown);
}
