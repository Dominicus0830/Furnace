// 인챈트의 minecraft:attributes 효과(EnchantmentAttributeEffect) 표 — data/minecraft/enchantment/*.json 의 effects.minecraft:attributes.
// 수정자 id = "minecraft:enchantment.<이름>/<칸 이름>"(dar.getModifier: id.withSuffix("/" + slot)). 인챈트가 켜지는 칸에서만 달린다(slots).
// 양은 LevelBasedValue 를 float 연산 그대로 계산한다: linear = base + perLevelAboveFirst × (레벨 - 1).
package org.domi.furnace.server.entity;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeModifier;
import org.domi.furnace.server.item.ItemTools;

public final class EnchantAttributes {
    private EnchantAttributes() {}

    private interface Amount { double at(int level); }

    private record Eff(String enchant, Attribute attr, EquipmentSlot slot, int op, Amount amount) {}

    static float linear(float base, float perLevel, int level) { return base + perLevel * (float) (level - 1); }

    private static final List<Eff> EFFECTS = List.of(
            // 효율: levels_squared(added 1.0) = 레벨² + 1
            new Eff("minecraft:efficiency", Attribute.MINING_EFFICIENCY, EquipmentSlot.MAINHAND, AttributeModifier.ADD_VALUE, l -> (double) (l * l) + 1.0),
            // 쓸어 담기: fraction(linear(1,+1), linear(2,+1)) = 레벨 / (레벨 + 1)
            new Eff("minecraft:sweeping_edge", Attribute.SWEEPING_DAMAGE_RATIO, EquipmentSlot.MAINHAND, AttributeModifier.ADD_VALUE,
                    l -> linear(1.0F, 1.0F, l) / linear(2.0F, 1.0F, l)),
            // 친수성: linear(4,+4) add_multiplied_total
            new Eff("minecraft:aqua_affinity", Attribute.SUBMERGED_MINING_SPEED, EquipmentSlot.HEAD, AttributeModifier.ADD_MULTIPLIED_TOTAL, l -> linear(4.0F, 4.0F, l)),
            // 호흡: linear(1,+1) → oxygen_bonus
            new Eff("minecraft:respiration", Attribute.OXYGEN_BONUS, EquipmentSlot.HEAD, AttributeModifier.ADD_VALUE, l -> linear(1.0F, 1.0F, l)),
            // 물갈퀴: linear(0.33333334,+0.33333334) → water_movement_efficiency
            new Eff("minecraft:depth_strider", Attribute.WATER_MOVEMENT_EFFICIENCY, EquipmentSlot.FEET, AttributeModifier.ADD_VALUE,
                    l -> linear(0.33333334F, 0.33333334F, l)),
            // 불 보호: linear(-0.15,-0.15) add_multiplied_base → burning_time (방어구 네 칸)
            new Eff("minecraft:fire_protection", Attribute.BURNING_TIME, EquipmentSlot.HEAD, AttributeModifier.ADD_MULTIPLIED_BASE, l -> linear(-0.15F, -0.15F, l)),
            new Eff("minecraft:fire_protection", Attribute.BURNING_TIME, EquipmentSlot.CHEST, AttributeModifier.ADD_MULTIPLIED_BASE, l -> linear(-0.15F, -0.15F, l)),
            new Eff("minecraft:fire_protection", Attribute.BURNING_TIME, EquipmentSlot.LEGS, AttributeModifier.ADD_MULTIPLIED_BASE, l -> linear(-0.15F, -0.15F, l)),
            new Eff("minecraft:fire_protection", Attribute.BURNING_TIME, EquipmentSlot.FEET, AttributeModifier.ADD_MULTIPLIED_BASE, l -> linear(-0.15F, -0.15F, l)),
            // 민첩한 웅크리기: linear(0.15,+0.15) → sneaking_speed
            // 폭발 보호: linear(0.15,+0.15) add_value → explosion_knockback_resistance
            new Eff("minecraft:blast_protection", Attribute.EXPLOSION_KNOCKBACK_RESISTANCE, EquipmentSlot.HEAD, AttributeModifier.ADD_VALUE, l -> linear(0.15F, 0.15F, l)),
            new Eff("minecraft:blast_protection", Attribute.EXPLOSION_KNOCKBACK_RESISTANCE, EquipmentSlot.CHEST, AttributeModifier.ADD_VALUE, l -> linear(0.15F, 0.15F, l)),
            new Eff("minecraft:blast_protection", Attribute.EXPLOSION_KNOCKBACK_RESISTANCE, EquipmentSlot.LEGS, AttributeModifier.ADD_VALUE, l -> linear(0.15F, 0.15F, l)),
            new Eff("minecraft:blast_protection", Attribute.EXPLOSION_KNOCKBACK_RESISTANCE, EquipmentSlot.FEET, AttributeModifier.ADD_VALUE, l -> linear(0.15F, 0.15F, l)),
            new Eff("minecraft:swift_sneak", Attribute.SNEAKING_SPEED, EquipmentSlot.LEGS, AttributeModifier.ADD_VALUE, l -> linear(0.15F, 0.15F, l)));

