package com.destroystokyo.paper.loottable;

import java.util.function.Supplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import org.bukkit.craftbukkit.util.CraftNamespacedKey;
import org.bukkit.loot.LootTable;
import org.domi.furnace.compat.nms.NmsBlockLoot;

/** Paper PaperTileEntityLootableInventory: 블록 엔티티 하나의 전리품 표·씨앗·다시 채우기 기록. */
public class PaperTileEntityLootableInventory implements PaperLootableBlockInventory {

    private final Supplier<RandomizableContainerBlockEntity> tileEntityLootable;

    public PaperTileEntityLootableInventory(final RandomizableContainerBlockEntity tileEntityLootable) { this(() -> tileEntityLootable); }

    /** 호환 모듈 전용: 블록 엔티티를 약하게 쥔다(블록 엔티티 자신의 기록이 이 객체를 쥐므로). */
    public PaperTileEntityLootableInventory(final Supplier<RandomizableContainerBlockEntity> tileEntityLootable) { this.tileEntityLootable = tileEntityLootable; }

    @Override
    public LootTable getLootTable() {
        var key = NmsBlockLoot.table(this.getTileEntity());
        return key == null || key.getPath().isEmpty() ? null : org.bukkit.Bukkit.getLootTable(CraftNamespacedKey.fromMinecraft(key));
    }

    @Override
    public void setLootTable(final LootTable table, final long seed) {
        this.setLootTable(table);
        this.setSeed(seed);
    }

    @Override
    public void setLootTable(final LootTable table) { NmsBlockLoot.table(this.getTileEntity(), table == null ? null : CraftNamespacedKey.toMinecraft(table.getKey())); }

    @Override
    public void setSeed(final long seed) { NmsBlockLoot.seed(this.getTileEntity(), seed); }

    @Override
    public long getSeed() { return NmsBlockLoot.seed(this.getTileEntity()); }

    @Override
    public RandomizableContainerBlockEntity getTileEntity() { return this.tileEntityLootable.get(); }

    @Override
    public LootableInventory getAPILootableInventory() {
        final Level world = this.getTileEntity().getLevel();
        return world == null ? null : (LootableInventory) this.getBlock().getState();
    }
}
