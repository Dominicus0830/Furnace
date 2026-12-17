package org.bukkit.spawner;

/** Paper 1.21.1 Spawner. */
public interface Spawner extends BaseSpawner {

    @Override
    void setDelay(int delay);

    int getMinSpawnDelay();

    void setMinSpawnDelay(int delay);

    int getMaxSpawnDelay();

    void setMaxSpawnDelay(int delay);

    int getSpawnCount();

    void setSpawnCount(int spawnCount);

    int getMaxNearbyEntities();

    void setMaxNearbyEntities(int maxNearbyEntities);

    /** Paper: 근처에 스폰을 일으키는 플레이어가 있어 스포너가 도는지. */
    boolean isActivated();

    /** Paper: 지연을 [최소, 최대) 에서 새로 고른다(바닐라 delay). */
    void resetTimer();

    /** Paper: 이 아이템을 떨어뜨리는 스포너로(공기·null 은 거절). */
    void setSpawnedItem(org.bukkit.inventory.ItemStack itemStack);
}
