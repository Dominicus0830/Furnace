package net.minecraft.world.entity.ai.attributes;

import net.minecraft.core.Holder;
import org.domi.furnace.compat.nms.NmsAttributes;

/**
 * 바닐라 속성 상수(Mojang 이름 shim, NMS shim 3번 묶음). 31개, 바닐라 1.21.1 선언 순서·타입(Holder&lt;Attribute&gt;) 그대로다.
 * 값은 {@code BuiltInRegistries.ATTRIBUTE} 의 등록된 손잡이(Holder.Reference)다.
 */
class Attributes {

    public static final Holder<Attribute> ARMOR = NmsAttributes.holder("minecraft:armor");
    public static final Holder<Attribute> ARMOR_TOUGHNESS = NmsAttributes.holder("minecraft:armor_toughness");
    public static final Holder<Attribute> ATTACK_DAMAGE = NmsAttributes.holder("minecraft:attack_damage");
    public static final Holder<Attribute> ATTACK_KNOCKBACK = NmsAttributes.holder("minecraft:attack_knockback");
    public static final Holder<Attribute> ATTACK_SPEED = NmsAttributes.holder("minecraft:attack_speed");
    public static final Holder<Attribute> BLOCK_BREAK_SPEED = NmsAttributes.holder("minecraft:block_break_speed");
    public static final Holder<Attribute> BLOCK_INTERACTION_RANGE = NmsAttributes.holder("minecraft:block_interaction_range");
    public static final Holder<Attribute> BURNING_TIME = NmsAttributes.holder("minecraft:burning_time");
    public static final Holder<Attribute> EXPLOSION_KNOCKBACK_RESISTANCE = NmsAttributes.holder("minecraft:explosion_knockback_resistance");
    public static final Holder<Attribute> CAMERA_DISTANCE = NmsAttributes.holder("minecraft:camera_distance");
    public static final Holder<Attribute> ENTITY_INTERACTION_RANGE = NmsAttributes.holder("minecraft:entity_interaction_range");
    public static final Holder<Attribute> FALL_DAMAGE_MULTIPLIER = NmsAttributes.holder("minecraft:fall_damage_multiplier");
    public static final Holder<Attribute> FLYING_SPEED = NmsAttributes.holder("minecraft:flying_speed");
    public static final Holder<Attribute> FOLLOW_RANGE = NmsAttributes.holder("minecraft:follow_range");
    public static final Holder<Attribute> GRAVITY = NmsAttributes.holder("minecraft:gravity");
    public static final Holder<Attribute> JUMP_STRENGTH = NmsAttributes.holder("minecraft:jump_strength");
    public static final Holder<Attribute> KNOCKBACK_RESISTANCE = NmsAttributes.holder("minecraft:knockback_resistance");
    public static final Holder<Attribute> LUCK = NmsAttributes.holder("minecraft:luck");
    public static final Holder<Attribute> MAX_ABSORPTION = NmsAttributes.holder("minecraft:max_absorption");
    public static final Holder<Attribute> MAX_HEALTH = NmsAttributes.holder("minecraft:max_health");
    public static final Holder<Attribute> MINING_EFFICIENCY = NmsAttributes.holder("minecraft:mining_efficiency");
    public static final Holder<Attribute> MOVEMENT_EFFICIENCY = NmsAttributes.holder("minecraft:movement_efficiency");
    public static final Holder<Attribute> MOVEMENT_SPEED = NmsAttributes.holder("minecraft:movement_speed");
    public static final Holder<Attribute> OXYGEN_BONUS = NmsAttributes.holder("minecraft:oxygen_bonus");
    public static final Holder<Attribute> SAFE_FALL_DISTANCE = NmsAttributes.holder("minecraft:safe_fall_distance");
    public static final Holder<Attribute> SCALE = NmsAttributes.holder("minecraft:scale");
    public static final Holder<Attribute> SNEAKING_SPEED = NmsAttributes.holder("minecraft:sneaking_speed");
    public static final Holder<Attribute> SPAWN_REINFORCEMENTS_CHANCE = NmsAttributes.holder("minecraft:spawn_reinforcements");
    public static final Holder<Attribute> STEP_HEIGHT = NmsAttributes.holder("minecraft:step_height");
    public static final Holder<Attribute> SUBMERGED_MINING_SPEED = NmsAttributes.holder("minecraft:submerged_mining_speed");
    public static final Holder<Attribute> SWEEPING_DAMAGE_RATIO = NmsAttributes.holder("minecraft:sweeping_damage_ratio");
    public static final Holder<Attribute> TEMPT_RANGE = NmsAttributes.holder("minecraft:tempt_range");
    public static final Holder<Attribute> WATER_MOVEMENT_EFFICIENCY = NmsAttributes.holder("minecraft:water_movement_efficiency");
    public static final Holder<Attribute> WAYPOINT_TRANSMIT_RANGE = NmsAttributes.holder("minecraft:waypoint_transmit_range");
    public static final Holder<Attribute> WAYPOINT_RECEIVE_RANGE = NmsAttributes.holder("minecraft:waypoint_receive_range");

    public Attributes() {}
}
