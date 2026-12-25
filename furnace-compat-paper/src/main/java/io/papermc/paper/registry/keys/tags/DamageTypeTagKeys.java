// 이 파일은 tools/compat/gen-paper-registry-keys.py 가 만든다 — 손으로 고치지 않는다.
// Paper API 1.21.3 DamageTypeTagKeys: 레지스트리 항목마다 키 상수 하나(이름 = 키 대문자).
package io.papermc.paper.registry.keys.tags;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.tag.TagKey;
import net.kyori.adventure.key.Key;

public final class DamageTypeTagKeys {

    public static final TagKey<org.bukkit.damage.DamageType> ALWAYS_HURTS_ENDER_DRAGONS = create(Key.key("always_hurts_ender_dragons"));
    public static final TagKey<org.bukkit.damage.DamageType> ALWAYS_KILLS_ARMOR_STANDS = create(Key.key("always_kills_armor_stands"));
    public static final TagKey<org.bukkit.damage.DamageType> ALWAYS_MOST_SIGNIFICANT_FALL = create(Key.key("always_most_significant_fall"));
    public static final TagKey<org.bukkit.damage.DamageType> ALWAYS_TRIGGERS_SILVERFISH = create(Key.key("always_triggers_silverfish"));
    public static final TagKey<org.bukkit.damage.DamageType> AVOIDS_GUARDIAN_THORNS = create(Key.key("avoids_guardian_thorns"));
    public static final TagKey<org.bukkit.damage.DamageType> BURN_FROM_STEPPING = create(Key.key("burn_from_stepping"));
    public static final TagKey<org.bukkit.damage.DamageType> BURNS_ARMOR_STANDS = create(Key.key("burns_armor_stands"));
    public static final TagKey<org.bukkit.damage.DamageType> BYPASSES_ARMOR = create(Key.key("bypasses_armor"));
    public static final TagKey<org.bukkit.damage.DamageType> BYPASSES_EFFECTS = create(Key.key("bypasses_effects"));
    public static final TagKey<org.bukkit.damage.DamageType> BYPASSES_ENCHANTMENTS = create(Key.key("bypasses_enchantments"));
    public static final TagKey<org.bukkit.damage.DamageType> BYPASSES_INVULNERABILITY = create(Key.key("bypasses_invulnerability"));
    public static final TagKey<org.bukkit.damage.DamageType> BYPASSES_RESISTANCE = create(Key.key("bypasses_resistance"));
    public static final TagKey<org.bukkit.damage.DamageType> BYPASSES_SHIELD = create(Key.key("bypasses_shield"));
    public static final TagKey<org.bukkit.damage.DamageType> BYPASSES_WOLF_ARMOR = create(Key.key("bypasses_wolf_armor"));
    public static final TagKey<org.bukkit.damage.DamageType> CAN_BREAK_ARMOR_STAND = create(Key.key("can_break_armor_stand"));
    public static final TagKey<org.bukkit.damage.DamageType> DAMAGES_HELMET = create(Key.key("damages_helmet"));
    public static final TagKey<org.bukkit.damage.DamageType> IGNITES_ARMOR_STANDS = create(Key.key("ignites_armor_stands"));
    public static final TagKey<org.bukkit.damage.DamageType> IS_DROWNING = create(Key.key("is_drowning"));
    public static final TagKey<org.bukkit.damage.DamageType> IS_EXPLOSION = create(Key.key("is_explosion"));
    public static final TagKey<org.bukkit.damage.DamageType> IS_FALL = create(Key.key("is_fall"));
    public static final TagKey<org.bukkit.damage.DamageType> IS_FIRE = create(Key.key("is_fire"));
    public static final TagKey<org.bukkit.damage.DamageType> IS_FREEZING = create(Key.key("is_freezing"));
    public static final TagKey<org.bukkit.damage.DamageType> IS_LIGHTNING = create(Key.key("is_lightning"));
    public static final TagKey<org.bukkit.damage.DamageType> IS_PLAYER_ATTACK = create(Key.key("is_player_attack"));
    public static final TagKey<org.bukkit.damage.DamageType> IS_PROJECTILE = create(Key.key("is_projectile"));
    public static final TagKey<org.bukkit.damage.DamageType> MACE_SMASH = create(Key.key("mace_smash"));
    public static final TagKey<org.bukkit.damage.DamageType> NO_ANGER = create(Key.key("no_anger"));
    public static final TagKey<org.bukkit.damage.DamageType> NO_IMPACT = create(Key.key("no_impact"));
    public static final TagKey<org.bukkit.damage.DamageType> NO_KNOCKBACK = create(Key.key("no_knockback"));
    public static final TagKey<org.bukkit.damage.DamageType> PANIC_CAUSES = create(Key.key("panic_causes"));
    public static final TagKey<org.bukkit.damage.DamageType> PANIC_ENVIRONMENTAL_CAUSES = create(Key.key("panic_environmental_causes"));
    public static final TagKey<org.bukkit.damage.DamageType> WITCH_RESISTANT_TO = create(Key.key("witch_resistant_to"));
    public static final TagKey<org.bukkit.damage.DamageType> WITHER_IMMUNE_TO = create(Key.key("wither_immune_to"));

    public static TagKey<org.bukkit.damage.DamageType> create(final Key key) {
        return TagKey.create(RegistryKey.DAMAGE_TYPE, key);
    }

    private DamageTypeTagKeys() {
    }
}
