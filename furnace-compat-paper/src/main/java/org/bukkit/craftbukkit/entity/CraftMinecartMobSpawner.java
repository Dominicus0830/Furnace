package org.bukkit.craftbukkit.entity;

import org.bukkit.entity.EntityType;
import org.domi.furnace.api.entity.VehicleState;
import org.domi.furnace.compat.paper.EntityStates;

/**
 * SPAWNER_MINECART 의 감싸개(Paper CraftMinecartMobSpawner). 값은 서버 수레의 BaseSpawner 필드를 그대로 읽고 쓴다(범위 검사는 Paper 와 같은 두 setter 만).
 */
final class CraftMinecartMobSpawner extends org.bukkit.craftbukkit.entity.CraftMinecart implements org.bukkit.entity.minecart.SpawnerMinecart {

    private static final Class<VehicleState> V = VehicleState.class;

    public CraftMinecartMobSpawner(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    private int get(String key, int fallback) { return EntityStates.read(furnaceHandle(), V, s -> s.minecartSpawnerInt(key), fallback, "SpawnerMinecart#get" + key); }

    private void set(String key, int v) { EntityStates.write(furnaceHandle(), V, s -> s.setMinecartSpawnerInt(key, v), "SpawnerMinecart#set" + key); }

    @Override public void setDelay(int delay) { set("Delay", delay); }
    @Override public int getMinSpawnDelay() { return get("MinSpawnDelay", 200); }

    @Override public void setMaxNearbyEntities(int n) { set("MaxNearbyEntities", n); }
    @Override public int getSpawnCount() { return get("SpawnCount", 4); }
    @Override public void setSpawnCount(int n) { set("SpawnCount", n); }
    @Override public int getRequiredPlayerRange() { return get("RequiredPlayerRange", 16); }
    @Override public void setRequiredPlayerRange(int n) { set("RequiredPlayerRange", n); }
    @Override public int getSpawnRange() { return get("SpawnRange", 4); }
    @Override public void setSpawnRange(int n) { set("SpawnRange", n); }

    @Override
    public String toString() { return "CraftMinecartMobSpawner"; }
}
