package org.bukkit.entity;

/** 동물(Bukkit 계층 이름). 사랑 모드·번식 원인·번식 먹이(Paper CraftAnimals). */
public interface Animals extends Breedable {

    /** 사랑 모드를 건 플레이어 UUID(없으면 null). */
    java.util.UUID getBreedCause();

    void setBreedCause(java.util.UUID uuid);

    /** 사랑 모드인가(남은 틱 > 0). */
    boolean isLoveMode();

    int getLoveModeTicks();

    /** 0 이상. */
    void setLoveModeTicks(int ticks);

    /** 이 동물의 번식 먹이인가(바닐라 isFood). */
    boolean isBreedItem(org.bukkit.inventory.ItemStack stack);

    boolean isBreedItem(org.bukkit.Material material);
}
