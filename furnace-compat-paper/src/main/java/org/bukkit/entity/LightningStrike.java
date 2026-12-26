package org.bukkit.entity;

import org.bukkit.GameEvent;
import org.bukkit.enchantments.Enchantment;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
/** 번개(Paper LightningStrike). */
public interface LightningStrike extends Entity {

    /**
     * @deprecated Unsupported api
     */
    @Deprecated // Paper
    public class Spigot extends Entity.Spigot {

        /**
         * Returns whether the strike is silent.
         *
         * @return whether the strike is silent.
         * @deprecated sound is now client side and cannot be removed
         */
        @Deprecated
        public boolean isSilent() {
            throw new UnsupportedOperationException("Not supported yet.");
        }
    }

    boolean isEffect();





    int getLifeTicks();

    void setLifeTicks(int lifeTicks);

    @Nullable org.bukkit.entity.Entity getCausingEntity();



    /**
     * Updates the player that caused this lightning to be summoned into the world.
     * By default, players that channel their {@link Trident} will be the cause of the respective lightning.
     * <p>
     * While the respective getter method {@link #getCausingEntity()} does not guarantee a player as the cause of a
     * lightning to stay as future proof as possible, as of implementing this method, players are the only entities
     * that can cause a lightning strike and hence this setter is restricted to players.
     * </p>
     *
     * @param causingPlayer the player that should be the new cause of this lightning. {@code null} may be passed to
     *                      indicate that no player is responsible for this lightning.
     */
    void setCausingPlayer(@org.jetbrains.annotations.Nullable Player causingPlayer);

    int getFlashCount();

    void setFlashCount(int flashes);

    @Override
    @NotNull LightningStrike.Spigot spigot();
}
