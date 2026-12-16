package org.bukkit.inventory;

/** 말의 인벤토리: 칸 0 안장, 칸 1 몸통 갑옷(Paper 1.21.1). */
public interface HorseInventory extends AbstractHorseInventory {

    /** 말 갑옷 칸(칸 1). */
    ItemStack getArmor();

    void setArmor(ItemStack stack);
}
