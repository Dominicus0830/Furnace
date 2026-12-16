package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;

public interface SkeletonHorse extends AbstractHorse {


    boolean isTrap();

    void setTrap(boolean trap);

    boolean isTrapped();

    void setTrapped(boolean trapped);

    int getTrapTime();

    void setTrapTime(int trapTime);
}
