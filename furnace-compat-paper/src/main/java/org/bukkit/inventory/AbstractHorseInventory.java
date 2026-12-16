package org.bukkit.inventory;

/** 말·당나귀·노새·낙타·라마 등의 인벤토리(Paper 1.21.1). 칸 0 은 안장. */
public interface AbstractHorseInventory extends Inventory {

    /** 안장 칸(칸 0). */
    ItemStack getSaddle();

    void setSaddle(ItemStack stack);
}
