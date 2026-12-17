package org.bukkit.entity;

import java.util.Set;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

public interface Piglin extends PiglinAbstract, org.bukkit.inventory.InventoryHolder, com.destroystokyo.paper.entity.RangedEntity {


    boolean isAbleToHunt();

    void setIsAbleToHunt(boolean flag);

    boolean addBarterMaterial(@NotNull Material material);

    boolean removeBarterMaterial(@NotNull Material material);

    boolean addMaterialOfInterest(@NotNull Material material);

    boolean removeMaterialOfInterest(@NotNull Material material);

    @NotNull Set<Material> getInterestList();

    @NotNull Set<Material> getBarterList();

    void setChargingCrossbow(boolean chargingCrossbow);

    boolean isChargingCrossbow();

    void setDancing(boolean dancing);

    void setDancing(long ticks);

    boolean isDancing();
}
