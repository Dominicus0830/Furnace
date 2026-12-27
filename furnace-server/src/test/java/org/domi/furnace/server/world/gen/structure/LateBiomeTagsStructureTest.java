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

    /** 원래 있던 바이옴을 뺐다가 되돌린 뒤 다시 빼면 다시 빠진다(태그를 비우고 새로 묶는 플러그인이 두 번 하면 이 차례가 된다). */
    @Test
    void removedThenRestoredCanBeRemovedAgain() {
        String tag = "minecraft:is_overworld";
        var base = java.util.List.of("minecraft:a", "minecraft:b");
        LateBiomeTags.remove(tag, "minecraft:a");
        LateBiomeTags.add(tag, "minecraft:a");
        assertEquals(base, LateBiomeTags.apply(tag, base));
        LateBiomeTags.remove(tag, "minecraft:a");
        assertEquals(java.util.List.of("minecraft:b"), LateBiomeTags.apply(tag, base));
    }

    @Test
    void applyList_addsAfterBase() {
        LateBiomeTags.add("minecraft:is_overworld", "terra:x");
        assertEquals(java.util.List.of("minecraft:a", "terra:x"), LateBiomeTags.apply("minecraft:is_overworld", java.util.List.of("minecraft:a")));
    }
}
