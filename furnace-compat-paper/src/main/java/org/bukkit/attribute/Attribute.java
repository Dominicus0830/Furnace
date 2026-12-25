// 이 파일은 tools/compat/gen-bukkit-values.py 가 만든다 — 손으로 고치지 않는다.
// attribute 레지스트리 1.21.1 의 31 종(1.21.1 Bukkit 이름 GENERIC_·PLAYER_ 접두 그대로). 순서는 1.21.1 Bukkit 과 같다.
package org.bukkit.attribute;

import java.util.HashMap;
import java.util.Map;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;

public enum Attribute implements Keyed {
    GENERIC_MAX_HEALTH("max_health"),
    GENERIC_FOLLOW_RANGE("follow_range"),
    GENERIC_KNOCKBACK_RESISTANCE("knockback_resistance"),
    GENERIC_MOVEMENT_SPEED("movement_speed"),
    GENERIC_FLYING_SPEED("flying_speed"),
    GENERIC_ATTACK_DAMAGE("attack_damage"),
    GENERIC_ATTACK_KNOCKBACK("attack_knockback"),
    GENERIC_ATTACK_SPEED("attack_speed"),
    GENERIC_ARMOR("armor"),
    GENERIC_ARMOR_TOUGHNESS("armor_toughness"),
    GENERIC_FALL_DAMAGE_MULTIPLIER("fall_damage_multiplier"),
    GENERIC_LUCK("luck"),
    GENERIC_MAX_ABSORPTION("max_absorption"),
    GENERIC_SAFE_FALL_DISTANCE("safe_fall_distance"),
    GENERIC_SCALE("scale"),
    GENERIC_STEP_HEIGHT("step_height"),
    GENERIC_GRAVITY("gravity"),
    GENERIC_JUMP_STRENGTH("jump_strength"),
    GENERIC_BURNING_TIME("burning_time"),
    GENERIC_EXPLOSION_KNOCKBACK_RESISTANCE("explosion_knockback_resistance"),
    GENERIC_MOVEMENT_EFFICIENCY("movement_efficiency"),
    GENERIC_OXYGEN_BONUS("oxygen_bonus"),
    GENERIC_WATER_MOVEMENT_EFFICIENCY("water_movement_efficiency"),
    PLAYER_BLOCK_INTERACTION_RANGE("block_interaction_range"),
    PLAYER_ENTITY_INTERACTION_RANGE("entity_interaction_range"),
    PLAYER_BLOCK_BREAK_SPEED("block_break_speed"),
    PLAYER_MINING_EFFICIENCY("mining_efficiency"),
    PLAYER_SNEAKING_SPEED("sneaking_speed"),
    PLAYER_SUBMERGED_MINING_SPEED("submerged_mining_speed"),
    PLAYER_SWEEPING_DAMAGE_RATIO("sweeping_damage_ratio"),
    ZOMBIE_SPAWN_REINFORCEMENTS("spawn_reinforcements");

    private static final Map<NamespacedKey, Attribute> BY_KEY = new HashMap<>();

    static {
        for (Attribute a : values()) BY_KEY.put(a.key, a);
    }

    private final NamespacedKey key;

    Attribute(String key) { this.key = NamespacedKey.minecraft(key); }

    @Override
    public NamespacedKey getKey() { return key; }

    /** 번역 키(attribute.name.generic.max_health). */
    public String getTranslationKey() { return "attribute.name." + key.getKey(); }

    /** 호환 모듈 전용 — 키로 찾기(없으면 null). */
    public static Attribute byKey(NamespacedKey key) { return key == null ? null : BY_KEY.get(key); }
}
