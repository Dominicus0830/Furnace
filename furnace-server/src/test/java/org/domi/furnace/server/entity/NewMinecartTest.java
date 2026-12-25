// 1.21.3 minecart_improvements: 새 광산 수레 움직임(바닐라 NewMinecartBehavior 식을 손으로 풀어 대조)과 걸음 기록·속도 규칙.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.data.FeatureFlags;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class NewMinecartTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        org.domi.furnace.server.item.ItemContext.installTags(org.domi.furnace.server.item.ItemContext.gameplayTags());
        FeatureFlags.install(Set.of(FeatureFlags.VANILLA, FeatureFlags.MINECART_IMPROVEMENTS));
    }

    @AfterAll
    static void restore() { FeatureFlags.install(Set.of(FeatureFlags.VANILLA)); }

    private static BlockPlacementTest.TestLevel track(int from, int to) {
        var level = new BlockPlacementTest.TestLevel();
        for (int x = from; x <= to; x++) {
            for (int z = -2; z <= 2; z++) level.setBlock(new Pos(x, -61, z), B.defaultState("minecraft:stone"), 3);
            level.setBlock(new Pos(x, -60, 0), B.prop("shape").with(B.defaultState("minecraft:rail"), "east_west"), 2);
        }
        return level;
    }

    private static Minecart cart(BlockPlacementTest.TestLevel level, double x) {
        Minecart m = (Minecart) AbstractMinecart.create(level, x, -60 + 0.0625, 0.5, AbstractMinecart.Type.RIDEABLE);
        level.addFreshEntity(m);
        return m;
    }

    private static void tick(Entity e) {
        e.setOldPosAndRot();
        e.tickCount++;
        e.tick();
    }

    @Test
    void flatRailUsesNewSlowdownAndHeight() {
        var level = track(-6, 6);
        Minecart m = cart(level, -4.5);
        assertInstanceOf(NewMinecartBehavior.class, m.getBehavior());
        m.setDeltaMovement(0.3, 0.0, 0.0);
        tick(m);
        // 첫 걸음에 v × 0.975(빈 수레) 뒤 그만큼 간다. 높이는 레일 칸 + 0.1
        assertEquals(-4.5 + 0.3 * 0.975, m.x(), 1.0E-9);
        assertEquals(-60 + 0.1, m.y(), 1.0E-9);
        assertEquals(0.3 * 0.975, m.vx(), 1.0E-9);
        var steps = ((NewMinecartBehavior) m.getBehavior()).lerpSteps;
        assertFalse(steps.isEmpty());
        assertEquals(m.x(), steps.getLast().position().x(), 1.0E-9);
    }

    /** Paper Minecart#setFrictionState(FALSE): 빈 수레도 느려지지 않는다. */
    @Test
    void frictionStateFalseKeepsSpeed() {
        var level = track(-6, 6);
        Minecart m = cart(level, -4.5);
        m.frictionState = 1;
        m.setDeltaMovement(0.3, 0.0, 0.0);
        tick(m);
        assertEquals(0.3, m.vx(), 1.0E-9);
        assertEquals(-4.5 + 0.3, m.x(), 1.0E-9);
    }

    @Test
    void maxSpeedFollowsRuleAndPluginValue() {
        var level = track(-6, 12);
        Minecart m = cart(level, -5.5);
        m.setDeltaMovement(2.0, 0.0, 0.0);
        tick(m);
        assertEquals(-5.5 + 0.4, m.x(), 1.0E-9, "기본 규칙 minecartMaxSpeed 8 = 틱당 0.4");
        m.maxSpeed = 2.0;
        m.maxSpeedSet = true;
        m.setDeltaMovement(2.0, 0.0, 0.0);
        double x = m.x();
        tick(m);
        assertEquals(x + 2.0 * 0.975, m.x(), 1.0E-9, "한 틱에 여러 칸");
    }

    @Test
    void poweredRailOffStopsSlowCart() {
        var level = track(-6, 6);
        level.setBlock(new Pos(-5, -60, 0), B.prop("shape").with(B.defaultState("minecraft:powered_rail"), "east_west"), 2);
        Minecart m = cart(level, -4.5);
        m.setDeltaMovement(0.02, 0.0, 0.0);
        tick(m);
        assertEquals(0.0, m.vx(), 1.0E-9);
        assertEquals(-4.5, m.x(), 1.0E-9);
    }

    @Test
    void climbsSlopeThroughSupportBlock() {
        var level = track(-6, 2);
        // x=3 비탈, x=4 는 받침돌 위 비탈: 바닐라 MinecartCollisionContext 처럼 오르는 쪽 옆 칸(받침돌)에 걸리지 않는다
        for (int x = 3; x <= 4; x++) for (int z = -2; z <= 2; z++) level.setBlock(new Pos(x, -61, z), B.defaultState("minecraft:stone"), 3);
        var ascending = B.prop("shape").with(B.defaultState("minecraft:rail"), "ascending_east");
        level.setBlock(new Pos(3, -60, 0), ascending, 2);
        level.setBlock(new Pos(4, -60, 0), B.defaultState("minecraft:stone"), 2);
        level.setBlock(new Pos(4, -59, 0), ascending, 2);
        Minecart m = cart(level, 1.5);
        m.setDeltaMovement(0.8, 0.0, 0.0);
        double highest = m.y(), furthest = m.x();
        for (int i = 0; i < 12; i++) {
            tick(m);
            highest = Math.max(highest, m.y());
            furthest = Math.max(furthest, m.x());
        }
        assertTrue(furthest > 4.0, "받침돌에 막히지 않는다: x=" + furthest);
        assertTrue(highest > -59.0, "비탈을 오른다: y=" + highest);
    }
}
