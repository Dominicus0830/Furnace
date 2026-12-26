package org.bukkit.craftbukkit.enchantments;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minecraft.core.Holder;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.util.Handleable;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.enchantments.EnchantmentTarget;
import org.bukkit.entity.EntityCategory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.api.registry.EnchantmentDefinition;
import org.domi.furnace.api.registry.GameRegistries;

import io.papermc.paper.enchantments.EnchantmentRarity;

/** CraftBukkit CraftEnchantment: 바닐라 마법 부여 값의 실제 클래스. 정의(최대 레벨·붙는 아이템·충돌)는 서버에서 그때그때 읽는다. */
public class CraftEnchantment extends Enchantment implements Handleable<net.minecraft.world.item.enchantment.Enchantment> {

    /** 바닐라 1.20.1 Enchantments 의 등록 순서·희귀도·대상 분류. */
    private enum Vanilla {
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

        final EnchantmentRarity rarity;
        final EnchantmentTarget target;
        final String bukkitName;

        Vanilla(EnchantmentRarity rarity, EnchantmentTarget target, String bukkitName) {
            this.rarity = rarity;
            this.target = target;
            this.bukkitName = bukkitName;
        }
    }

    private final Vanilla vanilla;

    private CraftEnchantment(Vanilla vanilla) {
        super(NamespacedKey.minecraft(vanilla.name()));
        this.vanilla = vanilla;
    }

    /** Enchantment 의 정적 초기화가 한 번 부른다. */
    public static void registerVanilla() {
        for (Vanilla v : Vanilla.values()) Enchantment.registerEnchantment(new CraftEnchantment(v));
    }

    private static GameRegistries registries() { return org.domi.furnace.compat.paper.Compat.furnace().gameRegistries(); }

    private EnchantmentDefinition definition() {
        return registries().enchantment(getKey().toString()).orElseThrow(() -> new IllegalStateException("the server has no definition for enchantment " + getKey()));
    }

    /** 묶음(태그 "#…" 하나 또는 id 목록)에 id 가 드는가 — 바닐라 HolderSet.contains. */
    private static boolean contains(String registry, java.util.List<String> set, String id) {
        if (set.size() == 1 && set.get(0).startsWith("#")) return registries().isTagged(registry, set.get(0).substring(1), id);
        return set.contains(id);
    }

    @Override
    public String getName() { return vanilla.bukkitName; }

    @Override
    public int getMaxLevel() { return definition().maxLevel(); }

    @Override
    public int getStartLevel() { return 1; }

    @Override
    public EnchantmentTarget getItemTarget() { return vanilla.target; }

    @Override
    public boolean isTreasure() {
        return switch (vanilla) {
            case frost_walker, binding_curse, soul_speed, swift_sneak, mending, vanishing_curse -> true;
            default -> false;
        };
    }

    @Override
    public boolean isCursed() { return vanilla == Vanilla.binding_curse || vanilla == Vanilla.vanishing_curse; }

    @Override
    public boolean canEnchantItem(ItemStack item) {
        String id = item == null ? "minecraft:air" : item.getType().getKey().toString();
        return contains("minecraft:item", definition().supportedItems(), id);
    }

    @Override
    public boolean conflictsWith(Enchantment other) {
        if (other == null) return false;
        if (other.equals(this)) return true;
        CraftEnchantment o = (CraftEnchantment) Enchantment.getByKey(other.getKey());
        if (o == null) return false;
        return contains("minecraft:enchantment", definition().exclusiveSet(), o.getKey().toString())
                || contains("minecraft:enchantment", o.definition().exclusiveSet(), getKey().toString());
    }

    @Override
    public String translationKey() { return "enchantment.minecraft." + vanilla.name(); }

    @Override
    public Component displayName(int level) {
        Component name = Component.translatable(translationKey(), isCursed() ? NamedTextColor.RED : NamedTextColor.GRAY);
        if (level != 1 || getMaxLevel() != 1) {
            name = name.append(Component.text(" ")).append(Component.translatable("enchantment.level." + level));
        }
        return name;
    }

    /** 바닐라 isTradeable 을 false 로 바꾼 것은 영혼 가속·신속한 잠행뿐이다. */
    @Override
    public boolean isTradeable() { return vanilla != Vanilla.soul_speed && vanilla != Vanilla.swift_sneak; }

    @Override
    public boolean isDiscoverable() { return vanilla != Vanilla.soul_speed && vanilla != Vanilla.swift_sneak; }

    @Override
    public EnchantmentRarity getRarity() { return vanilla.rarity; }

    @Override
    public float getDamageIncrease(int level, EntityCategory entityCategory) {
        return switch (vanilla) {
            case sharpness -> 1.0F + Math.max(0, level - 1) * 0.5F;
            case smite -> entityCategory == EntityCategory.UNDEAD ? level * 2.5F : 0.0F;
            case bane_of_arthropods -> entityCategory == EntityCategory.ARTHROPOD ? level * 2.5F : 0.0F;
            case impaling -> entityCategory == EntityCategory.WATER ? level * 2.5F : 0.0F;
            default -> 0.0F;
        };
    }

    /** 바닐라 LivingEntity 칸: 대상 분류에 드는 장비 칸(Paper: Enchantment 의 slots). */
    @Override
    public java.util.Set<EquipmentSlot> getActiveSlots() {
        return switch (vanilla) {
            case protection, fire_protection, feather_falling, blast_protection, projectile_protection, respiration, aqua_affinity, thorns,
                    depth_strider, binding_curse -> java.util.EnumSet.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
            case frost_walker, soul_speed -> java.util.EnumSet.of(EquipmentSlot.FEET);
            case swift_sneak -> java.util.EnumSet.of(EquipmentSlot.LEGS);
            case mending, vanishing_curse -> java.util.EnumSet.allOf(EquipmentSlot.class);
            default -> java.util.EnumSet.of(EquipmentSlot.HAND);
        };
    }

    @Override
    public net.minecraft.world.item.enchantment.Enchantment getHandle() { return bukkitToMinecraftHolder(this).value(); }

    public static Holder<net.minecraft.world.item.enchantment.Enchantment> bukkitToMinecraftHolder(Enchantment bukkit) {
        return org.domi.furnace.compat.nms.NmsEnchantments.holder(bukkit.getKey().toString());
    }

    public static Enchantment minecraftHolderToBukkit(Holder<net.minecraft.world.item.enchantment.Enchantment> holder) {
        var key = holder.unwrapKey().orElseThrow(() -> new IllegalStateException("enchantment holder has no registry key")).location();
        Enchantment found = org.bukkit.Registry.ENCHANTMENT.get(new NamespacedKey(key.getNamespace(), key.getPath()));
        if (found == null) throw new IllegalStateException("no Bukkit enchantment for " + key);
        return found;
    }
}
