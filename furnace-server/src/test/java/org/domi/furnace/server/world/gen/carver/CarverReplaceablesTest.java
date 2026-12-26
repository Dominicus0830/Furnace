// 카버가 팔 수 있는 블록은 설정의 replaceable 태그(바닐라 #overworld_carver_replaceables · #nether_carver_replaceables) 그대로다.
package org.domi.furnace.server.world.gen.carver;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import org.domi.furnace.server.world.gen.feature.BlockTags;
import org.junit.jupiter.api.Test;

class CarverReplaceablesTest {

    @Test
    void builtinCarversUseTheVanillaTag() {
        Set<String> overworld = Set.copyOf(BlockTags.get().blocksOf("minecraft:overworld_carver_replaceables"));
        assertEquals(3, OverworldCarvers.load().entries().size());
        for (OverworldCarvers.Entry e : OverworldCarvers.load().entries()) assertEquals(overworld, e.carver().replaceable);
        for (String b : new String[]{"cut_sandstone", "chiseled_sandstone", "smooth_red_sandstone"}) {
            assertFalse(overworld.contains("minecraft:" + b), b + " 은 동굴이 파지 못한다");
        }
        assertTrue(overworld.containsAll(Set.of("minecraft:snow", "minecraft:snow_block", "minecraft:powder_snow", "minecraft:packed_ice", "minecraft:sandstone")));
        assertEquals(Set.copyOf(BlockTags.get().blocksOf("minecraft:nether_carver_replaceables")), OverworldCarvers.loadNether().entries().getFirst().carver().replaceable);
    }
}
