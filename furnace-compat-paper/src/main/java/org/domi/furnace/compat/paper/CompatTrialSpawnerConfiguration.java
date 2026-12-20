package org.domi.furnace.compat.paper;

import java.util.LinkedHashMap;
import java.util.Map;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.EntityType;
import org.bukkit.loot.LootTable;
import org.bukkit.spawner.TrialSpawnerConfiguration;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;

/**
 * Paper CraftTrialSpawnerConfiguration 자리: 시련 생성기 한 쪽(일반/불길한)의 설정. 블록 엔티티 NBT 의 normal_config·ominous_config 묶음 사본 위에서
 * 읽고 쓴다(바닐라 TrialSpawnerConfig 코덱 — 빠진 값은 기본값). {@link #write} 가 알고 있는 값만 덮어쓰고 나머지 키는 그대로 둔다.
 */
public final class CompatTrialSpawnerConfiguration implements TrialSpawnerConfiguration {

    private final TrialSpawnerOwner owner;
    private NbtCompound raw;
    private int spawnRange;
    private float totalMobs, simultaneousMobs, totalMobsAddedPerPlayer, simultaneousMobsAddedPerPlayer;
    private int ticksBetweenSpawn;
    private final Map<String, Integer> rewards = new LinkedHashMap<>();

    /** 설정이 기대는 블록 상태의 값(플레이어 범위). */
    public interface TrialSpawnerOwner {
        int getRequiredPlayerRange();

        void setRequiredPlayerRange(int range);

        /** 블록 엔티티 NBT 사본의 뿌리(다음 스폰 데이터 spawn_data 가 사는 곳). */
        NbtCompound root();
    }

    public CompatTrialSpawnerConfiguration(NbtCompound compound, TrialSpawnerOwner owner) {
        this.owner = owner;
        this.raw = compound.copy();
        spawnRange = raw.contains("spawn_range") ? raw.getInt("spawn_range") : 4;
        totalMobs = raw.contains("total_mobs") ? raw.getFloat("total_mobs") : 6.0F;
        simultaneousMobs = raw.contains("simultaneous_mobs") ? raw.getFloat("simultaneous_mobs") : 2.0F;
        totalMobsAddedPerPlayer = raw.contains("total_mobs_added_per_player") ? raw.getFloat("total_mobs_added_per_player") : 2.0F;
        simultaneousMobsAddedPerPlayer = raw.contains("simultaneous_mobs_added_per_player") ? raw.getFloat("simultaneous_mobs_added_per_player") : 1.0F;
        ticksBetweenSpawn = raw.contains("ticks_between_spawn") ? raw.getInt("ticks_between_spawn") : 40;
        if (raw.contains("loot_tables_to_eject")) {
            NbtList l = raw.getList("loot_tables_to_eject");
            for (int i = 0; i < l.size(); i++) rewards.put(l.getCompound(i).getString("data"), l.getCompound(i).getInt("weight"));
        } else {
            rewards.put("minecraft:spawners/trial_chamber/consumables", 1);
            rewards.put("minecraft:spawners/trial_chamber/key", 1);
        }
    }

    /** 바닐라 저장 규칙대로 알려진 값을 적은 묶음(다른 키는 읽을 때 그대로). */
    public NbtCompound write() {
        NbtCompound n = raw.copy();
        n.putInt("spawn_range", spawnRange);
        n.putFloat("total_mobs", totalMobs);
        n.putFloat("simultaneous_mobs", simultaneousMobs);
        n.putFloat("total_mobs_added_per_player", totalMobsAddedPerPlayer);
        n.putFloat("simultaneous_mobs_added_per_player", simultaneousMobsAddedPerPlayer);
        n.putInt("ticks_between_spawn", ticksBetweenSpawn);
        NbtList l = new NbtList();
        rewards.forEach((id, w) -> l.add(new NbtCompound().putString("data", id).putInt("weight", w)));
        n.putList("loot_tables_to_eject", l);
        return n;
    }

    @Override
    public EntityType getSpawnedType() {
        NbtList p = raw.getList("spawn_potentials");
        if (p.isEmpty()) return null;
        NbtCompound e = p.getCompound(0).getCompound("data").getCompound("entity");
        return e.contains("id") ? EntityType.fromKey(e.getString("id")) : null;
    }

    @Override
    public void setSpawnedType(EntityType type) {
        if (type == null) {
            raw.putList("spawn_potentials", new NbtList());
            return;
        }
        com.google.common.base.Preconditions.checkArgument(type != EntityType.UNKNOWN, "Can't spawn EntityType %s from mob spawners!", type);
        NbtCompound data = new NbtCompound().putCompound("entity", new NbtCompound().putString("id", type.getKey().toString()));
        raw.putList("spawn_potentials", NbtList.of(new NbtCompound().putCompound("data", data).putInt("weight", 1)));
    }

