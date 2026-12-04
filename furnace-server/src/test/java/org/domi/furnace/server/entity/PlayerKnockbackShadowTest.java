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
}
