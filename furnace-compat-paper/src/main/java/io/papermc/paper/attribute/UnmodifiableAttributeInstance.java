package io.papermc.paper.attribute;

import java.util.UUID;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.craftbukkit.attribute.CraftAttributeInstance;

/** Paper: 엔티티 종류 기본 속성의 값 하나(바꾸는 메서드는 UnsupportedOperationException). */
public class UnmodifiableAttributeInstance extends CraftAttributeInstance {

    /** Paper 생성자는 NMS AttributeInstance 를 받는다 — Furnace 는 기본값을 받는다. */
    public UnmodifiableAttributeInstance(double base, Attribute attribute) {
        super(attribute, base);
    }

    /** Paper 생성자: NMS 속성 값의 기본값을 읽는 바꿀 수 없는 보기. */
    public UnmodifiableAttributeInstance(net.minecraft.world.entity.ai.attributes.AttributeInstance handle, Attribute attribute) {
        this(handle.getBaseValue(), attribute);
    }

    @Override
    public void setBaseValue(double d) {
        throw new UnsupportedOperationException("Cannot modify default attributes");
    }

    @Override
    public void removeModifier(UUID uuid) {
        throw new UnsupportedOperationException("Cannot modify default attributes");
    }

    @Override
    public void addModifier(AttributeModifier modifier) {
        throw new UnsupportedOperationException("Cannot modify default attributes");
    }

    @Override
    public void addTransientModifier(AttributeModifier modifier) {
        throw new UnsupportedOperationException("Cannot modify default attributes");
    }

    @Override
    public void removeModifier(AttributeModifier modifier) {
        throw new UnsupportedOperationException("Cannot modify default attributes");
    }
}
