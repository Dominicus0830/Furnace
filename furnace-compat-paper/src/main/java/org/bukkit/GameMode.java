package org.bukkit;

public enum GameMode {
    CREATIVE(1), SURVIVAL(0), ADVENTURE(2), SPECTATOR(3);

    private final int value;

    GameMode(int value) { this.value = value; }

    /** 바닐라 게임 모드 번호. */
    public int getValue() { return value; }

    /** Paper: 크리에이티브·관전은 다치지 않는다. */
    public boolean isInvulnerable() { return this == CREATIVE || this == SPECTATOR; }

    public static GameMode getByValue(int value) {
        for (GameMode m : values()) if (m.value == value) return m;
        return null;
    }
}
