package org.bukkit.craftbukkit.enchantments;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minecraft.core.Holder;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.enchantments.EnchantmentTarget;
import org.bukkit.entity.EntityCategory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.api.registry.EnchantmentDefinition;
import org.domi.furnace.api.registry.GameRegistries;
import org.domi.furnace.compat.paper.VanillaEnchantment;

import io.papermc.paper.enchantments.EnchantmentRarity;

/** CraftBukkit CraftEnchantment: 바닐라 마법 부여 값의 실제 클래스. 정의(최대 레벨·붙는 아이템·충돌)는 서버에서 그때그때 읽는다. */
public class CraftEnchantment extends Enchantment {

    private final VanillaEnchantment vanilla;

    private CraftEnchantment(VanillaEnchantment vanilla) {
        super(NamespacedKey.minecraft(vanilla.name()));
        this.vanilla = vanilla;
    }

    /** Paper CraftEnchantment(NMS 마법 부여). */
    private CraftEnchantment(net.minecraft.world.item.enchantment.Enchantment handle) { this(vanillaOf(handle)); }

    private static VanillaEnchantment vanillaOf(net.minecraft.world.item.enchantment.Enchantment handle) {
        var key = org.domi.furnace.compat.nms.NmsEnchantments.registry().getKey(handle);
        for (VanillaEnchantment v : VanillaEnchantment.values()) if (key != null && key.getPath().equals(v.name())) return v;
        throw new IllegalStateException("no Bukkit enchantment for " + handle);
    }

    /** Enchantment 의 정적 초기화가 한 번 부른다. */
    public static void registerVanilla() {
        for (VanillaEnchantment v : VanillaEnchantment.values()) Enchantment.registerEnchantment(new CraftEnchantment(v));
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
    public boolean isCursed() { return vanilla == VanillaEnchantment.binding_curse || vanilla == VanillaEnchantment.vanishing_curse; }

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
    public boolean isTradeable() { return vanilla != VanillaEnchantment.soul_speed && vanilla != VanillaEnchantment.swift_sneak; }

    @Override
    public boolean isDiscoverable() { return vanilla != VanillaEnchantment.soul_speed && vanilla != VanillaEnchantment.swift_sneak; }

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

    public net.minecraft.world.item.enchantment.Enchantment getHandle() { return bukkitToMinecraft(this); }

    public static net.minecraft.world.item.enchantment.Enchantment bukkitToMinecraft(Enchantment bukkit) {
        return org.domi.furnace.compat.nms.NmsEnchantments.find(bukkit.getKey().toString());
    }

    public static Enchantment minecraftToBukkit(net.minecraft.world.item.enchantment.Enchantment minecraft) {
        var key = org.domi.furnace.compat.nms.NmsEnchantments.registry().getKey(minecraft);
        Enchantment found = key == null ? null : org.bukkit.Registry.ENCHANTMENT.get(new NamespacedKey(key.getNamespace(), key.getPath()));
        if (found == null) throw new IllegalStateException("no Bukkit enchantment for " + minecraft);
        return found;
    }
}
