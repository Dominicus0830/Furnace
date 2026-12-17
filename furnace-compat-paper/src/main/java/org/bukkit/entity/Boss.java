package org.bukkit.entity;

/** Paper 1.21.1 Boss. */
public interface Boss extends Entity {

    /** 보스바(엔더 드래곤은 전투가 없으면 null). */
    @org.jetbrains.annotations.Nullable org.bukkit.boss.BossBar getBossBar();
}
