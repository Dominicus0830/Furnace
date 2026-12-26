package com.destroystokyo.paper.loottable;

/** Paper PaperLootableEntityInventory: 상자·깔때기 수레, 상자 배. 기록은 살아 있는 엔티티의 것이다. */
public interface PaperLootableEntityInventory extends LootableEntityInventory, PaperLootableInventory {

    net.minecraft.world.entity.Entity getHandle();

    @Override
    default LootableInventory getAPILootableInventory() { return this; }

    @Override
    default org.bukkit.entity.Entity getEntity() { return this.getHandle().getBukkitEntity(); }

    @Override
    default net.minecraft.world.level.Level getNMSWorld() { return this.getHandle().level(); }

    @Override
    default PaperLootableInventoryData getLootableData() { return org.domi.furnace.compat.nms.NmsLootables.entity(this.getHandle()); }

    @Override
    default org.domi.furnace.compat.paper.CompatLoot.Data furnaceLootData() {
        return org.domi.furnace.compat.paper.CompatLoot.entityData(this.getHandle().getBukkitEntity());
    }
}
