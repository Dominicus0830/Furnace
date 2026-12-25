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
    void powderSnowStucksWhenTheFeetBlockIsPowderSnow() {
        var l = new PlayerMoveValidatorTest.Level();
        l.setBlock(new Pos(0, -51, 0), B.defaultState("powder_snow"), 2);
        var p = player(0.5, -50.9, 0.5);   // 발 칸(-51)이 가루눈
        p.motion().tick(l);
        assertArrayEquals(new double[] {0.9F, 1.5, 0.9F}, p.motion().stuckMultiplier(), 0.0);
        p.motion().tick(l);   // 속도 0 으로 시작 → move 뒤 중력 한 걸음만 남는다
        assertEquals(-0.08 * (double) 0.98F, p.motion().velocity()[1], 1e-12);
        assertArrayEquals(new double[] {0, 0, 0}, p.motion().stuckMultiplier(), 0.0, "끼임 move 로 몸이 가루눈 밖(-51.02)으로 내려가 다시 예약되지 않는다");
    }

    @Test
    void powderSnowAboveTheFeetDoesNotStuck() {
        var l = new PlayerMoveValidatorTest.Level();
        l.setBlock(new Pos(0, -50, 0), B.defaultState("powder_snow"), 2);   // 몸통 위쪽만 걸친다, 발 칸(-51)은 공기
        var p = player(0.5, -50.9, 0.5);
        p.motion().tick(l);
        assertArrayEquals(new double[] {0, 0, 0}, p.motion().stuckMultiplier(), 0.0);
        p.motion().tick(l);
        assertEquals((-0.08 * (double) 0.98F - 0.08) * (double) 0.98F, p.motion().velocity()[1], 1e-12, "끼이지 않으면 계속 가속");
    }

    @Test
    void sweetBerryBushAndCobwebReserveTheirVanillaMultipliers() {
        var l = new PlayerMoveValidatorTest.Level();
        l.setBlock(new Pos(0, -51, 0), B.defaultState("sweet_berry_bush"), 2);
        var p = player(0.5, -50.9, 0.5);
        p.motion().tick(l);
        assertArrayEquals(new double[] {0.8F, 0.75, 0.8F}, p.motion().stuckMultiplier(), 0.0);
        var l2 = new PlayerMoveValidatorTest.Level();
        l2.setBlock(new Pos(0, -51, 0), B.defaultState("cobweb"), 2);
        var q = player(0.5, -50.9, 0.5);
        q.motion().tick(l2);
        assertArrayEquals(new double[] {0.25, 0.05F, 0.25}, q.motion().stuckMultiplier(), 0.0);
    }

    @Test
    void theBodyBoxDecidesWhichCellsCountIncludingTheBoundary() {
        var l = new PlayerMoveValidatorTest.Level();
        l.setBlock(new Pos(1, -51, 0), B.defaultState("cobweb"), 2);
        var p = player(0.7, -50.9, 0.5);   // 몸통 x 0.4~1.0: 오른쪽 면이 칸 경계 1.0 에 닿기만 한다(1e-7 안쪽이라 제외)
        p.motion().tick(l);
        assertArrayEquals(new double[] {0, 0, 0}, p.motion().stuckMultiplier(), 0.0);
        var q = player(0.7001, -50.9, 0.5);   // 0.0001 걸치면 포함
        q.motion().tick(l);
        assertEquals(0.25, q.motion().stuckMultiplier()[0], 0.0);
    }

    @Test
    void honeySlideClampsVyAndScalesHorizontalLikeVanilla() {
        var l = new PlayerMoveValidatorTest.Level();
        l.setBlock(new Pos(1, -51, 0), B.defaultState("honey_block"), 2);
        var p = player(0.75, -50, 0.5);
        p.motion().setVelocity(0.0, -0.5, 0.0);
        p.motion().tick(l);
        // move 는 부딪히지 않으므로 travel 끝의 vy 는 중력·항력을 건 값이다. 꿀은 그것을 되돌린 속도(-0.5)로 판정하고 -0.05 를 다시 건 값으로 묶는다
        double vyAfterTravel = (-0.5 - 0.08) * (double) 0.98F;
        double f = -0.05 / (vyAfterTravel / 0.98F + 0.08);   // 가로도 같은 비율
        assertEquals(HoneyBlock.SLIDE_VY, p.motion().velocity()[1], 0.0);
        assertEquals(f, HoneyBlock.slideScale(vyAfterTravel), 0.0);
        assertEquals(1.0, HoneyBlock.slideScale(-0.1), 0.0, "-0.13 이상이면 가로는 그대로");
    }

    @Test
    void honeySlideScalesTheHorizontalVelocityByTheSameRatio() {
        var l = new PlayerMoveValidatorTest.Level();
        l.setBlock(new Pos(1, -51, 0), B.defaultState("honey_block"), 2);
        var p = player(0.75, -50, 0.4);
        p.motion().setVelocity(0.0, -0.5, 0.1);   // 면을 따라 z 로 움직인다(꿀 칸 z 0~1 안)
        p.motion().tick(l);
        double f = HoneyBlock.slideScale((-0.5 - 0.08) * (double) 0.98F);   // travel 끝의 vy 로 셈한다
        assertEquals(0.1 * f * (double) 0.91F, p.motion().velocity()[2], 1e-12);
    }

    @Test
    void bubbleColumnFormulasMatchVanillaAndMobsShareThem() {
        assertEquals(Math.max(-0.9, -0.2 - 0.03), BubbleColumnBlock.aboveVy(true, -0.2), 0.0);
        assertEquals(Math.min(1.8, 1.75 + 0.1), BubbleColumnBlock.aboveVy(false, 1.75), 0.0);
        assertEquals(Math.max(-0.3, -0.29 - 0.03), BubbleColumnBlock.insideVy(true, -0.29), 0.0);
        assertEquals(Math.min(0.7, 0.69 + 0.06), BubbleColumnBlock.insideVy(false, 0.69), 0.0);
    }

    @Test
    void anElytraTickRunsTheSameServerMoveAndTheCellsEffectsApplyAtTheShadowEnd() {
        var l = new PlayerMoveValidatorTest.Level();
        l.setBlock(new Pos(0, -53, 0), B.defaultState("cobweb"), 2);
        var p = player(0.5, -50, 0.5);
        p.setFallFlying(true);
        p.flyVx = 0.0; p.flyVy = -3.0; p.flyVz = 0.0;   // 세로로 급강하
        p.motion().tick(l);
        assertTrue(p.motion().shadowMoved(), "겉날개도 서버 move(SELF) 를 한다");
        assertTrue(p.motion().shadowY() < -52.0, "속도만큼 내려간 그림자 끝 자리");
        assertArrayEquals(new double[] {0.25, 0.05F, 0.25}, p.motion().stuckMultiplier(), 0.0, "그 자리의 거미줄 끼임이 같은 move 에서 예약된다");
        assertEquals(p.flyVy, p.motion().velocity()[1], 0.0, "속도는 Player.flyV* 와 이어진다");
        assertEquals(-50, p.y(), 0.0, "실제 자리는 그대로");
    }
}
