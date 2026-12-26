package net.minecraft.world.effect;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeMap;

/** 바닐라 체력 강화 효과(Mojang 이름 shim). 풀릴 때 체력이 최대 체력을 넘으면 깎는다. */
public class HealthBoostMobEffect extends MobEffect {

    public HealthBoostMobEffect(MobEffectCategory category, int color) { super(category, color); }

    @Override
    public void removeAttributeModifiers(LivingEntity entity, AttributeMap attributes, int amplifier) {
        super.removeAttributeModifiers(entity, attributes, amplifier);
        if (entity.getHealth() > entity.getMaxHealth()) entity.setHealth(entity.getMaxHealth());
    }
}
