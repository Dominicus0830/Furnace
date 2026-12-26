package org.domi.furnace.compat.paper;

import io.papermc.paper.enchantments.EnchantmentRarity;
import org.bukkit.enchantments.EnchantmentTarget;

/** 바닐라 1.20.1 Enchantments 의 등록 순서·희귀도·대상 분류. */
public enum VanillaEnchantment {
    protection(EnchantmentRarity.COMMON, EnchantmentTarget.ARMOR, "PROTECTION_ENVIRONMENTAL"),
    fire_protection(EnchantmentRarity.UNCOMMON, EnchantmentTarget.ARMOR, "PROTECTION_FIRE"),
    feather_falling(EnchantmentRarity.UNCOMMON, EnchantmentTarget.ARMOR_FEET, "PROTECTION_FALL"),
    blast_protection(EnchantmentRarity.RARE, EnchantmentTarget.ARMOR, "PROTECTION_EXPLOSIONS"),
    projectile_protection(EnchantmentRarity.UNCOMMON, EnchantmentTarget.ARMOR, "PROTECTION_PROJECTILE"),
    respiration(EnchantmentRarity.RARE, EnchantmentTarget.ARMOR_HEAD, "OXYGEN"),
    aqua_affinity(EnchantmentRarity.RARE, EnchantmentTarget.ARMOR_HEAD, "WATER_WORKER"),
    thorns(EnchantmentRarity.VERY_RARE, EnchantmentTarget.ARMOR_TORSO, "THORNS"),
    depth_strider(EnchantmentRarity.RARE, EnchantmentTarget.ARMOR_FEET, "DEPTH_STRIDER"),
    frost_walker(EnchantmentRarity.RARE, EnchantmentTarget.ARMOR_FEET, "FROST_WALKER"),
    binding_curse(EnchantmentRarity.VERY_RARE, EnchantmentTarget.WEARABLE, "BINDING_CURSE"),
    soul_speed(EnchantmentRarity.VERY_RARE, EnchantmentTarget.ARMOR_FEET, "SOUL_SPEED"),
    swift_sneak(EnchantmentRarity.VERY_RARE, EnchantmentTarget.ARMOR_LEGS, "SWIFT_SNEAK"),
    sharpness(EnchantmentRarity.COMMON, EnchantmentTarget.WEAPON, "DAMAGE_ALL"),
    smite(EnchantmentRarity.UNCOMMON, EnchantmentTarget.WEAPON, "DAMAGE_UNDEAD"),
    bane_of_arthropods(EnchantmentRarity.UNCOMMON, EnchantmentTarget.WEAPON, "DAMAGE_ARTHROPODS"),
    knockback(EnchantmentRarity.UNCOMMON, EnchantmentTarget.WEAPON, "KNOCKBACK"),
    fire_aspect(EnchantmentRarity.RARE, EnchantmentTarget.WEAPON, "FIRE_ASPECT"),
    looting(EnchantmentRarity.RARE, EnchantmentTarget.WEAPON, "LOOT_BONUS_MOBS"),
    sweeping(EnchantmentRarity.RARE, EnchantmentTarget.WEAPON, "SWEEPING_EDGE"),
    efficiency(EnchantmentRarity.COMMON, EnchantmentTarget.TOOL, "DIG_SPEED"),
    silk_touch(EnchantmentRarity.VERY_RARE, EnchantmentTarget.TOOL, "SILK_TOUCH"),
    unbreaking(EnchantmentRarity.UNCOMMON, EnchantmentTarget.BREAKABLE, "DURABILITY"),
    fortune(EnchantmentRarity.RARE, EnchantmentTarget.TOOL, "LOOT_BONUS_BLOCKS"),
    power(EnchantmentRarity.COMMON, EnchantmentTarget.BOW, "ARROW_DAMAGE"),
    punch(EnchantmentRarity.RARE, EnchantmentTarget.BOW, "ARROW_KNOCKBACK"),
    flame(EnchantmentRarity.RARE, EnchantmentTarget.BOW, "ARROW_FIRE"),
    infinity(EnchantmentRarity.VERY_RARE, EnchantmentTarget.BOW, "ARROW_INFINITE"),
    luck_of_the_sea(EnchantmentRarity.RARE, EnchantmentTarget.FISHING_ROD, "LUCK"),
    lure(EnchantmentRarity.RARE, EnchantmentTarget.FISHING_ROD, "LURE"),
    loyalty(EnchantmentRarity.UNCOMMON, EnchantmentTarget.TRIDENT, "LOYALTY"),
    impaling(EnchantmentRarity.RARE, EnchantmentTarget.TRIDENT, "IMPALING"),
    riptide(EnchantmentRarity.RARE, EnchantmentTarget.TRIDENT, "RIPTIDE"),
    channeling(EnchantmentRarity.VERY_RARE, EnchantmentTarget.TRIDENT, "CHANNELING"),
    multishot(EnchantmentRarity.RARE, EnchantmentTarget.CROSSBOW, "MULTISHOT"),
    quick_charge(EnchantmentRarity.UNCOMMON, EnchantmentTarget.CROSSBOW, "QUICK_CHARGE"),
    piercing(EnchantmentRarity.COMMON, EnchantmentTarget.CROSSBOW, "PIERCING"),
    mending(EnchantmentRarity.RARE, EnchantmentTarget.BREAKABLE, "MENDING"),
    vanishing_curse(EnchantmentRarity.VERY_RARE, EnchantmentTarget.VANISHABLE, "VANISHING_CURSE");

    public final EnchantmentRarity rarity;
    public final EnchantmentTarget target;
    public final String bukkitName;

    VanillaEnchantment(EnchantmentRarity rarity, EnchantmentTarget target, String bukkitName) {
        this.rarity = rarity;
        this.target = target;
        this.bukkitName = bukkitName;
    }
}
