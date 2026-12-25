// Paper API 1.21.3 DamageTypeTags — 피해 종류 태그 상수.
package org.bukkit.tag;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.damage.DamageType;

public final class DamageTypeTags {

    public static final Tag<DamageType> DAMAGES_HELMET = tag("damages_helmet");
    public static final Tag<DamageType> BYPASSES_ARMOR = tag("bypasses_armor");
    public static final Tag<DamageType> BYPASSES_SHIELD = tag("bypasses_shield");
    public static final Tag<DamageType> BYPASSES_INVULNERABILITY = tag("bypasses_invulnerability");
    public static final Tag<DamageType> BYPASSES_COOLDOWN = tag("bypasses_cooldown");
    public static final Tag<DamageType> BYPASSES_EFFECTS = tag("bypasses_effects");
    public static final Tag<DamageType> BYPASSES_RESISTANCE = tag("bypasses_resistance");
    public static final Tag<DamageType> BYPASSES_ENCHANTMENTS = tag("bypasses_enchantments");
    public static final Tag<DamageType> IS_FIRE = tag("is_fire");
    public static final Tag<DamageType> IS_PROJECTILE = tag("is_projectile");
    public static final Tag<DamageType> WITCH_RESISTANT_TO = tag("witch_resistant_to");
    public static final Tag<DamageType> IS_EXPLOSION = tag("is_explosion");
    public static final Tag<DamageType> IS_FALL = tag("is_fall");
    public static final Tag<DamageType> IS_DROWNING = tag("is_drowning");
    public static final Tag<DamageType> IS_FREEZING = tag("is_freezing");
    public static final Tag<DamageType> IS_LIGHTNING = tag("is_lightning");
    public static final Tag<DamageType> NO_ANGER = tag("no_anger");
    public static final Tag<DamageType> NO_IMPACT = tag("no_impact");
    public static final Tag<DamageType> ALWAYS_MOST_SIGNIFICANT_FALL = tag("always_most_significant_fall");
    public static final Tag<DamageType> WITHER_IMMUNE_TO = tag("wither_immune_to");
    public static final Tag<DamageType> IGNITES_ARMOR_STANDS = tag("ignites_armor_stands");
    public static final Tag<DamageType> BURNS_ARMOR_STANDS = tag("burns_armor_stands");
    public static final Tag<DamageType> AVOIDS_GUARDIAN_THORNS = tag("avoids_guardian_thorns");
    public static final Tag<DamageType> ALWAYS_TRIGGERS_SILVERFISH = tag("always_triggers_silverfish");
    public static final Tag<DamageType> ALWAYS_HURTS_ENDER_DRAGONS = tag("always_hurts_ender_dragons");
    public static final Tag<DamageType> NO_KNOCKBACK = tag("no_knockback");
    public static final Tag<DamageType> ALWAYS_KILLS_ARMOR_STANDS = tag("always_kills_armor_stands");
    public static final Tag<DamageType> CAN_BREAK_ARMOR_STAND = tag("can_break_armor_stand");
    public static final Tag<DamageType> BYPASSES_WOLF_ARMOR = tag("bypasses_wolf_armor");
    public static final Tag<DamageType> IS_PLAYER_ATTACK = tag("is_player_attack");
    public static final Tag<DamageType> BURN_FROM_STEPPING = tag("burn_from_stepping");
    public static final Tag<DamageType> PANIC_CAUSES = tag("panic_causes");
    public static final Tag<DamageType> PANIC_ENVIRONMENTAL_CAUSES = tag("panic_environmental_causes");
    public static final Tag<DamageType> IS_MACE_SMASH = tag("is_mace_smash");
    public static final String REGISTRY_DAMAGE_TYPES = "damage_types";

    private static Tag<DamageType> tag(String key) {
        return Bukkit.getTag("damage_types", NamespacedKey.minecraft(key), DamageType.class);
    }

    private DamageTypeTags() {}
}
