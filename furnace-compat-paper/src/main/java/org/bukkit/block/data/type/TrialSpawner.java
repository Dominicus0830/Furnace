// Paper API 1.21.1 TrialSpawner (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface TrialSpawner extends BlockData {

    enum State { INACTIVE, WAITING_FOR_PLAYERS, ACTIVE, WAITING_FOR_REWARD_EJECTION, EJECTING_REWARD, COOLDOWN }

    default TrialSpawner.State getTrialSpawnerState() {
        return TrialSpawner.State.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("trial_spawner_state").toUpperCase(java.util.Locale.ROOT));
    }

    default void setTrialSpawnerState(TrialSpawner.State value) {
        java.util.Objects.requireNonNull(value, "value");
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("trial_spawner_state", value.name().toLowerCase(java.util.Locale.ROOT));
    }

    default boolean isOminous() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("ominous");
    }

    default void setOminous(boolean value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("ominous", value);
    }
}
