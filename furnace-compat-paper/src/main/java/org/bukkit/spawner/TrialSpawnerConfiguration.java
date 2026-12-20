package org.bukkit.spawner;

import java.util.Map;
import org.bukkit.loot.LootTable;

/** Paper 1.21.1 TrialSpawnerConfiguration: 시련 생성기의 일반/불길한 설정 한 쪽. */
public interface TrialSpawnerConfiguration extends BaseSpawner {

    float getBaseSpawnsBeforeCooldown();

    void setBaseSpawnsBeforeCooldown(float amount);

    float getBaseSimultaneousEntities();

    void setBaseSimultaneousEntities(float amount);

    float getAdditionalSpawnsBeforeCooldown();

    void setAdditionalSpawnsBeforeCooldown(float amount);

    float getAdditionalSimultaneousEntities();

    void setAdditionalSimultaneousEntities(float amount);

    Map<LootTable, Integer> getPossibleRewards();

    void addPossibleReward(LootTable table, int weight);

    void removePossibleReward(LootTable table);

    void setPossibleRewards(Map<LootTable, Integer> rewards);
}
