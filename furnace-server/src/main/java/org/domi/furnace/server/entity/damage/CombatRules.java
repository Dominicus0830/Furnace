// 바닐라 CombatRules + EnchantmentHelper.getDamageProtection: 몹·플레이어가 같이 쓰는 피해 경감 식.
package org.domi.furnace.server.entity.damage;

import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemTools;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.damagesource.CombatRules")
public final class CombatRules {

    private CombatRules() {}

    /** CombatRules.getDamageAfterAbsorb(피해, 방어력, 강인함). */
    public static float getDamageAfterAbsorb(float damage, float armor, float toughness) {
        float f = 2.0F + toughness / 4.0F;
        float f1 = Math.clamp(armor - damage / f, armor * 0.2F, 20.0F);
        return damage * (1.0F - f1 / 25.0F);
    }

    /** CombatRules.getDamageAfterMagicAbsorb: 보호량 0~20 으로 자르고 1 보호당 4%. */
    public static float getDamageAfterMagicAbsorb(float damage, float protection) {
        float f = Math.clamp(protection, 0.0F, 20.0F);
        return damage * (1.0F - f / 25.0F);
    }

    /** 저항 효과(LivingEntity.getDamageAfterMagicAbsorb 앞부분): 단계당 20%. */
    public static float afterResistance(float damage, int amplifier) {
        int i = (amplifier + 1) * 5;
        int j = 25 - i;
        return Math.max(damage * j / 25.0F, 0.0F);
    }

    /**
     * EnchantmentHelper.getDamageProtection: 방어구 칸마다 보호 1·화염 보호 2(#is_fire)·폭발 보호 2(#is_explosion)·투사체 보호 2(#is_projectile)·
     * 가벼운 착지 3(#is_fall)을 단계에 곱해 더한다. bypasses_invulnerability 피해는 0.
     */
    public static int damageProtection(String damageType, ItemStack... armor) {
        if (DamageType.keyHasTag(damageType, "bypasses_invulnerability")) return 0;
        boolean fire = DamageType.keyHasTag(damageType, "is_fire"), explosion = DamageType.keyHasTag(damageType, "is_explosion");
        boolean projectile = DamageType.keyHasTag(damageType, "is_projectile"), fall = DamageType.keyHasTag(damageType, "is_fall");
        int sum = 0;
        for (ItemStack s : armor) {
            if (s == null || s.isEmpty()) continue;
            sum += ItemTools.enchantmentLevelSum(s, "minecraft:protection");
            if (fire) sum += 2 * ItemTools.enchantmentLevelSum(s, "minecraft:fire_protection");
            if (explosion) sum += 2 * ItemTools.enchantmentLevelSum(s, "minecraft:blast_protection");
            if (projectile) sum += 2 * ItemTools.enchantmentLevelSum(s, "minecraft:projectile_protection");
            if (fall) sum += 3 * ItemTools.enchantmentLevelSum(s, "minecraft:feather_falling");
        }
        return sum;
    }
}
