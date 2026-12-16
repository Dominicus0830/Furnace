package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;

public interface ChestedHorse extends AbstractHorse {


    boolean isCarryingChest();

    void setCarryingChest(boolean carryingChest);
}
