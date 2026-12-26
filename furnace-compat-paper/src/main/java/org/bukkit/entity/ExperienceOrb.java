package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Paper 1.21.1 ExperienceOrb: 경험치 구슬 — 값·합친 개수·생긴 까닭·원인 엔티티. */
public interface ExperienceOrb extends Entity {

    int getExperience();

    void setExperience(int value);





    /** Paper: 경험치 병에서 나왔는가. */
    default boolean isFromBottle() { return getSpawnReason() == SpawnReason.EXP_BOTTLE; }

    java.util.UUID getTriggerEntityId();

    java.util.UUID getSourceEntityId();

    SpawnReason getSpawnReason();

    /** Paper: 구슬이 생긴 까닭. */
    enum SpawnReason {
        PLAYER_DEATH,
        ENTITY_DEATH,
        FURNACE,
        BREED,
        VILLAGER_TRADE,
        FISHING,
        BLOCK_BREAK,
        CUSTOM,
        EXP_BOTTLE,
        GRINDSTONE,
        UNKNOWN
    }
}
