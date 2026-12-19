package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Paper 1.21.1 에서 뽑은 옛 데이터 값과 같다(표에서 고른 상태·0·물 찬 계단 함정). */
class LegacyBlockDataTest {

    @Test
    void knownStates() {
        assertEquals(1, LegacyBlockData.of("minecraft:granite"));
        assertEquals(0, LegacyBlockData.of("minecraft:stone"));
        assertEquals(1, LegacyBlockData.of("minecraft:spruce_leaves[persistent=true,waterlogged=false,distance=3]"), "속성 순서는 상관없다");
        assertEquals(7, LegacyBlockData.of("minecraft:oak_stairs[facing=north,half=top,shape=straight,waterlogged=false]"));
        assertEquals(0, LegacyBlockData.of("minecraft:oak_stairs[facing=north,half=top,shape=straight,waterlogged=true]"), "물 찬 계단은 0");
    }
}