    /** 그 칸의 그 아이템이 그 속성에 다는 인챈트 수정자. */
    static List<AttributeModifier> modifiers(Attribute attr, ItemStack stack, EquipmentSlot slot) {
        List<AttributeModifier> out = new ArrayList<>(1);
        for (Eff e : EFFECTS) {
            if (e.attr != attr || e.slot != slot) continue;
            int l = ItemTools.enchantmentLevel(stack, e.enchant);
            if (l <= 0) continue;
            String id = "minecraft:enchantment." + e.enchant.substring("minecraft:".length()) + "/" + slot.slotName();
            out.add(new AttributeModifier(id, e.amount.at(l), e.op));
        }
        return out;
    }

    /** 인챈트 정의의 slots(칸 그룹 이름) — 위 표의 인챈트마다 하나(data/minecraft/enchantment/*.json). */
    private static final java.util.Map<String, String> GROUPS = java.util.Map.of(
            "minecraft:efficiency", "mainhand", "minecraft:sweeping_edge", "mainhand", "minecraft:aqua_affinity", "head",
            "minecraft:respiration", "head", "minecraft:depth_strider", "feet", "minecraft:fire_protection", "armor",
            "minecraft:blast_protection", "armor", "minecraft:swift_sneak", "legs");

    /**
     * 바닐라 EnchantmentHelper.forEachModifier(stack, EquipmentSlotGroup, action): 아이템 enchantments 의 순서대로, 인챈트의 slots 가 그 칸 그룹이면
     * 그 속성 효과의 수정자(id = 인챈트 id + "/" + 그룹 이름). 아이템 설명 줄의 속성 줄이 쓴다.
     */
    public static void forEachInGroup(ItemStack stack, String group, java.util.function.BiConsumer<Attribute, AttributeModifier> sink) {
        for (var en : org.domi.furnace.server.item.EnchantTools.levels(stack, org.domi.furnace.server.item.EnchantTools.ENCHANTMENTS).entrySet()) {
            if (en.getValue() <= 0 || !group.equals(GROUPS.get(en.getKey()))) continue;
            for (Eff e : EFFECTS) {
                if (!e.enchant.equals(en.getKey())) continue;
                String id = "minecraft:enchantment." + e.enchant.substring("minecraft:".length()) + "/" + group;
                sink.accept(e.attr, new AttributeModifier(id, e.amount.at(en.getValue()), e.op));
                break;   // 칸마다 같은 효과를 여러 줄 적어 둔 표 — 인챈트 효과는 하나
            }
        }
    }

    /** 그 칸의 그 아이템이 다는 인챈트 수정자 전부(속성별) — 몹 장비 교체 때 달고 떼는 데 쓴다. */
    static void forEachModifier(ItemStack stack, EquipmentSlot slot, java.util.function.BiConsumer<Attribute, AttributeModifier> sink) {
        for (Eff e : EFFECTS) {
            if (e.slot != slot) continue;
            int l = ItemTools.enchantmentLevel(stack, e.enchant);
            if (l <= 0) continue;
            String id = "minecraft:enchantment." + e.enchant.substring("minecraft:".length()) + "/" + slot.slotName();
            sink.accept(e.attr, new AttributeModifier(id, e.amount.at(l), e.op));
        }
    }
}
