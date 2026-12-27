// 바닐라 EnchantmentHelper 의 생물별 계산: 입고 든 것에서 가장 높은 단계, 공격 피해 보너스, 불·폭발 밀림 줄이기.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.internal.CustomEnchantments;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.item.ItemTools;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.item.enchantment.EnchantmentHelper")
public final class Enchants {
    private Enchants() {}

    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final EquipmentSlot[] MAINHAND = {EquipmentSlot.MAINHAND}, FEET = {EquipmentSlot.FEET}, LEGS = {EquipmentSlot.LEGS};

    /** 인챈트마다 정해진 칸(바닐라 Enchantment.slots). */
    private static EquipmentSlot[] slotsOf(String enchantment) {
        return switch (enchantment) {
            case "minecraft:protection", "minecraft:fire_protection", "minecraft:feather_falling", "minecraft:blast_protection", "minecraft:projectile_protection",
                    "minecraft:respiration", "minecraft:aqua_affinity", "minecraft:thorns", "minecraft:depth_strider", "minecraft:binding_curse" -> ARMOR;
            case "minecraft:frost_walker", "minecraft:soul_speed" -> FEET;
            case "minecraft:swift_sneak" -> LEGS;
            default -> MAINHAND;
        };
    }

    /** getEnchantmentLevel(인챈트, 생물): 그 인챈트의 칸들 가운데 가장 높은 단계. */
    public static int level(String enchantment, Targetable e) {
        int max = 0;
        for (EquipmentSlot s : slotsOf(enchantment)) {
            ItemStack stack = EnchantEffects.stackIn(e, s);
            if (!stack.isEmpty()) max = Math.max(max, ItemTools.enchantmentLevel(stack, enchantment));
        }
        return max;
    }

    /** getDamageBonus: 날카로움 1 + (단계-1)×0.5, 강타(언데드)·살충(절지동물)·꿰뚫기(물에 사는 것) 단계×2.5. */
    public static float damageBonus(ItemStack weapon, MobType type) {
        if (weapon.isEmpty()) return 0.0F;
        if (!CustomEnchantments.all().isEmpty()) return orderedDamageBonus(weapon, type);
        float sum = 0.0F;
        var enchantments = weapon.tag().enchantments();
        for (int i = 0; i < enchantments.size(); i++) {
            if ("minecraft:sharpness".equals(enchantments.ids()[i])) sum += 1.0F + Math.max(0, enchantments.levels()[i] - 1) * 0.5F;
        }
        if (type == MobType.UNDEAD) sum += ItemTools.enchantmentLevelSum(weapon, "minecraft:smite") * 2.5F;
        if (type == MobType.ARTHROPOD) sum += ItemTools.enchantmentLevelSum(weapon, "minecraft:bane_of_arthropods") * 2.5F;
        if (type == MobType.WATER) sum += ItemTools.enchantmentLevelSum(weapon, "minecraft:impaling") * 2.5F;
        return sum;
    }

    /** 플러그인 마법 부여가 있을 때: 바닐라처럼 태그 순서로 한 항목씩 더한다(float 합의 순서가 같게). */
    private static float orderedDamageBonus(ItemStack weapon, MobType type) {
        float sum = 0.0F;
        var enchantments = weapon.tag().enchantments();
        for (int i = 0; i < enchantments.size(); i++) {
            String id = enchantments.ids()[i];
            if (id == null) continue;
            int level = enchantments.levels()[i];
            switch (id) {
                case "minecraft:sharpness" -> sum += 1.0F + Math.max(0, level - 1) * 0.5F;
                case "minecraft:smite" -> { if (type == MobType.UNDEAD) sum += level * 2.5F; }
                case "minecraft:bane_of_arthropods" -> { if (type == MobType.ARTHROPOD) sum += level * 2.5F; }
                case "minecraft:impaling" -> { if (type == MobType.WATER) sum += level * 2.5F; }
                default -> {
                    var plugin = CustomEnchantments.get(id);
                    if (plugin != null) sum += plugin.damageBonus(level, type.ordinal());
                }
            }
        }
        return sum;
    }

    /** getSweepingDamageRatio: 1 - 1/(단계+1), 없으면 0. */
    public static float sweepingDamageRatio(Targetable e) {
        int l = level("minecraft:sweeping", e);
        return l > 0 ? 1.0F - 1.0F / (l + 1) : 0.0F;
    }

    /** ProtectionEnchantment.getFireAfterDampener: 화염 보호 단계마다 15% 씩 줄인다. */
    public static int fireTicks(Targetable e, int ticks) {
        int l = level("minecraft:fire_protection", e);
        return l > 0 ? ticks - (int) Math.floor(ticks * (l * 0.15F)) : ticks;
    }

    /** ProtectionEnchantment.getExplosionKnockbackAfterDampener: 폭발 보호 단계마다 15% 씩 줄인다. */
    public static double explosionKnockback(Targetable e, double strength) {
        int l = level("minecraft:blast_protection", e);
        return l > 0 ? strength * Math.clamp(1.0 - l * 0.15, 0.0, 1.0) : strength;
    }
}
