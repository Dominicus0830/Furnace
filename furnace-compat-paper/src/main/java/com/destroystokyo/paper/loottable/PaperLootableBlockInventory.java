package com.destroystokyo.paper.loottable;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;

/** Paper PaperLootableBlockInventory: 블록 용기. 기록은 사본이 아니라 놓인 블록 엔티티의 것이다(1.20.1). */
public interface PaperLootableBlockInventory extends LootableBlockInventory, PaperLootableInventory {

    RandomizableContainerBlockEntity getTileEntity();

    @Override
    default LootableInventory getAPILootableInventory() { return this; }

    @Override
    default Level getNMSWorld() { return this.getTileEntity().getLevel(); }

    @Override
    default org.bukkit.block.Block getBlock() {
        var pos = this.getTileEntity().getBlockPos();
        return this.getBukkitWorld().getBlockAt(pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    default PaperLootableInventoryData getLootableData() { return org.domi.furnace.compat.nms.NmsLootables.blockEntity(this.getTileEntity()); }

    @Override
    default org.domi.furnace.compat.paper.CompatLoot.Data furnaceLootData() { return org.domi.furnace.compat.nms.NmsLootables.liveData(this.getTileEntity()); }
}
