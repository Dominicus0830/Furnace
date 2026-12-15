// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
/** Paper 1.21.1 Axolotl 의 형(종류 가르기용). 메서드는 아직 없다. */
public interface Axolotl extends Animals {

    /**
     * Represents the variant of a axolotl - ie its color.
     */
    public enum Variant {

        /**
         * Leucistic (pink) axolotl.
         */
        LUCY,
        /**
         * Brown axolotl.
         */
        WILD,
        /**
         * Gold axolotl.
         */
        GOLD,
        /**
         * Cyan axolotl.
         */
        CYAN,
        /**
         * Blue axolotl.
         */
        BLUE;
    }
}
