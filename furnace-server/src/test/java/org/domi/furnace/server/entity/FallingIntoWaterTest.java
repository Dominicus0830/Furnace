// 떨어지며 물에 들어간 틱: 바닐라 LivingEntity.checkFallDamage 가 물살을 한 번 더 먹이고, 그 속도에 공중 마찰(0.91)이 걸린다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Pos;
import org.junit.jupiter.api.Test;

class FallingIntoWaterTest {

    @Test
    void currentPushesOnTheTickOfEntry() {
        var level = new BlockPlacementTest.TestLevel();
        int water = B.defaultState(B.id("minecraft:water"));
        for (int x = -1; x <= 4; x++) {
            for (int z = -1; z <= 1; z++) level.setBlock(new Pos(x, -61, z), B.defaultState(B.id("minecraft:stone")), 3);
        }
        // +x 로 흐르는 물: 원천(0) → 1 → 2 → 3. 옆은 돌로 막는다.
        for (int x = 0; x <= 3; x++) {
            level.setBlock(new Pos(x, -60, 0), B.prop("level").with(water, x), 3);
            level.setBlock(new Pos(x, -60, -1), B.defaultState(B.id("minecraft:stone")), 3);
            level.setBlock(new Pos(x, -60, 1), B.defaultState(B.id("minecraft:stone")), 3);
        }
        level.setBlock(new Pos(-1, -60, 0), B.defaultState(B.id("minecraft:stone")), 3);
        var stand = (LivingEntity) Entities.create(level, "minecraft:armor_stand");
        stand.setPos(2.5, -57, 0.5);
        level.addFreshEntity(stand);
        for (int i = 0; i < 40 && !stand.isInWater(); i++) stand.tick();
        assertTrue(stand.isInWater(), "물에 닿았다");
        assertEquals(0.014 * 0.91F, stand.vx(), 1.0E-9);
    }
}
