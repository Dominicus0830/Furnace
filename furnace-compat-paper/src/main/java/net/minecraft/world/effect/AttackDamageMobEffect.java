package net.minecraft.world.effect;

import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/** 바닐라 힘·나약함 효과(Mojang 이름 shim). 수정자의 양은 배수 × (증폭 + 1) 이다. */
public class AttackDamageMobEffect extends MobEffect {

    protected final double multiplier;

    protected AttackDamageMobEffect(MobEffectCategory category, int color, double multiplier) {
        super(category, color);
        this.multiplier = multiplier;
    }

    @Override
    public double getAttributeModifierValue(int amplifier, AttributeModifier modifier) { return multiplier * (double) (amplifier + 1); }
}
