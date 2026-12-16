// 시작 뒤 바뀐 바이옴 태그(Paper bindTags 자리)를 구조물 정의의 바이옴 집합이 함께 본다
package org.domi.furnace.server.world.gen.structure;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.world.gen.LateBiomeTags;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class LateBiomeTagsStructureTest {

    @AfterEach
    void reset() { LateBiomeTags.reset(); }

    @Test
    void villageBiomes_seeLateTagMembers() {
        var def = new StructureRegistry().structure("minecraft:village_plains");
        assertTrue(def.biomes().contains("minecraft:plains"));
        assertFalse(def.biomes().contains("terra:test/plains_like"));
        LateBiomeTags.add("minecraft:has_structure/village_plains", "terra:test/plains_like");
        assertTrue(def.biomes().contains("terra:test/plains_like"));
        assertTrue(def.biomes().stream().anyMatch("terra:test/plains_like"::equals));
        LateBiomeTags.remove("minecraft:has_structure/village_plains", "minecraft:plains");
        assertFalse(def.biomes().contains("minecraft:plains"));
    }

    @Test
    void applyList_addsAfterBase() {
        LateBiomeTags.add("minecraft:is_overworld", "terra:x");
        assertEquals(java.util.List.of("minecraft:a", "terra:x"), LateBiomeTags.apply("minecraft:is_overworld", java.util.List.of("minecraft:a")));
    }
}
