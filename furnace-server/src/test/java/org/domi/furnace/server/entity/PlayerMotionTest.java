// 서버가 아는 플레이어 속도(물리 그림자). 기대값은 바닐라 1.21.1 LivingEntity.travel·Paper jumpFromGround 의 손계산이다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PlayerMotionTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @AfterEach
    void reset() {
        PlayerMotion.sprintJumpFilter(false);
        PlayerMotion.clock(System::nanoTime);
    }

    /** 슈퍼플랫(바닥 윗면 y = -60). */
    private static Player player(double x, double y, double z, boolean onGround) {
        var p = new Player(7, UUID.randomUUID(), "Steve", new ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        p.applyMove(x, y, z, 0, 0, onGround);
        p.motion().packetOnGround(onGround);
        return p;
    }

    @Test
    void airborneFallsByVanillaGravityAndDragAndKeepsThePlayerPosition() {
        var l = new PlayerMoveValidatorTest.Level();
        var p = player(0.5, -50, 0.5, false);
        p.motion().tick(l);
        // travel: y = 0 − 0.08, 그다음 × 0.98F(float 리터럴 — 바닐라 그대로)
        double v1 = -0.08 * (double) 0.98F;
        assertEquals(v1, p.motion().velocity()[1], 0.0);
        p.motion().tick(l);
        assertEquals((v1 - 0.08) * (double) 0.98F, p.motion().velocity()[1], 0.0);
        assertEquals(-50, p.y(), 0.0, "바닐라는 doTick 뒤 마지막 받아들인 자리로 되돌린다 — 서버 travel 은 플레이어 자리를 옮기지 않는다");
        assertFalse(p.motion().serverOnGround());
    }

    @Test
    void standingOnTheGroundKeepsOneGravityStepAndStaysOnGround() {
        var l = new PlayerMoveValidatorTest.Level();
        var p = player(0.5, -60, 0.5, true);
        p.motion().tick(l);
        // 첫 틱: 속도 0 으로 move(0) — 충돌이 없어 땅 표시가 꺼진다(바닐라도 같다). travel 이 (0 − 0.08) × 0.98F 를 쓴다
        double stand = -0.08 * (double) 0.98F;
        assertEquals(stand, p.motion().velocity()[1], 0.0);
        assertFalse(p.motion().serverOnGround());
        // 둘째 틱부터: move(−0.0784) 가 바닥에 막혀 땅이 켜지고 y 속도는 0 이 된 뒤 같은 한 걸음이 다시 쓰인다
        p.motion().tick(l);
        assertEquals(stand, p.motion().velocity()[1], 0.0);
        assertTrue(p.motion().serverOnGround());
        assertTrue(p.motion().verticalCollisionBelow());
        p.motion().tick(l);
        assertEquals(stand, p.motion().velocity()[1], 0.0);
        assertTrue(p.motion().serverOnGround());
    }

    @Test
    void acceptedPacketKeepsClientHorizontalCollisionFlag() {
        var l = new PlayerMoveValidatorTest.Level();
        var p = player(0.5, -60, 0.5, true);
        PlayerMoveValidator.tick(p);
        assertTrue(PlayerMoveValidator.handle(l, p, new PlayerMoveValidator.Check(true, false, 0.6, -60, 0.5, 0, 0, true), true));
        assertTrue(p.motion().horizontalCollision());
        assertEquals(0.1, p.knownMovement()[0], 1e-9);
    }

    @Test
    void jumpPacketSetsJumpPowerAndSprintAddsHorizontalPointTwo() {
        var l = new PlayerMoveValidatorTest.Level();
        var p = player(0.5, -60, 0.5, true);
        p.sprinting(true);
        PlayerMoveValidator.tick(p);
        assertTrue(PlayerMoveValidator.handle(l, p, new PlayerMoveValidator.Check(true, false, 0.5, -59.58, 0.5, 0, 0), false));
        double[] v = p.motion().velocity();
        assertEquals((double) 0.42F, v[1], 1e-12, "y = 점프 힘(속성 0.42F)");
        assertEquals(0.0, v[0], 1e-12);
        assertEquals(0.2, v[2], 1e-12, "달리기: yaw 0 → (−sin·0.2, cos·0.2)");
        assertTrue(p.motion().hasImpulse());
        assertFalse(p.motion().serverOnGround(), "③ onGround = 패킷 값");
    }

    @Test
    void noJumpWhenServerSaysAirborneOrPacketSaysGround() {
        var l = new PlayerMoveValidatorTest.Level();
        var air = player(0.5, -55, 0.5, false);
        PlayerMoveValidator.tick(air);
        assertTrue(PlayerMoveValidator.handle(l, air, new PlayerMoveValidator.Check(true, false, 0.5, -54.9, 0.5, 0, 0), false));
        assertEquals(0.0, air.motion().velocity()[1], 1e-12, "서버가 땅이 아니라 보면 점프가 아니다");
        var ground = player(0.5, -60, 0.5, true);
        PlayerMoveValidator.tick(ground);
        assertTrue(PlayerMoveValidator.handle(l, ground, new PlayerMoveValidator.Check(true, false, 0.5, -59.9, 0.5, 0, 0), true));
        assertEquals(0.0, ground.motion().velocity()[1], 1e-12, "패킷이 땅이면 점프가 아니다");
    }

    @Test
    void paperSprintJumpFilterBlocksTheSecondHorizontalBoostWithin250ms() {
        PlayerMotion.sprintJumpFilter(true);
        long[] now = {1_000_000_000L};
        PlayerMotion.clock(() -> now[0]);
        var l = new PlayerMoveValidatorTest.Level();
        var p = player(0.5, -60, 0.5, true);
        p.sprinting(true);
        p.motion().jumpFromGround(l);
        assertEquals(0.2, p.motion().velocity()[2], 1e-12);
        p.motion().setVelocity(0, 0, 0);
        now[0] += 200_000_000L;
        p.motion().jumpFromGround(l);
        assertEquals(0.0, p.motion().velocity()[2], 1e-12, "250ms 안: y 만");
        assertEquals((double) 0.42F, p.motion().velocity()[1], 1e-12);
        now[0] += 100_000_000L;
        p.motion().setVelocity(0, 0, 0);
        p.motion().jumpFromGround(l);
        assertEquals(0.2, p.motion().velocity()[2], 1e-12, "300ms 뒤: 다시 가로 가속");
    }

    @Test
    void spectatorOnlyTicksWhenChunksAreLoaded_andNeverMovesThePlayer() {
        var l = new PlayerMoveValidatorTest.Level();
        var p = player(0.5, -50, 0.5, false);
        p.vitals().loadGameTypes(null, GameMode.SPECTATOR, false);
        p.motion().tick(l);
        assertEquals(-50, p.y(), 0.0);
    }

    @Test
    void ladderClampsAtFloatFifteenAndSneakingStopsSliding() {
        var l = new PlayerMoveValidatorTest.Level();
        l.setBlock(new org.domi.furnace.server.block.Pos(0, -59, 0), org.domi.furnace.server.block.B.defaultState("ladder"), 2);
        var slide = player(0.5, -59, 0.5, false);
        slide.motion().setVelocity(0, -1.0, 0);
        slide.motion().tick(l);
        // 묶음 경계는 float 리터럴 −0.15F, 그다음 중력 −0.08 과 × 0.98F
        assertEquals((-0.15000000596046448 - 0.08) * (double) 0.98F, slide.motion().velocity()[1], 0.0);
        var stay = player(0.5, -59, 0.5, false);
        stay.sneaking(true);
        stay.motion().setVelocity(0, -1.0, 0);
        stay.motion().tick(l);
        assertEquals(-0.08 * (double) 0.98F, stay.motion().velocity()[1], 0.0, "사다리에서 웅크린 플레이어는 미끄러지지 않는다(handleOnClimbable)");
    }

    /** 점프 이벤트를 받는 슈퍼플랫. allow=false 면 취소. */
    private static final class JumpLevel extends org.domi.furnace.server.block.BlockPlacementTest.TestLevel {
        boolean allow = true;
        double[] seen;
        double[] backTo;

        @Override
        protected org.domi.furnace.server.block.LevelServices services() {
            return new org.domi.furnace.server.block.LevelServices.Delegating(org.domi.furnace.server.block.LevelServices.DEFAULT) {
                @Override public org.domi.furnace.server.plugin.GameEvents gameEvents() {
                    return new org.domi.furnace.server.plugin.GameEvents() {
                        @Override public double[] playerJump(Player p, double fx, double fy, double fz, float fyaw, float fpitch,
                                                             double tx, double ty, double tz, float tyaw, float tpitch) {
                            seen = new double[] {fx, fy, fz, tx, ty, tz};
                            if (allow) return null;
                            return backTo != null ? backTo : new double[] {fx, fy, fz, fyaw, fpitch};
                        }
                    };
                }
            };
        }
    }

    @Test
    void playerJumpEventCarriesFromAndToAndCancelRevertsWithoutJumping() {
        var l = new JumpLevel();
        var p = player(0.5, -60, 0.5, true);
        PlayerMoveValidator.tick(p);
        l.allow = false;
        assertFalse(PlayerMoveValidator.handle(l, p, new PlayerMoveValidator.Check(true, false, 0.5, -59.58, 0.5, 0, 0), false));
        assertArrayEquals(new double[] {0.5, -60, 0.5, 0.5, -59.58, 0.5}, l.seen, 0.0);
        assertEquals(0.0, p.motion().velocity()[1], 0.0, "취소하면 점프 속도를 쓰지 않는다");
        assertEquals(-60, p.y(), 0.0);
        l.allow = true;
        PlayerMoveValidator.tick(p);
        assertTrue(PlayerMoveValidator.handle(l, p, new PlayerMoveValidator.Check(true, false, 0.5, -59.58, 0.5, 0, 0), false));
        assertEquals((double) 0.42F, p.motion().velocity()[1], 1e-12);
    }

    @Test
    void cancelledJumpRevertsToTheHandlersFromAndResetsTheMoveEventBase() {
        var l = new JumpLevel();
        var p = player(0.5, -60, 0.5, true);
        PlayerMoveValidator.tick(p);
        l.allow = false;
        l.backTo = new double[] {3.5, -60, 4.5, 90, 0};
        assertFalse(PlayerMoveValidator.handle(l, p, new PlayerMoveValidator.Check(true, false, 0.5, -59.58, 0.5, 0, 0), false));
        assertEquals(3.5, p.x(), 0.0);
        assertEquals(4.5, p.z(), 0.0);
        assertEquals(3.5, p.moveEventX(), 0.0, "Paper internalTeleport 는 이동 이벤트 기준 자리도 텔레포트 자리로 잡는다");
        assertEquals(0.0, p.motion().velocity()[1], 0.0);
    }
}
