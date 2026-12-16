package org.bukkit.inventory;

/** 안장 칸(칸 0)이 있는 말 계열의 인벤토리(Paper 1.21.1). */
public interface SaddledHorseInventory extends AbstractHorseInventory {

    ItemStack getSaddle();

    void setSaddle(ItemStack stack);
}
