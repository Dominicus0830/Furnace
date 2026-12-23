// 바이옴 몹 스폰(종류별 목록·비용)을 서버 바이옴 정의와 바닐라 형식(MobSpawnSettings) 사이에서 옮긴다.
package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.MobSpawnSettings.MobSpawnCost;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import org.domi.furnace.api.worldgen.BiomeDefinition;
import org.domi.furnace.api.worldgen.SpawnCategory;

public final class NmsMobSpawns {

    private NmsMobSpawns() {}

    /** 종류별 스폰 목록(정의에 적힌 순서 그대로 — 무작위 고르기가 순서를 따른다). 바닐라 형식이 없는 플러그인 종류는 빠진다. */
    public static Map<MobCategory, WeightedRandomList<SpawnerData>> lists(BiomeDefinition source) {
        if (source.spawners().isEmpty()) return Map.of();
        return new NmsWorldgen.LazyMap<>("MobSpawnSettings#spawners", () -> {
            Map<MobCategory, WeightedRandomList<SpawnerData>> out = new EnumMap<>(MobCategory.class);
            source.spawners().forEach((category, list) -> {
                List<SpawnerData> entries = new ArrayList<>(list.size());
                for (var s : list) {
                    EntityType.byString(s.entityType()).ifPresent(type -> entries.add(new SpawnerData(type, s.weight(), s.minCount(), s.maxCount())));
                }
                out.put(MobCategory.valueOf(category.name()), WeightedRandomList.create(entries));
            });
            return Collections.unmodifiableMap(out);
        });
    }

    /** 몹 종류별 스폰 비용. */
    public static Map<EntityType<?>, MobSpawnCost> costs(BiomeDefinition source) {
        if (source.spawnCosts().isEmpty()) return Map.of();
        return new NmsWorldgen.LazyMap<>("MobSpawnSettings#mobSpawnCosts", () -> {
            Map<EntityType<?>, MobSpawnCost> out = new LinkedHashMap<>();
            source.spawnCosts().forEach((name, cost) -> EntityType.byString(name).ifPresent(type -> out.put(type, new MobSpawnCost(cost.energyBudget(), cost.charge()))));
            return Collections.unmodifiableMap(out);
        });
    }

    /** 바닐라 빌더로 만든 스폰 설정 → 서버 정의(스폰 부분만 뜻이 있다). */
    public static BiomeDefinition definition(float creatureProbability, Map<MobCategory, WeightedRandomList<SpawnerData>> lists, Map<EntityType<?>, MobSpawnCost> costs) {
        BiomeDefinition.Builder out = BiomeDefinition.builder().creatureSpawnProbability(creatureProbability);
        lists.forEach((category, list) -> {
            for (SpawnerData s : list.unwrap()) {
                out.spawner(SpawnCategory.valueOf(category.name()), EntityType.getKey(s.type).toString(), s.getWeight().asInt(), s.minCount, s.maxCount);
            }
        });
        costs.forEach((type, cost) -> out.spawnCost(EntityType.getKey(type).toString(), cost.energyBudget(), cost.charge()));
        return out.build();
    }
}
