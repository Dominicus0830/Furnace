package org.bukkit.entity;

/** Paper API: 불길한 시련 방이 아이템을 내보내기 전에 머무는 보이지 않는 엔티티. */
public interface OminousItemSpawner extends Entity {

    /** 내보낼 아이템(사본). */
    org.bukkit.inventory.ItemStack getItem();

    void setItem(org.bukkit.inventory.ItemStack item);

    /** 엔티티 나이가 이 값이 되면 아이템을 내보낸다. */
    long getSpawnItemAfterTicks();

    void setSpawnItemAfterTicks(long ticks);
}
