package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.NamespacedKey;
import org.bukkit.block.spawner.SpawnRule;
import org.bukkit.block.spawner.SpawnerEntry;
import org.bukkit.entity.EntitySnapshot;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.loot.LootTable;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;

/**
 * Paper CraftCreatureSpawner 의 EntitySnapshot·SpawnerEntry 다리: 스포너 NBT 의 스폰 데이터 {entity, custom_spawn_rules?, equipment?} 와 후보 목록
 * [{data, weight}] 를 읽고 쓴다. 생성기 블록·스포너 수레·시련 생성기가 같이 쓴다(저장 꼴만 다르다).
 */
public final class SpawnerEntries {
    private SpawnerEntries() {}

    private static final String[] SLOT_NAMES = {"mainhand", "offhand", "feet", "legs", "chest", "head", "body"};

    private static String slotName(EquipmentSlot s) {
        return switch (s) {
            case HAND -> "mainhand";
            case OFF_HAND -> "offhand";
            case FEET -> "feet";
            case LEGS -> "legs";
            case CHEST -> "chest";
            case HEAD -> "head";
            case BODY -> "body";
            case SADDLE -> "saddle";
        };
    }

    private static EquipmentSlot slotOf(String name) {
        return switch (name) {
            case "mainhand" -> EquipmentSlot.HAND;
            case "offhand" -> EquipmentSlot.OFF_HAND;
            case "feet" -> EquipmentSlot.FEET;
            case "legs" -> EquipmentSlot.LEGS;
            case "chest" -> EquipmentSlot.CHEST;
            case "head" -> EquipmentSlot.HEAD;
            case "body" -> EquipmentSlot.BODY;
            case "saddle" -> EquipmentSlot.SADDLE;
            default -> null;
        };
    }

    /** Paper CraftEntitySnapshot.create(tag): 빈 태그·모르는 종류면 null. */
    public static EntitySnapshot snapshot(NbtCompound entity) {
        if (entity == null || entity.isEmpty()) return null;
        return org.bukkit.craftbukkit.entity.CraftEntitySnapshot.create((net.minecraft.nbt.CompoundTag) net.minecraft.nbt.NbtBridge.fromFurnace(entity));
    }

    public static NbtCompound entityTag(EntitySnapshot s) {
        return (NbtCompound) net.minecraft.nbt.NbtBridge.toFurnace(((org.bukkit.craftbukkit.entity.CraftEntitySnapshot) s).getData());
    }

    /** 스폰 데이터 하나: 엔티티 + (있으면) 스폰 규칙·장비. */
    public static NbtCompound spawnData(EntitySnapshot snapshot, SpawnRule rule, SpawnerEntry.Equipment equipment) {
        NbtCompound d = new NbtCompound().putCompound("entity", entityTag(snapshot).copy());
        if (rule != null) {
            d.putCompound("custom_spawn_rules", new NbtCompound()
                    .putCompound("block_light_limit", range(rule.getMinBlockLight(), rule.getMaxBlockLight()))
                    .putCompound("sky_light_limit", range(rule.getMinSkyLight(), rule.getMaxSkyLight())));
        }
        if (equipment != null) {
            NbtCompound chances = new NbtCompound();
            equipment.getDropChances().forEach((slot, chance) -> chances.putFloat(slotName(slot), chance));
            d.putCompound("equipment", new NbtCompound().putString("loot_table", equipment.getEquipmentLootTable().getKey().toString())
                    .putCompound("slot_drop_chances", chances));
        }
        return d;
    }

    private static NbtCompound range(int min, int max) { return new NbtCompound().putInt("min_inclusive", min).putInt("max_inclusive", max); }

    private static int bound(NbtCompound limit, String key, int def) { return limit.contains(key) ? limit.getInt(key) : def; }

    /** 스폰 데이터의 규칙(없으면 null). 빠진 한계는 0~15. */
    public static SpawnRule rule(NbtCompound data) {
        if (!(data.get("custom_spawn_rules") instanceof NbtCompound r)) return null;
        NbtCompound b = r.getCompound("block_light_limit"), s = r.getCompound("sky_light_limit");
        return new SpawnRule(bound(b, "min_inclusive", 0), bound(b, "max_inclusive", 15), bound(s, "min_inclusive", 0), bound(s, "max_inclusive", 15));
    }

