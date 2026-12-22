// 공개 API World#explodeNow + ExplosionRules: 규칙이 막은 칸은 남고, 나머지는 바닐라처럼 터지며, 결과에 터진 칸이 실린다.
package org.domi.furnace.test;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.atomic.AtomicInteger;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.ExplosionRules;
import org.domi.furnace.api.world.ExplosionSpec;
import org.junit.jupiter.api.Test;

class ExplosionRulesApiTest {

    @Test
    void rulesKeepChosenBlocksAndOutcomeListsTheRest() {
        try (var server = FurnaceTestServer.start()) {
            var w = server.overworld();
            BlockPos kept = new BlockPos(5, -60, 5), gone = new BlockPos(7, -60, 5);
            assertTrue(server.await(w.setBlock(kept, BlockData.of("minecraft:dirt"))));
            assertTrue(server.await(w.setBlock(gone, BlockData.of("minecraft:dirt"))));
            AtomicInteger asked = new AtomicInteger();
            ExplosionRules rules = new ExplosionRules() {
                @Override public boolean blockExplodes(BlockPos pos, float power) {
                    asked.incrementAndGet();
                    return !pos.equals(kept);
                }
            };
            var out = server.onRegion(kept, () -> w.explodeNow(ExplosionSpec.at(6.5, -59.5, 5.5, 3f).rules(rules)));
            assertFalse(out.cancelled());
            assertTrue(asked.get() > 0, "규칙이 불렸다");
            assertFalse(out.blown().contains(kept));
            assertTrue(out.blown().contains(gone));
            assertEquals("minecraft:dirt", server.onRegion(kept, () -> w.blockNow(kept).orElseThrow().type()), "규칙이 막은 칸은 남는다");
            assertEquals("minecraft:air", server.onRegion(gone, () -> w.blockNow(gone).orElseThrow().type()));

            // 저항을 아주 크게 하면 아무 칸도 터지지 않는다
            BlockPos again = new BlockPos(7, -60, 5);
            assertTrue(server.await(w.setBlock(again, BlockData.of("minecraft:dirt"))));
            var hard = server.onRegion(again, () -> w.explodeNow(ExplosionSpec.at(6.5, -59.5, 5.5, 3f).rules(new ExplosionRules() {
                @Override public float blockResistance(BlockPos pos, float vanilla) { return Float.isNaN(vanilla) ? vanilla : 3600f; }
            })));
            assertEquals(java.util.List.of(), hard.blown());
            assertEquals("minecraft:dirt", server.onRegion(again, () -> w.blockNow(again).orElseThrow().type()));
        }
    }
}
