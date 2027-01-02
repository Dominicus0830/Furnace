// 이 파일은 tools/compat/gen-paper-registry-keys.py 가 만든다 — 손으로 고치지 않는다.
// Paper API 1.21.4 AttributeKeys: 레지스트리 항목마다 키 상수 하나(이름 = 키 대문자).
package io.papermc.paper.registry.keys;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;

public final class AttributeKeys {

    public static final TypedKey<org.bukkit.attribute.Attribute> ARMOR = create(Key.key("armor"));
    public static final TypedKey<org.bukkit.attribute.Attribute> ARMOR_TOUGHNESS = create(Key.key("armor_toughness"));
    public static final TypedKey<org.bukkit.attribute.Attribute> ATTACK_DAMAGE = create(Key.key("attack_damage"));
    public static final TypedKey<org.bukkit.attribute.Attribute> ATTACK_KNOCKBACK = create(Key.key("attack_knockback"));
    public static final TypedKey<org.bukkit.attribute.Attribute> ATTACK_SPEED = create(Key.key("attack_speed"));
    public static final TypedKey<org.bukkit.attribute.Attribute> BLOCK_BREAK_SPEED = create(Key.key("block_break_speed"));
    public static final TypedKey<org.bukkit.attribute.Attribute> BLOCK_INTERACTION_RANGE = create(Key.key("block_interaction_range"));
    public static final TypedKey<org.bukkit.attribute.Attribute> BURNING_TIME = create(Key.key("burning_time"));
    public static final TypedKey<org.bukkit.attribute.Attribute> CAMERA_DISTANCE = create(Key.key("camera_distance"));
    public static final TypedKey<org.bukkit.attribute.Attribute> ENTITY_INTERACTION_RANGE = create(Key.key("entity_interaction_range"));
    public static final TypedKey<org.bukkit.attribute.Attribute> EXPLOSION_KNOCKBACK_RESISTANCE = create(Key.key("explosion_knockback_resistance"));
    public static final TypedKey<org.bukkit.attribute.Attribute> FALL_DAMAGE_MULTIPLIER = create(Key.key("fall_damage_multiplier"));
    public static final TypedKey<org.bukkit.attribute.Attribute> FLYING_SPEED = create(Key.key("flying_speed"));
    public static final TypedKey<org.bukkit.attribute.Attribute> FOLLOW_RANGE = create(Key.key("follow_range"));
    public static final TypedKey<org.bukkit.attribute.Attribute> GRAVITY = create(Key.key("gravity"));
    public static final TypedKey<org.bukkit.attribute.Attribute> JUMP_STRENGTH = create(Key.key("jump_strength"));
    public static final TypedKey<org.bukkit.attribute.Attribute> KNOCKBACK_RESISTANCE = create(Key.key("knockback_resistance"));
    public static final TypedKey<org.bukkit.attribute.Attribute> LUCK = create(Key.key("luck"));
    public static final TypedKey<org.bukkit.attribute.Attribute> MAX_ABSORPTION = create(Key.key("max_absorption"));
    public static final TypedKey<org.bukkit.attribute.Attribute> MAX_HEALTH = create(Key.key("max_health"));
    public static final TypedKey<org.bukkit.attribute.Attribute> MINING_EFFICIENCY = create(Key.key("mining_efficiency"));
    public static final TypedKey<org.bukkit.attribute.Attribute> MOVEMENT_EFFICIENCY = create(Key.key("movement_efficiency"));
    public static final TypedKey<org.bukkit.attribute.Attribute> MOVEMENT_SPEED = create(Key.key("movement_speed"));
    public static final TypedKey<org.bukkit.attribute.Attribute> OXYGEN_BONUS = create(Key.key("oxygen_bonus"));
    public static final TypedKey<org.bukkit.attribute.Attribute> SAFE_FALL_DISTANCE = create(Key.key("safe_fall_distance"));
    public static final TypedKey<org.bukkit.attribute.Attribute> SCALE = create(Key.key("scale"));
    public static final TypedKey<org.bukkit.attribute.Attribute> SNEAKING_SPEED = create(Key.key("sneaking_speed"));
    public static final TypedKey<org.bukkit.attribute.Attribute> SPAWN_REINFORCEMENTS = create(Key.key("spawn_reinforcements"));
    public static final TypedKey<org.bukkit.attribute.Attribute> STEP_HEIGHT = create(Key.key("step_height"));
    public static final TypedKey<org.bukkit.attribute.Attribute> SUBMERGED_MINING_SPEED = create(Key.key("submerged_mining_speed"));
    public static final TypedKey<org.bukkit.attribute.Attribute> SWEEPING_DAMAGE_RATIO = create(Key.key("sweeping_damage_ratio"));
    public static final TypedKey<org.bukkit.attribute.Attribute> TEMPT_RANGE = create(Key.key("tempt_range"));
    public static final TypedKey<org.bukkit.attribute.Attribute> WATER_MOVEMENT_EFFICIENCY = create(Key.key("water_movement_efficiency"));
    public static final TypedKey<org.bukkit.attribute.Attribute> WAYPOINT_RECEIVE_RANGE = create(Key.key("waypoint_receive_range"));
    public static final TypedKey<org.bukkit.attribute.Attribute> WAYPOINT_TRANSMIT_RANGE = create(Key.key("waypoint_transmit_range"));

    private static TypedKey<org.bukkit.attribute.Attribute> create(final Key key) {
        return TypedKey.create(RegistryKey.ATTRIBUTE, key);
    }

    private AttributeKeys() {
    }
}
