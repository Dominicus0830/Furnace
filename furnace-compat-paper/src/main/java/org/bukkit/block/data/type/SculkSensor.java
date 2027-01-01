// Paper API 1.21.1 SculkSensor (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.AnaloguePowerable;
import org.bukkit.block.data.Waterlogged;

public interface SculkSensor extends AnaloguePowerable, Waterlogged {

    enum Phase { INACTIVE, ACTIVE, COOLDOWN }

    default SculkSensor.Phase getPhase() {
        return SculkSensor.Phase.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("sculk_sensor_phase").toUpperCase(java.util.Locale.ROOT));
    }

    default void setPhase(SculkSensor.Phase value) {
        java.util.Objects.requireNonNull(value, "value");
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("sculk_sensor_phase", value.name().toLowerCase(java.util.Locale.ROOT));
    }
}
