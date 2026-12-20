package org.bukkit.spawner;

import java.util.Collection;
import java.util.List;
import org.bukkit.block.spawner.SpawnRule;
import org.bukkit.block.spawner.SpawnerEntry;
import org.bukkit.entity.EntitySnapshot;
import org.bukkit.entity.EntityType;

/** Paper 1.21.1 BaseSpawner. */
public interface BaseSpawner {

    EntityType getSpawnedType();

    void setSpawnedType(EntityType creatureType);

    int getDelay();

    void setDelay(int delay);

    int getRequiredPlayerRange();

    void setRequiredPlayerRange(int requiredPlayerRange);

    int getSpawnRange();

    void setSpawnRange(int spawnRange);

    /** 다음에 스폰할 엔티티 사본(없으면 null). */
    EntitySnapshot getSpawnedEntity();

    /** null 이면 후보 목록을 비우고 다음 데이터도 비운다. */
    void setSpawnedEntity(EntitySnapshot snapshot);

    void setSpawnedEntity(SpawnerEntry spawnerEntry);

    /** 후보 목록에 하나 더(스폰 규칙이 null 이면 그 엔티티의 기본 조건). */
    void addPotentialSpawn(EntitySnapshot snapshot, int weight, SpawnRule spawnRule);

    void addPotentialSpawn(SpawnerEntry spawnerEntry);

    void setPotentialSpawns(Collection<SpawnerEntry> entries);

    List<SpawnerEntry> getPotentialSpawns();
}
