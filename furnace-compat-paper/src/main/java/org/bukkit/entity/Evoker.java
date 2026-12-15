package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
/** Paper 1.21.1 Evoker 의 형(종류 가르기용). */
public interface Evoker extends Spellcaster {

    /** 양을 파랗게 바꾸려는 대상. */
    Sheep getWololoTarget();

    void setWololoTarget(Sheep sheep);

    /** @deprecated {@link #getSpell()} */
    @Deprecated
    Spell getCurrentSpell();

    /** @deprecated {@link #setSpell} */
    @Deprecated
    void setCurrentSpell(Spell spell);

    /**
     * Represents the current spell the Evoker is using.
     *
     * @deprecated future versions of Minecraft have additional spell casting
     * entities.
     */
    @Deprecated
    public enum Spell {

        /**
         * No spell is being evoked.
         */
        NONE,
        /**
         * The spell that summons Vexes.
         */
        SUMMON,
        /**
         * The spell that summons Fangs.
         */
        FANGS,
        /**
         * The "wololo" spell.
         */
        WOLOLO,
        /**
         * The spell that makes the casting entity invisible.
         */
        DISAPPEAR,
        /**
         * The spell that makes the target blind.
         */
        BLINDNESS;
    }
}
