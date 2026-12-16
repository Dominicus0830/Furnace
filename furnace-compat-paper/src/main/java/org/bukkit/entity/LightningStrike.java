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

    int getFlashes();

    void setFlashes(int flashes);

    int getLifeTicks();

    void setLifeTicks(int lifeTicks);

    @Nullable org.bukkit.entity.Entity getCausingEntity();

    @Nullable Player getCausingPlayer();

    void setCausingPlayer(@Nullable Player player);

    int getFlashCount();

    void setFlashCount(int flashes);

    @Override
    @NotNull LightningStrike.Spigot spigot();
}
