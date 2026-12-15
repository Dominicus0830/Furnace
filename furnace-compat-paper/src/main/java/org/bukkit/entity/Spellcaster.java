package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
/** Paper 1.21.1 Spellcaster 의 형(종류 가르기용). */
public interface Spellcaster extends Illager {

    /** 지금 외우는 주문. */
    Spell getSpell();

    /** 주문을 바꾼다(null 이면 IllegalArgumentException — NONE 을 쓴다). */
    void setSpell(Spell spell);

    /**
     * Represents the current spell the entity is using.
     */
    public enum Spell {

        /**
         * No spell is being used..
         */
        NONE,
        /**
         * The spell that summons Vexes.
         */
        SUMMON_VEX,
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
