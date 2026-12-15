// 이 파일은 tools/compat/gen-paper-registry-keys.py 가 만든다 — 손으로 고치지 않는다.
// Paper API 1.21.1 EnchantmentKeys: 레지스트리 항목마다 키 상수 하나(이름 = 키 대문자).
package io.papermc.paper.registry.keys;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;

public final class EnchantmentKeys {

    public static final TypedKey<org.bukkit.enchantments.Enchantment> AQUA_AFFINITY = create(Key.key("aqua_affinity"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> BANE_OF_ARTHROPODS = create(Key.key("bane_of_arthropods"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> BINDING_CURSE = create(Key.key("binding_curse"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> BLAST_PROTECTION = create(Key.key("blast_protection"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> BREACH = create(Key.key("breach"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> CHANNELING = create(Key.key("channeling"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> DENSITY = create(Key.key("density"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> DEPTH_STRIDER = create(Key.key("depth_strider"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> EFFICIENCY = create(Key.key("efficiency"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> FEATHER_FALLING = create(Key.key("feather_falling"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> FIRE_ASPECT = create(Key.key("fire_aspect"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> FIRE_PROTECTION = create(Key.key("fire_protection"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> FLAME = create(Key.key("flame"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> FORTUNE = create(Key.key("fortune"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> FROST_WALKER = create(Key.key("frost_walker"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> IMPALING = create(Key.key("impaling"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> INFINITY = create(Key.key("infinity"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> KNOCKBACK = create(Key.key("knockback"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> LOOTING = create(Key.key("looting"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> LOYALTY = create(Key.key("loyalty"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> LUCK_OF_THE_SEA = create(Key.key("luck_of_the_sea"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> LURE = create(Key.key("lure"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> MENDING = create(Key.key("mending"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> MULTISHOT = create(Key.key("multishot"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> PIERCING = create(Key.key("piercing"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> POWER = create(Key.key("power"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> PROJECTILE_PROTECTION = create(Key.key("projectile_protection"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> PROTECTION = create(Key.key("protection"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> PUNCH = create(Key.key("punch"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> QUICK_CHARGE = create(Key.key("quick_charge"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> RESPIRATION = create(Key.key("respiration"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> RIPTIDE = create(Key.key("riptide"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> SHARPNESS = create(Key.key("sharpness"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> SILK_TOUCH = create(Key.key("silk_touch"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> SMITE = create(Key.key("smite"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> SOUL_SPEED = create(Key.key("soul_speed"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> SWEEPING_EDGE = create(Key.key("sweeping_edge"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> SWIFT_SNEAK = create(Key.key("swift_sneak"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> THORNS = create(Key.key("thorns"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> UNBREAKING = create(Key.key("unbreaking"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> VANISHING_CURSE = create(Key.key("vanishing_curse"));
    public static final TypedKey<org.bukkit.enchantments.Enchantment> WIND_BURST = create(Key.key("wind_burst"));

    private static TypedKey<org.bukkit.enchantments.Enchantment> create(final Key key) {
        return TypedKey.create(RegistryKey.ENCHANTMENT, key);
    }

    private EnchantmentKeys() {
    }
}
