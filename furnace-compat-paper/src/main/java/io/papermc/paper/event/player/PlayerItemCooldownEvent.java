package io.papermc.paper.event.player;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.ApiStatus;

/**
 * Fired when a player receives an item cooldown.
 *
 * @see PlayerItemGroupCooldownEvent for a more general event when applied to a group of items
 */
public class PlayerItemCooldownEvent extends PlayerItemGroupCooldownEvent {

    private final Material type;

    @ApiStatus.Internal
    public PlayerItemCooldownEvent(final Player player, final Material type, final NamespacedKey cooldownGroup, final int cooldown) {
        super(player, cooldownGroup, cooldown);
        this.type = type;
    }

    /**
     * Get the material affected by the cooldown.
     *
     * @return material affected by the cooldown
     */
    public Material getType() {
        return this.type;
    }
}
