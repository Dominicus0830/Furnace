package org.bukkit.block;

/** Paper 1.21.1 Hopper 의 형(종류 가르기용). */
public interface Hopper extends Container, com.destroystokyo.paper.loottable.LootableBlockInventory {

    /** 다음 옮기기까지 남은 틱(없으면 -1). */
    int getTransferCooldown();

    /** 0 이상이어야 한다. */
    void setTransferCooldown(int cooldown);
}
