package org.bukkit.attribute;

import java.util.Collection;
import java.util.UUID;

/** Paper 1.21.1 AttributeInstance: 엔티티 하나의 속성 하나. */
public interface AttributeInstance {

    Attribute getAttribute();

    double getBaseValue();

    void setBaseValue(double value);

    Collection<AttributeModifier> getModifiers();

    AttributeModifier getModifier(net.kyori.adventure.key.Key key);

    void removeModifier(net.kyori.adventure.key.Key key);

    /** @deprecated Paper: 옛 UUID 는 1.21 이름으로 바꿔 찾는다. */
    @Deprecated
    AttributeModifier getModifier(UUID uuid);

    /** @deprecated Paper: 옛 UUID 는 1.21 이름으로 바꿔 뗀다. */
    @Deprecated
    void removeModifier(UUID uuid);

    void addModifier(AttributeModifier modifier);

    void addTransientModifier(AttributeModifier modifier);

    void removeModifier(AttributeModifier modifier);

    double getValue();

    double getDefaultValue();
}
