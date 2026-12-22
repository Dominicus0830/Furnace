package org.bukkit.inventory;

/** 말·당나귀·노새·낙타·라마 등 말 계열의 인벤토리(Paper 1.21.1). 안장 칸은 {@link SaddledHorseInventory} 에 있다. */
public interface AbstractHorseInventory extends Inventory {

    ItemStack getSaddle();

    void setSaddle(ItemStack stack);
}
