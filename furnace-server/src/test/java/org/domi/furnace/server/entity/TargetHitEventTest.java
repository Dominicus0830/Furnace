// 과녁 블록: 신호를 정한 뒤 TargetHitEvent(Paper) — 취소하면 신호도 통계도 없고, 세기를 바꾸면 그 세기로 켜진다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TargetHitEventTest {

    @BeforeEach
    void install() throws Exception {
        assumeTrue(org.domi.furnace.server.recipe.TestRecipes.manager() != null);
    }

    static final Pos AT = new Pos(3, -60, 3);

    static final class Lvl extends BlockPlacementTest.TestLevel {
        int mode;           // 0 통과, 1 취소, 2 세기를 7 로
        int seenPower = -1;
        @Override public GameEvents gameEvents() {
            return new GameEvents() {
                @Override public boolean wantsTargetHit() { return true; }
                @Override public int targetHit(Projectile p, String dim, Pos pos, int face, int power) {
                    seenPower = power;
                    return mode == 1 ? -1 : mode == 2 ? 7 : power;
                }
            };
        }
    }

    private static int power(Lvl level) {
        return B.prop("power").intValue(level.getBlockState(AT));
    }

    private static void shoot(Lvl level) {
        int s = level.getBlockState(AT);
        var arrow = new Arrow(level, level.nextEntityId(), AT.x() + 0.5, AT.y() + 0.5, AT.z() - 1.0);
        B.behavior(s).onProjectileHit(level, s, new Projectile.Hit(null, AT, Dir.NORTH, AT.x() + 0.5, AT.y() + 0.5, AT.z()), arrow);
    }

    @Test
    void eventSeesPowerAndCancelOrChangeIsApplied() {
        var level = new Lvl();
        level.setBlock(AT, B.defaultState(B.id("minecraft:target")), 3);

        level.mode = 1;   // 취소: 신호 없음
        shoot(level);
        assertEquals(15, level.seenPower, "가운데에 맞았으니 15");
        assertEquals(0, power(level));

        level.mode = 2;   // 세기 바꿈
        shoot(level);
        assertEquals(7, power(level));
    }
}
