package org.bukkit;

import org.jetbrains.annotations.NotNull;

public interface Keyed extends net.kyori.adventure.key.Keyed { // Paper -- extend Adventure Keyed

    @NotNull
    NamespacedKey getKey();

    // Paper start
    @Override
    default net.kyori.adventure.key.@NotNull Key key() {
        return this.getKey();
    }
    // Paper end
}
