package org.bukkit.inventory;

/** 라마의 인벤토리: 칸 0 안장, 칸 1 치장(카펫) — Paper 1.21.1. */
public interface LlamaInventory extends AbstractHorseInventory {

    /** 치장 칸(칸 1). */
    ItemStack getDecor();

    void setDecor(ItemStack stack);
}
