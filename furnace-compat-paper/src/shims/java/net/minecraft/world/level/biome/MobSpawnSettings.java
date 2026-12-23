package net.minecraft.world.level.biome;

import java.util.Map;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import org.domi.furnace.api.worldgen.BiomeDefinition;

/**
 * 바이옴 몹 스폰 설정(Mojang 이름 shim). 서버 바이옴의 것은 서버 바이옴 정의의 스폰 부분(동물 확률·종류별 목록·비용)을 들고 다닌다 —
 * 늦은 바이옴({@code Biome.BiomeBuilder#mobSpawnSettings})이 부모 바이옴의 스폰을 물려받는 길. 바닐라 목록·비용 표는 처음 읽을 때 그 정의로 만든다.
 */
class MobSpawnSettings {

    /** 바닐라 EMPTY: 아무 몹도 없다(동물 확률 0.1). */
    public static final MobSpawnSettings EMPTY = new MobSpawnSettings(BiomeDefinition.builder().build());

    private final float creatureGenerationProbability;
    private final Map<MobCategory, WeightedRandomList<SpawnerData>> spawners;
    private final Map<EntityType<?>, MobSpawnCost> mobSpawnCosts;

    private final BiomeDefinition source;

    /** 바닐라 생성자(빌더 build 가 부른다). */
    MobSpawnSettings(float creatureGenerationProbability, Map<MobCategory, WeightedRandomList<SpawnerData>> spawners,
                     Map<EntityType<?>, MobSpawnCost> mobSpawnCosts) {
        this.creatureGenerationProbability = creatureGenerationProbability;
        this.spawners = spawners;
        this.mobSpawnCosts = mobSpawnCosts;
        this.source = null;
    }

    /** 호환 모듈 전용 — 스폰 부분을 읽을 정의. */
    public MobSpawnSettings(BiomeDefinition source) {
        this.creatureGenerationProbability = source.creatureSpawnProbability();
        this.spawners = org.domi.furnace.compat.nms.NmsMobSpawns.lists(source);
        this.mobSpawnCosts = org.domi.furnace.compat.nms.NmsMobSpawns.costs(source);
        this.source = source;
    }

    /** Furnace: 스폰 부분을 읽을 서버 정의. 바닐라 빌더로 만든 것이면 그 목록으로 만든다. */
    public BiomeDefinition furnaceSource() {
        return source != null ? source : org.domi.furnace.compat.nms.NmsMobSpawns.definition(creatureGenerationProbability, spawners, mobSpawnCosts);
    }

    public float getCreatureProbability() { return creatureGenerationProbability; }
}
