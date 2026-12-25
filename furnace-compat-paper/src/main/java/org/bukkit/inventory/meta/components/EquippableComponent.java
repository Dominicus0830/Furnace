// Paper API 1.21.3 EquippableComponent — minecraft:equippable 컴포넌트 값.
package org.bukkit.inventory.meta.components;

import java.util.Collection;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.EquipmentSlot;

public interface EquippableComponent extends ConfigurationSerializable {

    EquipmentSlot getSlot();

    void setSlot(EquipmentSlot slot);

    Sound getEquipSound();

    void setEquipSound(Sound sound);

    NamespacedKey getModel();

    void setModel(NamespacedKey key);

    NamespacedKey getCameraOverlay();

    void setCameraOverlay(NamespacedKey key);

    Collection<EntityType> getAllowedEntities();

    void setAllowedEntities(EntityType entities);

    void setAllowedEntities(Collection<EntityType> entities);

    void setAllowedEntities(Tag<EntityType> tag);

    boolean isDispensable();

    void setDispensable(boolean dispensable);

    boolean isSwappable();

    void setSwappable(boolean swappable);

    boolean isDamageOnHurt();

    void setDamageOnHurt(boolean damage);
}
