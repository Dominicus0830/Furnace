package net.minecraft.world.effect;

import org.domi.furnace.compat.nms.NmsMobEffects;

/**
 * 바닐라 상태 효과 상수(Mojang 이름 shim, easy-nms E4c-1b). 33개, 바닐라 1.20.1 선언 순서 그대로다.
 * 값은 {@code BuiltInRegistries.MOB_EFFECT} 에 등록된 객체다.
 */
public final class MobEffects {

    private MobEffects() {}

    public static final MobEffect MOVEMENT_SPEED = NmsMobEffects.effect("minecraft:speed");
    public static final MobEffect MOVEMENT_SLOWDOWN = NmsMobEffects.effect("minecraft:slowness");
    public static final MobEffect DIG_SPEED = NmsMobEffects.effect("minecraft:haste");
    public static final MobEffect DIG_SLOWDOWN = NmsMobEffects.effect("minecraft:mining_fatigue");
    public static final MobEffect DAMAGE_BOOST = NmsMobEffects.effect("minecraft:strength");
    public static final MobEffect HEAL = NmsMobEffects.effect("minecraft:instant_health");
    public static final MobEffect HARM = NmsMobEffects.effect("minecraft:instant_damage");
    public static final MobEffect JUMP = NmsMobEffects.effect("minecraft:jump_boost");
    public static final MobEffect CONFUSION = NmsMobEffects.effect("minecraft:nausea");
    public static final MobEffect REGENERATION = NmsMobEffects.effect("minecraft:regeneration");
    public static final MobEffect DAMAGE_RESISTANCE = NmsMobEffects.effect("minecraft:resistance");
    public static final MobEffect FIRE_RESISTANCE = NmsMobEffects.effect("minecraft:fire_resistance");
    public static final MobEffect WATER_BREATHING = NmsMobEffects.effect("minecraft:water_breathing");
    public static final MobEffect INVISIBILITY = NmsMobEffects.effect("minecraft:invisibility");
    public static final MobEffect BLINDNESS = NmsMobEffects.effect("minecraft:blindness");
    public static final MobEffect NIGHT_VISION = NmsMobEffects.effect("minecraft:night_vision");
    public static final MobEffect HUNGER = NmsMobEffects.effect("minecraft:hunger");
    public static final MobEffect WEAKNESS = NmsMobEffects.effect("minecraft:weakness");
    public static final MobEffect POISON = NmsMobEffects.effect("minecraft:poison");
    public static final MobEffect WITHER = NmsMobEffects.effect("minecraft:wither");
    public static final MobEffect HEALTH_BOOST = NmsMobEffects.effect("minecraft:health_boost");
    public static final MobEffect ABSORPTION = NmsMobEffects.effect("minecraft:absorption");
    public static final MobEffect SATURATION = NmsMobEffects.effect("minecraft:saturation");
    public static final MobEffect GLOWING = NmsMobEffects.effect("minecraft:glowing");
    public static final MobEffect LEVITATION = NmsMobEffects.effect("minecraft:levitation");
    public static final MobEffect LUCK = NmsMobEffects.effect("minecraft:luck");
    public static final MobEffect UNLUCK = NmsMobEffects.effect("minecraft:unluck");
    public static final MobEffect SLOW_FALLING = NmsMobEffects.effect("minecraft:slow_falling");
    public static final MobEffect CONDUIT_POWER = NmsMobEffects.effect("minecraft:conduit_power");
    public static final MobEffect DOLPHINS_GRACE = NmsMobEffects.effect("minecraft:dolphins_grace");
    public static final MobEffect BAD_OMEN = NmsMobEffects.effect("minecraft:bad_omen");
    public static final MobEffect HERO_OF_THE_VILLAGE = NmsMobEffects.effect("minecraft:hero_of_the_village");
    public static final MobEffect DARKNESS = NmsMobEffects.effect("minecraft:darkness");
}
