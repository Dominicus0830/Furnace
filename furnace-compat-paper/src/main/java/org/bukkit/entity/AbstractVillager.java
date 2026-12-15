package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;

public interface AbstractVillager extends Breedable, NPC, org.bukkit.inventory.Merchant {

    // Paper start
    public void resetOffers();
    // Paper end
}
