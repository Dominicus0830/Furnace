package org.domi.furnace.compat.paper;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.potion.PotionEffectType.Category;

/** 번호·키·분류·즉시 여부·옛 이름·속성 수정치. */
public enum VanillaEffect {
    speed(Category.BENEFICIAL, "SPEED", new Modifier(Attribute.GENERIC_MOVEMENT_SPEED, "91AEAA56-376B-4498-935B-2F7F68070635", 0.20000000298023224D, AttributeModifier.Operation.MULTIPLY_SCALAR_1)),
    slowness(Category.HARMFUL, "SLOW", new Modifier(Attribute.GENERIC_MOVEMENT_SPEED, "7107DE5E-7CE8-4030-940E-514C1F160890", -0.15000000596046448D, AttributeModifier.Operation.MULTIPLY_SCALAR_1)),
    haste(Category.BENEFICIAL, "FAST_DIGGING", new Modifier(Attribute.GENERIC_ATTACK_SPEED, "AF8B6E3F-3328-4C0A-AA36-5BA2BB9DBEF3", 0.10000000149011612D, AttributeModifier.Operation.MULTIPLY_SCALAR_1)),
    mining_fatigue(Category.HARMFUL, "SLOW_DIGGING", new Modifier(Attribute.GENERIC_ATTACK_SPEED, "55FCED67-E92A-486E-9800-B47F202C4386", -0.10000000149011612D, AttributeModifier.Operation.MULTIPLY_SCALAR_1)),
    strength(Category.BENEFICIAL, "INCREASE_DAMAGE", new Modifier(Attribute.GENERIC_ATTACK_DAMAGE, "648D7064-6A60-4F59-8ABE-C2C23A6DD7A9", 3.0D, AttributeModifier.Operation.ADD_NUMBER)),
    instant_health(Category.BENEFICIAL, "HEAL", null),
    instant_damage(Category.HARMFUL, "HARM", null),
    jump_boost(Category.BENEFICIAL, "JUMP", null),
    nausea(Category.HARMFUL, "CONFUSION", null),
    regeneration(Category.BENEFICIAL, "REGENERATION", null),
    resistance(Category.BENEFICIAL, "DAMAGE_RESISTANCE", null),
    fire_resistance(Category.BENEFICIAL, "FIRE_RESISTANCE", null),
    water_breathing(Category.BENEFICIAL, "WATER_BREATHING", null),
    invisibility(Category.BENEFICIAL, "INVISIBILITY", null),
    blindness(Category.HARMFUL, "BLINDNESS", null),
    night_vision(Category.BENEFICIAL, "NIGHT_VISION", null),
    hunger(Category.HARMFUL, "HUNGER", null),
    weakness(Category.HARMFUL, "WEAKNESS", new Modifier(Attribute.GENERIC_ATTACK_DAMAGE, "22653B89-116E-49DC-9B6B-9971489B5BE5", -4.0D, AttributeModifier.Operation.ADD_NUMBER)),
    poison(Category.HARMFUL, "POISON", null),
    wither(Category.HARMFUL, "WITHER", null),
    health_boost(Category.BENEFICIAL, "HEALTH_BOOST", new Modifier(Attribute.GENERIC_MAX_HEALTH, "5D6F0BA2-1186-46AC-B896-C61C5CEE99CC", 4.0D, AttributeModifier.Operation.ADD_NUMBER)),
    absorption(Category.BENEFICIAL, "ABSORPTION", null),
    saturation(Category.BENEFICIAL, "SATURATION", null),
    glowing(Category.NEUTRAL, "GLOWING", null),
    levitation(Category.HARMFUL, "LEVITATION", null),
    luck(Category.BENEFICIAL, "LUCK", new Modifier(Attribute.GENERIC_LUCK, "03C3C89D-7037-4B42-869F-B146BCB64D2E", 1.0D, AttributeModifier.Operation.ADD_NUMBER)),
    unluck(Category.HARMFUL, "UNLUCK", new Modifier(Attribute.GENERIC_LUCK, "CC5AF142-2BD2-4215-B636-2605AED11727", -1.0D, AttributeModifier.Operation.ADD_NUMBER)),
    slow_falling(Category.BENEFICIAL, "SLOW_FALLING", null),
    conduit_power(Category.BENEFICIAL, "CONDUIT_POWER", null),
    dolphins_grace(Category.BENEFICIAL, "DOLPHINS_GRACE", null),
    bad_omen(Category.NEUTRAL, "BAD_OMEN", null),
    hero_of_the_village(Category.BENEFICIAL, "HERO_OF_THE_VILLAGE", null),
    darkness(Category.HARMFUL, "DARKNESS", null);

    /** 속성 수정치 하나(증폭 0 의 값). */
    public record Modifier(Attribute attribute, String uuid, double amount, AttributeModifier.Operation operation) {}

    public final Category category;
    public final String legacyName;
    public final Modifier modifier;

    VanillaEffect(Category category, String legacyName, Modifier modifier) {
        this.category = category;
        this.legacyName = legacyName;
        this.modifier = modifier;
    }
}
