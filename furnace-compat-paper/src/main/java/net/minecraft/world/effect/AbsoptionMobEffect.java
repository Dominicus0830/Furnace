package net.minecraft.world.effect;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeMap;

/** 바닐라 흡수 효과(Mojang 이름 shim, 바닐라의 철자 그대로). 걸리면 흡수량을 증폭 단계마다 4 씩 더하고 풀리면 뺀다. */
public class AbsoptionMobEffect extends MobEffect {

    protected AbsoptionMobEffect(MobEffectCategory category, int color) { super(category, color); }

    @Override
    public void removeAttributeModifiers(LivingEntity entity, AttributeMap attributes, int amplifier) {
        entity.setAbsorptionAmount(entity.getAbsorptionAmount() - (float) (4 * (amplifier + 1)));
        super.removeAttributeModifiers(entity, attributes, amplifier);
    }

    @Override
    public void addAttributeModifiers(LivingEntity entity, AttributeMap attributes, int amplifier) {
        entity.setAbsorptionAmount(entity.getAbsorptionAmount() + (float) (4 * (amplifier + 1)));
        super.addAttributeModifiers(entity, attributes, amplifier);
    }
}
