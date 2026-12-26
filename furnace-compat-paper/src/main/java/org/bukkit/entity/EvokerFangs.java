package org.bukkit.entity;

import org.jetbrains.annotations.Nullable;

/** Paper 1.21.1 EvokerFangs 의 형(종류 가르기용). */
public interface EvokerFangs extends Entity {

    LivingEntity getOwner();

    void setOwner(LivingEntity owner);




}
