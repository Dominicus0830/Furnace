package org.bukkit.craftbukkit.entity;

import org.bukkit.entity.EntityType;
import org.domi.furnace.api.entity.VehicleState;
import org.domi.furnace.compat.paper.EntityStates;

/**
 * SPAWNER_MINECART 의 감싸개(Paper CraftMinecartMobSpawner). 값은 서버 수레의 BaseSpawner 필드를 그대로 읽고 쓴다(범위 검사는 Paper 와 같은 두 setter 만).
 * EntitySnapshot·SpawnerEntry 판(getSpawnedEntity·addPotentialSpawn 등)은 그 형이 아직 없어 빠진다.
 */
final class CraftMinecartMobSpawner extends org.bukkit.craftbukkit.entity.CraftMinecart implements org.bukkit.entity.minecart.SpawnerMinecart, org.bukkit.craftbukkit.spawner.PaperSharedSpawnerLogic {

    private static final Class<VehicleState> V = VehicleState.class;

    public CraftMinecartMobSpawner(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    private int get(String key, int fallback) { return EntityStates.read(furnaceHandle(), V, s -> s.minecartSpawnerInt(key), fallback, "SpawnerMinecart#get" + key); }

    private void set(String key, int v) { EntityStates.write(furnaceHandle(), V, s -> s.setMinecartSpawnerInt(key, v), "SpawnerMinecart#set" + key); }

    /** Paper: 다음 데이터가 없거나 id 를 모르면 null. */
    @Override
    public EntityType getSpawnedType() {
        String id = EntityStates.read(furnaceHandle(), V, VehicleState::minecartSpawnedType, null, "SpawnerMinecart#getSpawnedType");
        return id == null || id.isEmpty() ? null : EntityType.fromKey(id);
    }

    @Override
    public void setSpawnedType(EntityType type) {
        if (type == EntityType.UNKNOWN) throw new IllegalArgumentException("Can't spawn EntityType " + type + " from mob spawners!");
        String id = type == null ? null : type.getKey().toString();
        EntityStates.write(furnaceHandle(), V, s -> s.setMinecartSpawnedType(id), "SpawnerMinecart#setSpawnedType");
    }

    @Override public int getDelay() { return get("Delay", 20); }
    @Override public void setDelay(int delay) { set("Delay", delay); }
    @Override public int getMinSpawnDelay() { return get("MinSpawnDelay", 200); }

    @Override
    public void setMinSpawnDelay(int delay) {
        if (delay > getMaxSpawnDelay()) throw new IllegalArgumentException("Minimum Spawn Delay must be less than or equal to Maximum Spawn Delay");
        set("MinSpawnDelay", delay);
    }

    @Override public int getMaxSpawnDelay() { return get("MaxSpawnDelay", 800); }

    @Override
    public void setMaxSpawnDelay(int delay) {
        if (delay <= 0) throw new IllegalArgumentException("Maximum Spawn Delay must be greater than 0.");
        if (delay < getMinSpawnDelay()) throw new IllegalArgumentException("Maximum Spawn Delay must be greater than or equal to Minimum Spawn Delay");
        set("MaxSpawnDelay", delay);
    }

    @Override public int getMaxNearbyEntities() { return get("MaxNearbyEntities", 6); }
    @Override public void setMaxNearbyEntities(int n) { set("MaxNearbyEntities", n); }
    @Override public int getSpawnCount() { return get("SpawnCount", 4); }
    @Override public void setSpawnCount(int n) { set("SpawnCount", n); }
    @Override public int getRequiredPlayerRange() { return get("RequiredPlayerRange", 16); }
    @Override public void setRequiredPlayerRange(int n) { set("RequiredPlayerRange", n); }
    @Override public int getSpawnRange() { return get("SpawnRange", 4); }
    @Override public void setSpawnRange(int n) { set("SpawnRange", n); }

    @Override
    public boolean isActivated() { return EntityStates.read(furnaceHandle(), V, VehicleState::minecartSpawnerActivated, false, "SpawnerMinecart#isActivated"); }

    @Override
    public void resetTimer() { EntityStates.write(furnaceHandle(), V, VehicleState::resetMinecartSpawnerTimer, "SpawnerMinecart#resetTimer"); }

    @Override
    public void setSpawnedItem(org.bukkit.inventory.ItemStack itemStack) {
        var tag = org.domi.furnace.compat.paper.ItemNbtCodec.spawnedItemEntity(itemStack);
        EntityStates.write(furnaceHandle(), V, s -> s.setMinecartSpawnedEntity(tag), "SpawnerMinecart#setSpawnedItem");
    }

    @Override
    public String toString() { return "CraftMinecartMobSpawner"; }
}
