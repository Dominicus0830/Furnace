package org.bukkit.loot;

/** Paper 1.21.1 Lootable: 전리품 표를 가진 엔티티·블록 상태. */
public interface Lootable {

    /** 표를 바꾼다(null 이면 지운다). 씨앗은 그대로. */
    void setLootTable(LootTable table);

    /** 지금 표(없으면 null — 몹은 정해 두지 않았으면 종류 기본 표). */
    LootTable getLootTable();

    /** 표와 씨앗을 함께 바꾼다. */
    void setLootTable(LootTable table, long seed);

    default boolean hasLootTable() { return getLootTable() != null; }

    default void clearLootTable() { setLootTable(null); }

    void setSeed(long seed);

    long getSeed();
}
