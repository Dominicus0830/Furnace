// 다른 스레드(다른 region)가 때린 넉백: 표시→넉백→보내기가 주인 큐 순서로 가서, 속도 패킷이 넉백 뒤 값으로 한 번 나간다.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import java.util.concurrent.Executors;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.sched.RegionPos;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.play.SetEntityMotion;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.Test;

class RegionPlayerKnockbackThreadTest {

    /** 나간 속도 패킷의 x 성분들. */
    private static java.util.List<Double> motionXs(ConcurrentEmbeddedChannel ch) {
        ch.runPendingTasks();
        var xs = new java.util.ArrayList<Double>();
        Object o;
        while ((o = ch.readOutbound()) != null) {
            var bb = (io.netty.buffer.ByteBuf) o;
            if (Types.readVarInt(bb) == SetEntityMotion.ID) {
                Types.readVarInt(bb);
                xs.add(org.domi.furnace.server.net.io.LpVec3.read(bb)[0]);
            }
            bb.release();
        }
        return xs;
    }

    @Test
    void knockbackFromAnotherThreadIsSentOnceWithTheKnockedBackVelocity() throws Exception {
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        ItemRegistry items = ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt");
        var io = Executors.newSingleThreadExecutor();
        try {
            World w = new World(new SuperflatWorldSource(reg, 0), new ChunkWorkerPool(1), sched, sched.regionThreadCount(), 16, 5, 5, reg.directBits(), 7, io);
            w.setRegistries(reg, items);
            RegionPos rp = new RegionPos(0, 0);
            var ch = new ConcurrentEmbeddedChannel();
            Player p = new Player(1, UUID.randomUUID(), "Hit", ch);
            p.teleporter(t -> {});
            p.publishPosition(8.5, -60, 8.5, 0, 0, true);
            sched.region(rp).execute(() -> {
                Region r = w.regionAt(rp);
                r.chunkAtBlocking(new org.domi.furnace.server.world.ChunkPos(0, 0));
                r.adopt(p);
            }).get();
            for (int i = 0; i < 3; i++) sched.region(rp).execute(() -> w.regionAt(rp).tick()).get();   // 서 있는 속도로 자리 잡기
            motionXs(ch);
            // 이 시험 스레드는 주인 region 스레드가 아니다 — 다른 region 의 공격자와 같다
            p.markHurt();
            p.knockback(0.4, 1.0, 0.0);
            sched.region(rp).execute(() -> w.regionAt(rp).tick()).get();   // 큐가 비고 넉백이 서버 속도에 반영 + 서버 travel
            sched.region(rp).execute(() -> w.regionAt(rp).tick()).get();   // 다음 틱 머리에서 보냄
            var xs = motionXs(ch);
            assertEquals(1, xs.size(), "속도 패킷은 한 번");
            double expected = -0.4 * (double) (0.6F * 0.91F);   // 넉백 뒤 서버 travel 한 번: 땅 마찰 0.6 × 0.91
            assertEquals(expected, xs.get(0), 2.0E-4, "넉백이 실린 값(travel 한 번 거침)이어야 한다");
        } finally {
            io.shutdown();
            sched.close();
        }
    }
}
