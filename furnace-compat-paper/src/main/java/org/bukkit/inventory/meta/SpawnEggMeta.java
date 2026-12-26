package org.bukkit.inventory.meta;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import org.bukkit.entity.EntitySnapshot;
import org.bukkit.entity.EntityType;

/** 생성 알이 만드는 엔티티. */
public interface SpawnEggMeta extends ItemMeta {

    @Deprecated
    EntityType getSpawnedType();

    @Deprecated
    void setSpawnedType(EntityType type);





    EntityType getCustomSpawnedType();

    void setCustomSpawnedType(EntityType type);

    @Override
    SpawnEggMeta clone();
}
