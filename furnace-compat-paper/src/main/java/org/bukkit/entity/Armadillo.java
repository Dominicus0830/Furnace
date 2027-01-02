// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.entity;

import org.jspecify.annotations.NullMarked; // api-copy:import
/** Paper 1.21.1 Armadillo 의 형(종류 가르기용). 메서드는 아직 없다. */
public interface Armadillo extends Animals {

    // api-copy:begin State
    /**
     * Represents the current state of the armadillo.
     */
    enum State {
        // Start generate - ArmadilloState
        // @GeneratedFrom 1.21.8
        IDLE,
        ROLLING,
        SCARED,
        UNROLLING;
        // End generate - ArmadilloState
    }
    // api-copy:end State
}
