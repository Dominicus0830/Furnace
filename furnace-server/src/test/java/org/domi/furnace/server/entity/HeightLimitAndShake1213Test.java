// 1.21.3 에서 한 칸 낮아진 높이 한계(getMaxY = 맨 위 칸)와 화살 흔들림.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class HeightLimitAndShake1213Test {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @Test
    void fallingBlockExpiresRightAboveTheTopBlock() {
        var level = new BlockPlacementTest.TestLevel();
        assertTrue(fallsAway(level, level.maxBuildHeight() + 0.5), "맨 위 칸 바로 위는 밖이다");
        assertFalse(fallsAway(level, level.maxBuildHeight() - 0.5), "맨 위 칸은 안이다");
    }

    private static boolean fallsAway(BlockPlacementTest.TestLevel level, double y) {
        var sand = FallingBlockEntity.forApi(level, 0.5, y, 0.5, B.defaultState("minecraft:sand"));
        sand.setNoGravity(true);
        sand.dropItem = false;
        sand.time = 100;
        sand.tick();
        return sand.isRemoved();
    }

    @Test
    void windChargeIsGoneThirtyBlocksAboveTheTop() {
        var level = new BlockPlacementTest.TestLevel();
        assertTrue(chargeGone(level, level.maxBuildHeight() + 30.5));
        assertFalse(chargeGone(level, level.maxBuildHeight() + 29.5));
    }

    private static boolean chargeGone(BlockPlacementTest.TestLevel level, double y) {
        var charge = new WindCharge(level, level.nextEntityId());
        charge.moveTo(0.5, y, 0.5, 0, 0);
        level.addFreshEntity(charge);
        charge.tick();
        return charge.isRemoved();
    }

    @Test
    void arrowShakesWhenItIsMarkedStuckAfterItsFirstTick() {
        var level = new BlockPlacementTest.TestLevel();
        var fresh = new Arrow(level, level.nextEntityId(), 0.5, -50.0, 0.5);
        fresh.setInGround(true);
        assertEquals(0, fresh.shakeTime, "첫 틱 전(불러올 때)에는 흔들리지 않는다");
        var arrow = new Arrow(level, level.nextEntityId(), 0.5, -50.0, 0.5);
        level.addFreshEntity(arrow);
        arrow.tick();
        arrow.setInGround(true);
        assertEquals(7, arrow.shakeTime);
    }
}
