package org.bukkit.attribute;

import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.UUID;

/** Paper 1.21.1 AttributeInstance: 엔티티 하나의 속성 하나. */
public interface AttributeInstance {

    Attribute getAttribute();

    double getBaseValue();

    void setBaseValue(double value);

    Collection<AttributeModifier> getModifiers();









    void addModifier(AttributeModifier modifier);

    void addTransientModifier(AttributeModifier modifier);

    void removeModifier(AttributeModifier modifier);

    double getValue();

    double getDefaultValue();
}
