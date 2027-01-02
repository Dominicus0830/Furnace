// 이 파일은 tools/compat/gen-bukkit-values.py 가 만든다 — 손으로 고치지 않는다.
// attribute 레지스트리 1.21.4 의 35 종.
package org.bukkit.attribute;

import com.google.common.base.Preconditions; // api-copy:import
import com.google.common.collect.Lists; // api-copy:import
import io.papermc.paper.registry.RegistryKey; // api-copy:import
import java.util.Locale; // api-copy:import
import org.bukkit.Bukkit; // api-copy:import
import org.bukkit.Keyed; // api-copy:import
import org.bukkit.NamespacedKey; // api-copy:import
import org.bukkit.Registry; // api-copy:import
import org.bukkit.Translatable; // api-copy:import
import org.bukkit.util.OldEnum; // api-copy:import
import org.jetbrains.annotations.NotNull; // api-copy:import
public interface Attribute extends org.bukkit.util.OldEnum<Attribute>, org.bukkit.Keyed, org.bukkit.Translatable, net.kyori.adventure.translation.Translatable {

    Attribute MAX_HEALTH = org.bukkit.craftbukkit.attribute.CraftAttribute.create("max_health");
    Attribute FOLLOW_RANGE = org.bukkit.craftbukkit.attribute.CraftAttribute.create("follow_range");
    Attribute KNOCKBACK_RESISTANCE = org.bukkit.craftbukkit.attribute.CraftAttribute.create("knockback_resistance");
    Attribute MOVEMENT_SPEED = org.bukkit.craftbukkit.attribute.CraftAttribute.create("movement_speed");
    Attribute FLYING_SPEED = org.bukkit.craftbukkit.attribute.CraftAttribute.create("flying_speed");
    Attribute ATTACK_DAMAGE = org.bukkit.craftbukkit.attribute.CraftAttribute.create("attack_damage");
    Attribute ATTACK_KNOCKBACK = org.bukkit.craftbukkit.attribute.CraftAttribute.create("attack_knockback");
    Attribute ATTACK_SPEED = org.bukkit.craftbukkit.attribute.CraftAttribute.create("attack_speed");
    Attribute ARMOR = org.bukkit.craftbukkit.attribute.CraftAttribute.create("armor");
    Attribute ARMOR_TOUGHNESS = org.bukkit.craftbukkit.attribute.CraftAttribute.create("armor_toughness");
    Attribute FALL_DAMAGE_MULTIPLIER = org.bukkit.craftbukkit.attribute.CraftAttribute.create("fall_damage_multiplier");
    Attribute LUCK = org.bukkit.craftbukkit.attribute.CraftAttribute.create("luck");
    Attribute MAX_ABSORPTION = org.bukkit.craftbukkit.attribute.CraftAttribute.create("max_absorption");
    Attribute SAFE_FALL_DISTANCE = org.bukkit.craftbukkit.attribute.CraftAttribute.create("safe_fall_distance");
    Attribute SCALE = org.bukkit.craftbukkit.attribute.CraftAttribute.create("scale");
    Attribute STEP_HEIGHT = org.bukkit.craftbukkit.attribute.CraftAttribute.create("step_height");
    Attribute GRAVITY = org.bukkit.craftbukkit.attribute.CraftAttribute.create("gravity");
    Attribute JUMP_STRENGTH = org.bukkit.craftbukkit.attribute.CraftAttribute.create("jump_strength");
    Attribute BURNING_TIME = org.bukkit.craftbukkit.attribute.CraftAttribute.create("burning_time");
    Attribute CAMERA_DISTANCE = org.bukkit.craftbukkit.attribute.CraftAttribute.create("camera_distance");
    Attribute EXPLOSION_KNOCKBACK_RESISTANCE = org.bukkit.craftbukkit.attribute.CraftAttribute.create("explosion_knockback_resistance");
    Attribute MOVEMENT_EFFICIENCY = org.bukkit.craftbukkit.attribute.CraftAttribute.create("movement_efficiency");
    Attribute OXYGEN_BONUS = org.bukkit.craftbukkit.attribute.CraftAttribute.create("oxygen_bonus");
    Attribute WATER_MOVEMENT_EFFICIENCY = org.bukkit.craftbukkit.attribute.CraftAttribute.create("water_movement_efficiency");
    Attribute TEMPT_RANGE = org.bukkit.craftbukkit.attribute.CraftAttribute.create("tempt_range");
    Attribute BLOCK_INTERACTION_RANGE = org.bukkit.craftbukkit.attribute.CraftAttribute.create("block_interaction_range");
    Attribute ENTITY_INTERACTION_RANGE = org.bukkit.craftbukkit.attribute.CraftAttribute.create("entity_interaction_range");
    Attribute BLOCK_BREAK_SPEED = org.bukkit.craftbukkit.attribute.CraftAttribute.create("block_break_speed");
    Attribute MINING_EFFICIENCY = org.bukkit.craftbukkit.attribute.CraftAttribute.create("mining_efficiency");
    Attribute SNEAKING_SPEED = org.bukkit.craftbukkit.attribute.CraftAttribute.create("sneaking_speed");
    Attribute SUBMERGED_MINING_SPEED = org.bukkit.craftbukkit.attribute.CraftAttribute.create("submerged_mining_speed");
    Attribute SWEEPING_DAMAGE_RATIO = org.bukkit.craftbukkit.attribute.CraftAttribute.create("sweeping_damage_ratio");
    Attribute SPAWN_REINFORCEMENTS = org.bukkit.craftbukkit.attribute.CraftAttribute.create("spawn_reinforcements");
    Attribute WAYPOINT_TRANSMIT_RANGE = org.bukkit.craftbukkit.attribute.CraftAttribute.create("waypoint_transmit_range");
    Attribute WAYPOINT_RECEIVE_RANGE = org.bukkit.craftbukkit.attribute.CraftAttribute.create("waypoint_receive_range");

    /** 이름(상수 이름)으로 찾는다. 없으면 IllegalArgumentException, null 은 NullPointerException(열거형과 같다). */
    static Attribute valueOf(String name) { return org.bukkit.craftbukkit.attribute.CraftAttribute.valueOf(name); }

    /** 선언 순서의 새 배열. */
    static Attribute[] values() { return org.bukkit.craftbukkit.attribute.CraftAttribute.values(); }

    /** 번역 키(attribute.name.max_health). */
    @Override
    @Deprecated
    default String getTranslationKey() { return "attribute.name." + getKey().getKey(); }

    @Override
    default String translationKey() { return getTranslationKey(); }

    /** 호환 모듈 전용 — 키로 찾기(없으면 null). */
    static Attribute byKey(org.bukkit.NamespacedKey key) {
        if (key == null) return null;
        values();   // 상수를 먼저 만든다
        return org.bukkit.craftbukkit.attribute.CraftAttribute.byKey(key);
    }

    // api-copy:begin Sentiment
    /**
     * An attribute sentiment describes the intent behind the attribute, meaning
     * whether it is supposed to be a positive, neutral, or negative attribute.
     */
    enum Sentiment {
        // Start generate - AttributeSentiment
        // @GeneratedFrom 1.21.8
        POSITIVE,
        NEUTRAL,
        NEGATIVE;
        // End generate - AttributeSentiment
    }
    // api-copy:end Sentiment
}
