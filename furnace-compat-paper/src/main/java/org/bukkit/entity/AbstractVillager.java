package org.bukkit.entity;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.Merchant;

public interface AbstractVillager extends Breedable, NPC, InventoryHolder, Merchant {

    /** 주민의 소지품(8칸). 바닐라가 먹이·농사 도구를 모으는 칸이다. */
    @Override
    Inventory getInventory();

    // Paper start
    public void resetOffers();
    // Paper end
}
