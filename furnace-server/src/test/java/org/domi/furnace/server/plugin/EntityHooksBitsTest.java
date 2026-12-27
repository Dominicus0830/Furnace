package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.domi.furnace.api.internal.EntityOverrides;
import org.domi.furnace.server.entity.EntityHooks;
import org.junit.jupiter.api.Test;

/** 다리가 비트를 그대로 넘기므로(T-237) 서버 걸개 비트와 api.internal 걸개 비트가 같아야 한다. */
class EntityHooksBitsTest {

    @Test
    void serverHookBitsMatchBridgeBits() {
        assertEquals(EntityOverrides.TICK, EntityHooks.TICK);
        assertEquals(EntityOverrides.RIDE_TICK, EntityHooks.RIDE_TICK);
        assertEquals(EntityOverrides.MOVE, EntityHooks.MOVE);
        assertEquals(EntityOverrides.HANDLE_PORTAL, EntityHooks.HANDLE_PORTAL);
        assertEquals(EntityOverrides.AFFECTED_BY_FLUIDS, EntityHooks.AFFECTED_BY_FLUIDS);
        assertEquals(EntityOverrides.DISMOUNTS_UNDERWATER, EntityHooks.DISMOUNTS_UNDERWATER);
        assertEquals(EntityOverrides.HURT, EntityHooks.HURT);
        assertEquals(EntityOverrides.CAN_CHANGE_DIMENSIONS, EntityHooks.CAN_CHANGE_DIMENSIONS);
    }
}
