package org.bukkit.entity;

import org.bukkit.GameEvent;
import org.bukkit.enchantments.Enchantment;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
/** 번개(Bukkit 계층 이름). PigZapEvent 의 형으로만 쓴다 — Furnace 는 아직 이 형으로 감싸지 않는다. */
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
}
