package com.destroystokyo.paper.loottable;

/** Paper PaperLootableEntityInventory: 상자·깔때기 수레, 상자 배 — 기록은 살아 있는 엔티티(VehicleState). */
public interface PaperLootableEntityInventory extends LootableEntityInventory, PaperLootableInventory, PaperLootableEntity {

    @Override
    default org.domi.furnace.compat.paper.CompatLoot.Data furnaceLootData() {
        return org.domi.furnace.compat.paper.CompatLoot.entityData((org.bukkit.craftbukkit.entity.CraftEntity) this);
    }
}
