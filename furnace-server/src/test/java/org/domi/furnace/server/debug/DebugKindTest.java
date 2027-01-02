package org.domi.furnace.server.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.domi.furnace.server.item.ItemContext;
import org.junit.jupiter.api.Test;

class DebugKindTest {
    @Test
    void ordinalsAreRegistryIds() {
        for (DebugKind k : DebugKind.values()) {
            assertEquals(ItemContext.id("minecraft:debug_subscription", "minecraft:" + k.path()), k.ordinal(), k.name());
        }
        assertEquals(DebugKind.COUNT, DebugKind.values().length);
    }
}
