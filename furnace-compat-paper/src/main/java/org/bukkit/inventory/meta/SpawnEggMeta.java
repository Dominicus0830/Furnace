package org.bukkit.inventory.meta;

import org.bukkit.entity.EntitySnapshot;
import org.bukkit.entity.EntityType;

/** 생성 알이 만드는 엔티티. */
public interface SpawnEggMeta extends ItemMeta {

    @Deprecated
    EntityType getSpawnedType();

    @Deprecated
    void setSpawnedType(EntityType type);

    EntitySnapshot getSpawnedEntity();

    void setSpawnedEntity(EntitySnapshot snapshot);

    EntityType getCustomSpawnedType();

    void setCustomSpawnedType(EntityType type);

    @Override
    SpawnEggMeta clone();
}
