// 한 틱 접속 수 제한(misc.max-joins-per-tick).
package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class JoinGateTest {

    @Test
    void passesOnlyLimitPerTick() {
        JoinGate gate = new JoinGate();
        assertTrue(gate.tryPass(2, 1_000));
        assertTrue(gate.tryPass(2, 2_000));
        assertFalse(gate.tryPass(2, 3_000));
        assertTrue(gate.tryPass(2, 1_000 + 50_000_000L));
        assertTrue(gate.tryPass(0, 1_000 + 50_000_000L));
    }
}
