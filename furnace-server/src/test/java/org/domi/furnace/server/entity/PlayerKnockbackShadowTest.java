// 플레이어 넉백 기준 = 서버 물리 그림자 속도(바닐라 deltaMovement). 기대값은 바닐라 1.21.1 LivingEntity.knockback 의 손계산이다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PlayerKnockbackShadowTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static Player player(double y, boolean ground, ConcurrentEmbeddedChannel ch) {
        var p = new Player(7, UUID.randomUUID(), "Steve", ch);
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        p.applyMove(0.5, y, 0.5, 0, 0, ground);
        p.motion().packetOnGround(ground);
        return p;
    }

    private static int motionPackets(ConcurrentEmbeddedChannel ch) {
        ch.runPendingTasks();
        int n = 0;
        Object o;
        while ((o = ch.readOutbound()) != null) {
            io.netty.buffer.ByteBuf bb = (io.netty.buffer.ByteBuf) o;
            if (org.domi.furnace.server.net.io.Types.readVarInt(bb) == org.domi.furnace.server.net.protocol.play.SetEntityMotion.ID) n++;
            bb.release();
        }
        return n;
    }

    @Test
    void standingPlayerKnockbackUsesTheServerVelocityAsBase() {
        var l = new PlayerMoveValidatorTest.Level();
        var p = player(-60, true, new ConcurrentEmbeddedChannel());
        p.motion().tick(l);
        p.motion().tick(l);   // 서 있는 플레이어: 땅 + vy = (0 − 0.08) × 0.98F
        double stand = -0.08 * (double) 0.98F;
        assertEquals(stand, p.motion().velocity()[1], 1e-12);
        assertTrue(p.motion().serverOnGround());
        p.knockback(0.4, 1.0, 0.0);   // 방향 (1, 0) → nx = 0.4
        var v = p.motion().velocity();
        assertEquals(-0.4, v[0], 1e-12, "x = 0/2 − 0.4");
        assertEquals(Math.min(0.4, stand / 2.0 + 0.4), v[1], 1e-12, "땅이면 min(0.4, y/2 + 세기)");
        assertEquals(0.0, v[2], 1e-12);
    }

    @Test
    void airbornePlayerKeepsItsVerticalVelocityAndHalvesTheHorizontalOne() {
        var l = new PlayerMoveValidatorTest.Level();
        var p = player(-50, false, new ConcurrentEmbeddedChannel());
        p.motion().setVelocity(0.2, -0.3, 0.1);
        p.knockback(0.4, 0.0, 1.0);
        var v = p.motion().velocity();
        assertEquals(0.2 / 2.0, v[0], 1e-12);
        assertEquals(-0.3, v[1], 1e-12, "공중이면 세로는 그대로");
        assertEquals(0.1 / 2.0 - 0.4, v[2], 1e-12);
    }

    @Test
    void hurtMarkedSendsTheCurrentVelocityOnceEvenWithoutKnockback() {
        var ch = new ConcurrentEmbeddedChannel();
        var p = player(-50, false, ch);
        motionPackets(ch);
        p.sendPendingKnockback();
        assertEquals(0, motionPackets(ch), "표시 없으면 안 보낸다");
        p.markHurt();
        p.sendPendingKnockback();
        assertEquals(1, motionPackets(ch), "표시가 섰으면 지금 속도를 한 번(바닐라 sendChanges)");
        p.sendPendingKnockback();
        assertEquals(0, motionPackets(ch));
    }

    @Test
    void meleeSendsNowAndRevertsTheVelocityToTheValueBeforeTheHit() {
        var ch = new ConcurrentEmbeddedChannel();
        var p = player(-50, false, ch);
        p.motion().setVelocity(0.0, -0.3, 0.0);
        motionPackets(ch);
        double[] saved = p.saveVelocityForMelee();
        p.knockback(0.4, 1.0, 0.0);
        p.markHurt();
        p.sendNowAndRevert(saved);
        assertEquals(1, motionPackets(ch), "틱을 기다리지 않고 바로 한 번");
        assertArrayEquals(new double[] {0.0, -0.3, 0.0}, p.motion().velocity(), 1e-12, "맞기 전 속도로 되돌림");
        p.sendNowAndRevert(saved);
        assertEquals(0, motionPackets(ch), "표시가 내려가 있으면 아무것도 안 한다");
    }

    private static Player playerWithEvents(ConcurrentEmbeddedChannel ch, org.domi.furnace.server.plugin.GameEvents ev) {
        var p = new Player(7, UUID.randomUUID(), "Steve", ch);
        var env = new PlayerVitalsTest.TestEnv();
        env.events = ev;
        p.vitals().env(env);
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        p.applyMove(0.5, -50, 0.5, 0, 0, false);
        return p;
    }

    @Test
    void velocityEventCancelKeepsTheMarkAndSendsNothingThenRetries() {
        var ch = new ConcurrentEmbeddedChannel();
        boolean[] cancel = {true};
        double[][] seen = new double[1][];
        var p = playerWithEvents(ch, new org.domi.furnace.server.plugin.GameEvents() {
            @Override public double[] playerVelocity(Player pl, double[] v) { seen[0] = v; return cancel[0] ? null : v; }
        });
        motionPackets(ch);
        p.motion().setVelocity(0.1, -0.3, 0.2);
        p.markHurt();
        p.sendPendingKnockback();
        assertEquals(0, motionPackets(ch), "취소하면 보내지 않는다");
        assertArrayEquals(new double[] {0.1, -0.3, 0.2}, seen[0], 1e-12, "처리기는 서버가 아는 현재 속도를 본다");
        cancel[0] = false;
        p.sendPendingKnockback();
        assertEquals(1, motionPackets(ch), "표시가 남아 있어 다음 틱에 다시 시도한다");
        p.sendPendingKnockback();
        assertEquals(0, motionPackets(ch));
    }

    @Test
    void velocityEventHandlerCanReplaceTheVelocityThatIsSent() {
        var ch = new ConcurrentEmbeddedChannel();
        var p = playerWithEvents(ch, new org.domi.furnace.server.plugin.GameEvents() {
            @Override public double[] playerVelocity(Player pl, double[] v) { return new double[] {1.0, 2.0, 3.0}; }
        });
        motionPackets(ch);
        p.markHurt();
        p.sendPendingKnockback();
        assertEquals(1, motionPackets(ch));
        assertArrayEquals(new double[] {1.0, 2.0, 3.0}, p.motion().velocity(), 1e-12, "처리기가 정한 속도가 서버 속도가 된다");
    }

    @Test
    void cancelledVelocityEventOnMeleeNeitherSendsNorRevertsNorClearsTheMark() {
        var ch = new ConcurrentEmbeddedChannel();
        var p = playerWithEvents(ch, new org.domi.furnace.server.plugin.GameEvents() {
            @Override public double[] playerVelocity(Player pl, double[] v) { return null; }
        });
        p.motion().setVelocity(0.0, -0.3, 0.0);
        motionPackets(ch);
        double[] saved = p.saveVelocityForMelee();
        p.knockback(0.4, 1.0, 0.0);
        p.markHurt();
        double[] after = p.motion().velocity();
        p.sendNowAndRevert(saved);
        assertEquals(0, motionPackets(ch));
        assertArrayEquals(after, p.motion().velocity(), 1e-12, "취소면 되돌리지 않는다");
    }

    @Test
    void meleeVelocityEventShowsTheVelocityBeforeTheHitAndRevertsToItAfterwards() {
        var ch = new ConcurrentEmbeddedChannel();
        double[][] seen = new double[1][];
        var p = playerWithEvents(ch, new org.domi.furnace.server.plugin.GameEvents() {
            @Override public double[] playerVelocity(Player pl, double[] v) { seen[0] = v; return new double[] {v[0] + 1.0, v[1], v[2]}; }
        });
        p.motion().setVelocity(0.0, -0.3, 0.0);
        motionPackets(ch);
        double[] saved = p.saveVelocityForMelee();
        p.knockback(0.4, 1.0, 0.0);
        p.markHurt();
        p.sendNowAndRevert(saved);
        assertArrayEquals(new double[] {0.0, -0.3, 0.0}, seen[0], 1e-12, "Paper Player.attack 은 맞기 전 속도(vec3d)를 이벤트에 준다");
        assertEquals(1, motionPackets(ch));
        assertArrayEquals(new double[] {0.0, -0.3, 0.0}, p.motion().velocity(), 1e-12, "보낸 뒤 맞기 전 속도로 되돌림");
    }

    /** 좀비 같은 몹이 때리면 바닐라 LivingEntity.hurt 의 기본 넉백 0.4 가 원인 위치 반대로 붙는다(수평 속도가 생긴다). */
    @Test
    void mobHitAppliesTheBaseHurtKnockbackAwayFromTheAttacker() {
        var level = new ZombieCombatTest.ArenaLevel();
        var p = player(-60, true, new ConcurrentEmbeddedChannel());
        for (int i = 0; i < 100; i++) p.vitals().tick(new PlayerVitals.Surroundings(true, false, false, false, null, false, -64));   // 접속 직후 무적 끝내기
        level.dayTime = 18000;
        var z = new Zombie(level, level.nextEntityId());
        z.moveTo(0.5, -60, 2.5, 0, 0);   // 플레이어(0.5, 0.5) 의 +z 쪽
        p.motion().tick(new PlayerMoveValidatorTest.Level());
        p.motion().tick(new PlayerMoveValidatorTest.Level());
        double stand = -0.08 * (double) 0.98F;
        assertTrue(p.hurtByMob(new Entity.Damage("mob_attack", false, false, false), 3.0F, z));
        var v = p.motion().velocity();
        assertEquals(0.0, v[0], 1e-12);
        assertEquals(Math.min(0.4, stand / 2.0 + 0.4F), v[1], 1e-12);
        assertEquals(-0.4F, v[2], 1e-12, "원인(+z) 반대(-z)로 0.4");
    }

    /** 플레이어의 속도는 튕겼을 때와 겉날개로 나는 동안에만 보는 사람에게 간다(ServerEntity.sendChanges — trackDeltas 가 거짓). */
    @Test
    void viewersGetTheVelocityOfPushedAndGlidingPlayers() {
        var ch = new ConcurrentEmbeddedChannel();
        var p = player(-50, false, ch);
        var sent = ((PlayerVitalsTest.TestEnv) p.vitals().env()).trackerPackets;
        motionPackets(ch);
        p.motion().setVelocity(0.1, 0.0, 0.0);
        for (int i = 0; i < 4; i++) p.sendTrackedVelocity();
        assertEquals(java.util.List.of(), sent, "그냥 움직이는 플레이어는 보내지 않는다");
        p.motion().push(0.5, 0.0, 0.0);
        p.sendTrackedVelocity();
        p.sendTrackedVelocity();
        assertEquals(java.util.List.of(new org.domi.furnace.server.net.protocol.play.SetEntityMotion(p.entityId(), 0.6, 0.0, 0.0)), sent, "튕기면 한 번");
        assertFalse(p.motion().hasImpulse());
        sent.clear();
        p.setFallFlying(true);
        for (int i = 0; i < 4; i++) {
            p.motion().setVelocity(1.0 + i, 0.0, 0.0);
            p.sendTrackedVelocity();
        }
        assertEquals(2, sent.size(), "나는 동안은 두 틱마다");
        assertEquals(0, motionPackets(ch), "본인에게는 가지 않는다");
        sent.clear();
        p.markHurt();
        p.sendPendingKnockback();
        assertEquals(1, sent.size(), "맞으면 본인과 보는 사람 모두에게");
        assertEquals(1, motionPackets(ch));
    }
}
