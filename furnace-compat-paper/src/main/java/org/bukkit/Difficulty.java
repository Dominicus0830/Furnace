package org.bukkit;

import java.util.Map;

/** Bukkit 난이도(Paper 1.21.1 과 같다 — 값 0~3, 번역 키 options.difficulty.이름). */
public enum Difficulty implements net.kyori.adventure.translation.Translatable {
    PEACEFUL(0),
    EASY(1),
    NORMAL(2),
    HARD(3);

    private final int value;
    private static final Map<Integer, Difficulty> BY_ID = com.google.common.collect.Maps.newHashMap();

    Difficulty(int value) { this.value = value; }

    @Deprecated
    public int getValue() { return value; }

    @Override
    public String translationKey() { return "options.difficulty." + name().toLowerCase(java.util.Locale.ENGLISH); }

    @Deprecated
    public static Difficulty getByValue(int value) { return BY_ID.get(value); }

    static {
        for (Difficulty d : values()) BY_ID.put(d.value, d);
    }
}
