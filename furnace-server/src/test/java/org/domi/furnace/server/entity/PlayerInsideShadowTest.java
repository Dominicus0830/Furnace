// 서버 move(그림자)의 블록 안 속도 효과: 거미줄·가루눈 끼임, 꿀 미끄럼, 거품 기둥 식. 기대값은 바닐라 1.21.1 Entity.move·각 블록 entityInside 의 손계산이다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.types.BubbleColumnBlock;
import org.domi.furnace.server.block.types.HoneyBlock;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PlayerInsideShadowTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static Player player(double x, double y, double z) {
        var p = new Player(7, UUID.randomUUID(), "Steve", new ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        p.applyMove(x, y, z, 0, 0, false);
        p.motion().packetOnGround(false);
        return p;
    }

    @Test
    void cobwebMakesTheNextServerMoveStuckAndZeroesTheVelocity() {
        var l = new PlayerMoveValidatorTest.Level();
        l.setBlock(new Pos(0, -51, 0), B.defaultState("cobweb"), 2);
        var p = player(0.5, -50, 0.5);
        p.motion().tick(l);   // 속도 0 이라 제자리 move — 몸이 거미줄 칸(-51)에 닿지 않는다
        p.motion().tick(l);   // 중력 한 걸음(-0.0784) 내려가 거미줄에 닿는다 → 끼임 배수(0.25, 0.05, 0.25) 예약
        double fall2 = (-0.08 * (double) 0.98F - 0.08) * (double) 0.98F;
        assertEquals(fall2, p.motion().velocity()[1], 1e-12, "끼임은 다음 move 부터");
        p.motion().tick(l);   // movement × 배수, 속도 0 으로 시작 → move 뒤 중력 한 걸음만 남는다(끼지 않았다면 -0.23)
        assertEquals(-0.08 * (double) 0.98F, p.motion().velocity()[1], 1e-12);
        assertEquals(0.0, p.motion().velocity()[0], 1e-12);
    }

    @Test
    void powderSnowOnlyStucksWhenTheFeetBlockIsPowderSnow() {
        var l = new PlayerMoveValidatorTest.Level();
        var snow = B.defaultState("powder_snow");
        l.setBlock(new Pos(0, -52, 0), snow, 2);
        var p = player(0.5, -50.5, 0.5);   // 발 칸 -51 은 공기, 몸통 위쪽만 걸치지 않는다 → 끼임 없음
        p.motion().tick(l);
        p.motion().tick(l);
        assertEquals(-0.08 * (double) 0.98F - 0.08 * (double) 0.98F, p.motion().velocity()[1], 0.2, "끼이지 않으면 계속 떨어진다");
        assertTrue(p.motion().velocity()[1] < -0.1);
    }

    @Test
    void honeySlideClampsVyAndScalesHorizontalLikeVanilla() {
        var l = new PlayerMoveValidatorTest.Level();
        l.setBlock(new Pos(1, -51, 0), B.defaultState("honey_block"), 2);
        var p = player(0.75, -50, 0.5);
        p.motion().setVelocity(0.0, -0.5, 0.0);
        p.motion().tick(l);
        double vyBeforeMoveEnd = -0.5 - 0.08;            // travel: 중력 뒤 move
        double f = -0.05 / vyBeforeMoveEnd;              // vy < -0.13 → 가로도 같은 비율
        // move 뒤: vy 를 -0.05 로 묶고(가로는 f 배), travel 이 그 뒤 중력과 항력을 건다
        assertEquals((-0.05 - 0.08) * (double) 0.98F, p.motion().velocity()[1], 1e-12);
        assertEquals(f, HoneyBlock.slideScale(vyBeforeMoveEnd), 0.0);
        assertEquals(1.0, HoneyBlock.slideScale(-0.1), 0.0, "-0.13 이상이면 가로는 그대로");
    }

    @Test
    void bubbleColumnFormulasMatchVanillaAndMobsShareThem() {
        assertEquals(Math.max(-0.9, -0.2 - 0.03), BubbleColumnBlock.aboveVy(true, -0.2), 0.0);
        assertEquals(Math.min(1.8, 1.75 + 0.1), BubbleColumnBlock.aboveVy(false, 1.75), 0.0);
        assertEquals(Math.max(-0.3, -0.29 - 0.03), BubbleColumnBlock.insideVy(true, -0.29), 0.0);
        assertEquals(Math.min(0.7, 0.69 + 0.06), BubbleColumnBlock.insideVy(false, 0.69), 0.0);
    }
}
