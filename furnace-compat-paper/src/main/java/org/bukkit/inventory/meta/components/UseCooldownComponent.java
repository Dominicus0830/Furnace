// Paper API 1.21.3 UseCooldownComponent — minecraft:use_cooldown 컴포넌트 값.
package org.bukkit.inventory.meta.components;

import org.bukkit.NamespacedKey;
import org.bukkit.configuration.serialization.ConfigurationSerializable;

public interface UseCooldownComponent extends ConfigurationSerializable {

    float getCooldownSeconds();

    void setCooldownSeconds(float cooldown);

    NamespacedKey getCooldownGroup();

    void setCooldownGroup(NamespacedKey group);
}
