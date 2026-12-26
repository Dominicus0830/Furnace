// 플러그인용 다리의 블록 상태 뒤집기·돌리기 — 바닐라 state.mirror().rotate() 와 같은 순번을 쓰는지 본다.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.world.BlockRegistry;
import org.junit.jupiter.api.Test;

class TransformStateTest {
    private static final BlockRegistry REGISTRY = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
    private final ChunkInternalsImpl bridge = new ChunkInternalsImpl(null);

    private static int furnace(String facing) { return REGISTRY.stateIdOrAir("minecraft:furnace", Map.of("facing", facing, "lit", "false")); }

    @Test
    void rotatesThenMirrorsLikeVanilla() {
        int north = furnace("north");
        assertEquals(north, bridge.transformState(north, 0, 0));
        assertEquals(furnace("east"), bridge.transformState(north, 0, 1));
        assertEquals(furnace("south"), bridge.transformState(north, 0, 2));
        assertEquals(furnace("west"), bridge.transformState(north, 0, 3));
        assertEquals(furnace("south"), bridge.transformState(north, 1, 0));   // LEFT_RIGHT 는 남북을 바꾼다
        assertEquals(north, bridge.transformState(north, 2, 0));              // FRONT_BACK 은 동서만
        assertEquals(furnace("west"), bridge.transformState(north, 1, 1));    // 먼저 뒤집고 돌린다
    }

    @Test
    void rejectsUnknownOrdinals() {
        int north = furnace("north");
        assertThrows(IndexOutOfBoundsException.class, () -> bridge.transformState(north, 3, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> bridge.transformState(north, 0, 4));
    }
}