    /** 스폰 데이터의 장비(없으면 null). 낙하 확률이 숫자 하나면 모든 칸에 같게(바닐라 코덱). */
    public static SpawnerEntry.Equipment equipment(NbtCompound data) {
        if (!(data.get("equipment") instanceof NbtCompound e) || !e.contains("loot_table")) return null;
        LootTable table = org.bukkit.Bukkit.getLootTable(NamespacedKey.fromString(e.getString("loot_table")));
        if (table == null) return null;
        Map<EquipmentSlot, Float> chances = new HashMap<>();
        Object c = e.get("slot_drop_chances");
        if (c instanceof NbtCompound m) {
            for (String k : m.keys()) if (slotOf(k) != null) chances.put(slotOf(k), m.getFloat(k));
        } else if (c instanceof Number n) {
            for (String k : SLOT_NAMES) chances.put(slotOf(k), n.floatValue());
        }
        return new SpawnerEntry.Equipment(table, chances);
    }

    // ---- BaseSpawner 몸: dataHolder[dataKey] = 다음 스폰 데이터, potHolder[potKey] = 후보 목록

    public static EntitySnapshot getSpawnedEntity(NbtCompound dataHolder, String dataKey) {
        return dataHolder.get(dataKey) instanceof NbtCompound d ? snapshot(d.getCompound("entity")) : null;
    }

    /** Paper setSpawnedEntity: null 이면 후보를 비우고 빈 스폰 데이터, 아니면 그 하나만(무게 1)이 다음 데이터이자 후보. */
    public static void setSpawnedEntity(NbtCompound dataHolder, String dataKey, NbtCompound potHolder, String potKey,
                                        EntitySnapshot snapshot, SpawnRule rule, SpawnerEntry.Equipment equipment) {
        if (snapshot == null) {
            potHolder.putList(potKey, new NbtList());
            dataHolder.putCompound(dataKey, new NbtCompound().putCompound("entity", new NbtCompound()));
            return;
        }
        NbtCompound d = spawnData(snapshot, rule, equipment);
        dataHolder.putCompound(dataKey, d);
        potHolder.putList(potKey, NbtList.of(new NbtCompound().putCompound("data", d.copy()).putInt("weight", 1)));
    }

    public static void addPotentialSpawn(NbtCompound potHolder, String potKey, EntitySnapshot snapshot, int weight, SpawnRule rule,
                                         SpawnerEntry.Equipment equipment) {
        com.google.common.base.Preconditions.checkArgument(snapshot != null, "Snapshot cannot be null");
        NbtList list = potHolder.getList(potKey).copy();
        list.add(new NbtCompound().putCompound("data", spawnData(snapshot, rule, equipment)).putInt("weight", weight));
        potHolder.putList(potKey, list);
    }

    public static void setPotentialSpawns(NbtCompound potHolder, String potKey, Collection<SpawnerEntry> entries) {
        com.google.common.base.Preconditions.checkArgument(entries != null, "Entries cannot be null");
        NbtList list = new NbtList();
        for (SpawnerEntry e : entries) {
            list.add(new NbtCompound().putCompound("data", spawnData(e.getSnapshot(), e.getSpawnRule(), e.getEquipment())).putInt("weight", e.getSpawnWeight()));
        }
        potHolder.putList(potKey, list);
    }

    public static List<SpawnerEntry> getPotentialSpawns(NbtCompound potHolder, String potKey) {
        List<SpawnerEntry> out = new ArrayList<>();
        NbtList l = potHolder.getList(potKey);
        for (int i = 0; i < l.size(); i++) {
            NbtCompound item = l.getCompound(i), data = item.getCompound("data");
            EntitySnapshot s = snapshot(data.getCompound("entity"));
            if (s != null) out.add(new SpawnerEntry(s, item.getInt("weight"), rule(data), equipment(data)));
        }
        return out;
    }
}
