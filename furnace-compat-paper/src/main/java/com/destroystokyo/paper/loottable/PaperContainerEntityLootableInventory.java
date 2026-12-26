package com.destroystokyo.paper.loottable;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import org.bukkit.loot.LootTable;

/** Paper PaperContainerEntityLootableInventory: 상자 수레·깔때기 수레·상자 배 하나의 전리품 표·씨앗·다시 채우기 기록. */
public class PaperContainerEntityLootableInventory implements PaperLootableEntityInventory {

    private final ContainerEntity entity;

    public PaperContainerEntityLootableInventory(final ContainerEntity entity) { this.entity = entity; }

    private PaperLootableEntityInventory api() { return (PaperLootableEntityInventory) this.getHandle().getBukkitEntity(); }

    @Override
    public LootTable getLootTable() { return this.api().getLootTable(); }

    @Override
    public void setLootTable(final LootTable table, final long seed) {
        this.setLootTable(table);
        this.setSeed(seed);
    }

    @Override
    public void setLootTable(final LootTable table) { this.api().setLootTable(table); }

    @Override
    public void setSeed(final long seed) { this.api().setSeed(seed); }

    @Override
    public long getSeed() { return this.api().getSeed(); }

    @Override
    public Entity getHandle() { return (Entity) (Object) this.entity; }

    @Override
    public LootableInventory getAPILootableInventory() { return this.api(); }
}
