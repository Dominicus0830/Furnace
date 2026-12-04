// 플레이어에게 가는 밀기·철퇴·폭발·엔티티 밀기가 서버 속도 그림자를 바닐라처럼 바꾸는지. 기대값은 바닐라 1.21.1 손계산이다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PlayerPushShadowTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static Player player(double x, double z, ConcurrentEmbeddedChannel ch) {
        var p = new Player(7, UUID.randomUUID(), "Steve", ch);
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        p.applyMove(x, -50, z, 0, 0, false);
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
    void pushAddsToTheServerVelocityWithoutSendingAnything() {
        var ch = new ConcurrentEmbeddedChannel();
        var p = player(0.5, 0.5, ch);
        motionPackets(ch);
        p.motion().setVelocity(0.1, -0.2, 0.0);
        p.addDeltaMovement(0.3, 0.7, -0.4);
        assertArrayEquals(new double[] {0.4, 0.5, -0.4}, p.motion().velocity(), 1e-12);
        assertTrue(p.motion().hasImpulse(), "Entity.push 는 hasImpulse 를 세운다");
        assertEquals(0, motionPackets(ch), "바닐라 push 는 패킷을 보내지 않는다");
    }

    @Test
    void maceStylePushSendsTheCurrentVelocityRightAway() {
        var ch = new ConcurrentEmbeddedChannel();
        var p = player(0.5, 0.5, ch);
        motionPackets(ch);
        p.motion().setVelocity(0.1, -0.2, 0.0);
        p.pushAndSendNow(0.3, 0.7F, 0.1);
        assertArrayEquals(new double[] {0.4, 0.7F - 0.2, 0.1}, p.motion().velocity(), 1e-6);
        assertEquals(1, motionPackets(ch));
        p.setVelocityYAndSendNow(0.01F);
        assertEquals(0.01F, p.motion().velocity()[1], 1e-12, "Y 만 0.01F");
        assertEquals(0.4, p.motion().velocity()[0], 1e-12);
        assertEquals(1, motionPackets(ch));
    }

    @Test
    void explosionVelocityIsAddedWithoutImpulseOrPacket() {
        var ch = new ConcurrentEmbeddedChannel();
        var p = player(0.5, 0.5, ch);
        motionPackets(ch);
        p.motion().setVelocity(0.0, -0.1, 0.0);
        p.addVelocityNoImpulse(0.5, 0.25, -0.5);
        assertArrayEquals(new double[] {0.5, 0.15, -0.5}, p.motion().velocity(), 1e-12);
        assertFalse(p.motion().hasImpulse(), "Explosion 은 setDeltaMovement 라 hasImpulse 를 세우지 않는다");
        assertEquals(0, motionPackets(ch));
    }

    @Test
    void attackerLosesSixtyPercentOfHorizontalVelocity() {
        var p = player(0.5, 0.5, new ConcurrentEmbeddedChannel());
        p.motion().setVelocity(1.0, -0.3, -0.5);
        p.scaleVelocityAfterAttack();
        assertArrayEquals(new double[] {0.6, -0.3, -0.3}, p.motion().velocity(), 1e-12);
    }

    @Test
    void twoPlayersPushEachOtherByVanillaEntityPush() {
        var a = player(0.0, 0.0, new ConcurrentEmbeddedChannel());
        var b = player(0.5, 0.0, new ConcurrentEmbeddedChannel());
        PushScratch.pushPlayers(a, b);   // this=b, other=a: dx = a − b = −0.5 → d = sqrt(0.5) → dx/d·min(1,1/d)·0.05F
        double d = Math.sqrt(0.5);
        double dx = -0.5 / d;
        double f = Math.min(1.0, 1.0 / d);
        dx = dx * f * (double) 0.05F;
        assertEquals(-dx, b.motion().velocity()[0], 1e-12, "후보 b 는 −d");
        assertEquals(dx, a.motion().velocity()[0], 1e-12, "pusher a 는 +d");
        assertEquals(0.0, a.motion().velocity()[2], 1e-12);
        assertTrue(a.motion().hasImpulse() && b.motion().hasImpulse());
    }

    @Test
    void players_closerThanOnePointZeroOneDoNotPush() {
        var a = player(0.0, 0.0, new ConcurrentEmbeddedChannel());
        var b = player(0.005, 0.0, new ConcurrentEmbeddedChannel());
        PushScratch.pushPlayers(a, b);
        assertArrayEquals(new double[] {0, 0, 0}, a.motion().velocity(), 0.0);
        assertArrayEquals(new double[] {0, 0, 0}, b.motion().velocity(), 0.0);
    }

    @Test
    void riptideLiftBlockedByACeilingZeroesTheVerticalVelocity() {
        var l = new PlayerMoveValidatorTest.Level();
        var p = new Player(7, UUID.randomUUID(), "Steve", new ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        p.applyMove(0.5, -60, 0.5, 0, 0, true);
        p.motion().packetOnGround(true);
        l.setBlock(new org.domi.furnace.server.block.Pos(0, -58, 0), org.domi.furnace.server.block.B.defaultState("stone"), 2);   // 머리 위 천장
        p.motion().setVelocity(0.0, 0.0, 0.0);
        p.addDeltaMovement(0.3, 0.9, 0.0);   // 급류 push
        p.motion().moveOnce(l, 0.0, 1.1999999F, 0.0);   // 천장에 막힌 서버 move(SELF)
        var v = p.motion().velocity();
        assertEquals(0.0, v[1], 1e-12, "막히면 updateEntityAfterFallOn 이 Y 속도를 0 으로");
        assertEquals(0.3, v[0], 1e-12);
        assertEquals(-60.0, p.y(), 0.0, "플레이어 위치는 그대로(다음 이동 패킷이 정한다)");
    }

    @Test
    void riptideLiftWithoutACeilingKeepsTheVerticalVelocity() {
        var l = new PlayerMoveValidatorTest.Level();
        var p = new Player(7, UUID.randomUUID(), "Steve", new ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        p.applyMove(0.5, -60, 0.5, 0, 0, true);
        p.motion().packetOnGround(true);
        p.motion().setVelocity(0.0, 0.0, 0.0);
        p.addDeltaMovement(0.0, 0.9, 0.0);
        p.motion().moveOnce(l, 0.0, 1.1999999F, 0.0);
        assertEquals(0.9, p.motion().velocity()[1], 1e-12);
    }
}
