package org.bukkit.block;

/** Paper 1.21.1 Dropper. */
public interface Dropper extends Container, com.destroystokyo.paper.loottable.LootableBlockInventory {

    /** 지금 한 번 떨군다. 그 자리가 더는 공급기가 아니면 아무것도 하지 않는다. */
    void drop();
}
