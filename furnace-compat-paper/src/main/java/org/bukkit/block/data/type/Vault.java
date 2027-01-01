// Paper API 1.21.1 Vault (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;

public interface Vault extends Directional {

    enum State { INACTIVE, ACTIVE, UNLOCKING, EJECTING }

    default Vault.State getTrialSpawnerState() {
        return Vault.State.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("vault_state").toUpperCase(java.util.Locale.ROOT));
    }

    default void setTrialSpawnerState(Vault.State value) {
        java.util.Objects.requireNonNull(value, "value");
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("vault_state", value.name().toLowerCase(java.util.Locale.ROOT));
    }

    /** Paper 1.21.3 이름(vault_state). */
    default Vault.State getVaultState() { return getTrialSpawnerState(); }

    default void setVaultState(Vault.State state) { setTrialSpawnerState(state); }

    default boolean isOminous() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("ominous");
    }

    default void setOminous(boolean value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("ominous", value);
    }
}