    @Override
    public org.bukkit.entity.EntitySnapshot getSpawnedEntity() {
        NbtList p = raw.getList("spawn_potentials");
        return p.isEmpty() ? null : SpawnerEntries.snapshot(p.getCompound(0).getCompound("data").getCompound("entity"));
    }

    @Override
    public void setSpawnedEntity(org.bukkit.entity.EntitySnapshot snapshot) { setSpawnedEntity(snapshot, null, null); }

    @Override
    public void setSpawnedEntity(org.bukkit.block.spawner.SpawnerEntry entry) {
        com.google.common.base.Preconditions.checkArgument(entry != null, "Entry cannot be null");
        setSpawnedEntity(entry.getSnapshot(), entry.getSpawnRule(), entry.getEquipment());
    }

    private void setSpawnedEntity(org.bukkit.entity.EntitySnapshot s, org.bukkit.block.spawner.SpawnRule r, org.bukkit.block.spawner.SpawnerEntry.Equipment e) {
        if (s == null) owner.root().remove("spawn_data");
        SpawnerEntries.setSpawnedEntity(owner.root(), "spawn_data", raw, "spawn_potentials", s, r, e);
        if (s == null) owner.root().remove("spawn_data");
    }

    @Override
    public void addPotentialSpawn(org.bukkit.entity.EntitySnapshot snapshot, int weight, org.bukkit.block.spawner.SpawnRule spawnRule) {
        SpawnerEntries.addPotentialSpawn(raw, "spawn_potentials", snapshot, weight, spawnRule, null);
    }

    @Override
    public void addPotentialSpawn(org.bukkit.block.spawner.SpawnerEntry entry) {
        com.google.common.base.Preconditions.checkArgument(entry != null, "Entry cannot be null");
        SpawnerEntries.addPotentialSpawn(raw, "spawn_potentials", entry.getSnapshot(), entry.getSpawnWeight(), entry.getSpawnRule(), entry.getEquipment());
    }

    @Override
    public void setPotentialSpawns(java.util.Collection<org.bukkit.block.spawner.SpawnerEntry> entries) {
        SpawnerEntries.setPotentialSpawns(raw, "spawn_potentials", entries);
    }

    @Override
    public java.util.List<org.bukkit.block.spawner.SpawnerEntry> getPotentialSpawns() { return SpawnerEntries.getPotentialSpawns(raw, "spawn_potentials"); }

    @Override public float getBaseSpawnsBeforeCooldown() { return totalMobs; }

    @Override public void setBaseSpawnsBeforeCooldown(float v) { totalMobs = v; }

    @Override public float getBaseSimultaneousEntities() { return simultaneousMobs; }

    @Override public void setBaseSimultaneousEntities(float v) { simultaneousMobs = v; }

    @Override public float getAdditionalSpawnsBeforeCooldown() { return totalMobsAddedPerPlayer; }

    @Override public void setAdditionalSpawnsBeforeCooldown(float v) { totalMobsAddedPerPlayer = v; }

    @Override public float getAdditionalSimultaneousEntities() { return simultaneousMobsAddedPerPlayer; }

    @Override public void setAdditionalSimultaneousEntities(float v) { simultaneousMobsAddedPerPlayer = v; }

    @Override public int getDelay() { return ticksBetweenSpawn; }

    @Override
    public void setDelay(int delay) {
        com.google.common.base.Preconditions.checkArgument(delay >= 0, "Delay cannot be less than 0");
        ticksBetweenSpawn = delay;
    }

    @Override public int getRequiredPlayerRange() { return owner.getRequiredPlayerRange(); }

    @Override public void setRequiredPlayerRange(int range) { owner.setRequiredPlayerRange(range); }

    @Override public int getSpawnRange() { return spawnRange; }

    @Override public void setSpawnRange(int range) { spawnRange = range; }

    @Override
    public Map<LootTable, Integer> getPossibleRewards() {
        Map<LootTable, Integer> out = new LinkedHashMap<>();
        rewards.forEach((id, w) -> {
            LootTable t = org.bukkit.Bukkit.getLootTable(NamespacedKey.fromString(id));
            if (t != null) out.put(t, w);
        });
        return out;
    }

    private static String idOf(LootTable t) { return t.getKey().toString(); }

    @Override
    public void addPossibleReward(LootTable table, int weight) {
        com.google.common.base.Preconditions.checkArgument(table != null, "Table cannot be null");
        com.google.common.base.Preconditions.checkArgument(weight >= 1, "Weight must be at least 1");
        rewards.put(idOf(table), weight);
    }

    @Override
    public void removePossibleReward(LootTable table) {
        com.google.common.base.Preconditions.checkArgument(table != null, "Key cannot be null");
        rewards.remove(idOf(table));
    }

    @Override
    public void setPossibleRewards(Map<LootTable, Integer> map) {
        com.google.common.base.Preconditions.checkArgument(map != null, "Map cannot be null");
        rewards.clear();
        map.forEach(this::addPossibleReward);
    }
}
