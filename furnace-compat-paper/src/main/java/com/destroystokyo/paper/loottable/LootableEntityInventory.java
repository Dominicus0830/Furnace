package com.destroystokyo.paper.loottable;

/** Paper 1.21.1 LootableEntityInventory: 전리품 표를 가진 상자 엔티티(상자·깔때기 수레, 상자 배). */
public interface LootableEntityInventory extends LootableInventory {

    /** 이 인벤토리를 가진 엔티티. */
    org.bukkit.entity.Entity getEntity();
}
