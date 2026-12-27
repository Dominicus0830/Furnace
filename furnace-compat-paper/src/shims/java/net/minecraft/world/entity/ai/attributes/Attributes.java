package net.minecraft.world.entity.ai.attributes;

import org.domi.furnace.compat.nms.NmsAttributes;

/**
 * 바닐라 속성 상수(Mojang 이름 shim, NMS shim 3번 묶음). 13개, 바닐라 1.20.1 선언 순서 그대로다.
 * 값은 {@code BuiltInRegistries.ATTRIBUTE} 에 등록된 객체다.
 */
class Attributes {

    public static final Attribute MAX_HEALTH = NmsAttributes.attribute("minecraft:generic.max_health");
    public static final Attribute FOLLOW_RANGE = NmsAttributes.attribute("minecraft:generic.follow_range");
    public static final Attribute KNOCKBACK_RESISTANCE = NmsAttributes.attribute("minecraft:generic.knockback_resistance");
    public static final Attribute MOVEMENT_SPEED = NmsAttributes.attribute("minecraft:generic.movement_speed");
    public static final Attribute FLYING_SPEED = NmsAttributes.attribute("minecraft:generic.flying_speed");
    public static final Attribute ATTACK_DAMAGE = NmsAttributes.attribute("minecraft:generic.attack_damage");
    public static final Attribute ATTACK_KNOCKBACK = NmsAttributes.attribute("minecraft:generic.attack_knockback");
    public static final Attribute ATTACK_SPEED = NmsAttributes.attribute("minecraft:generic.attack_speed");
    public static final Attribute ARMOR = NmsAttributes.attribute("minecraft:generic.armor");
    public static final Attribute ARMOR_TOUGHNESS = NmsAttributes.attribute("minecraft:generic.armor_toughness");
    public static final Attribute LUCK = NmsAttributes.attribute("minecraft:generic.luck");
    public static final Attribute SPAWN_REINFORCEMENTS_CHANCE = NmsAttributes.attribute("minecraft:zombie.spawn_reinforcements");
    public static final Attribute JUMP_STRENGTH = NmsAttributes.attribute("minecraft:horse.jump_strength");

    public Attributes() {}
}
