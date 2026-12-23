// 우클릭 요청 제한이 실제 접속에서 도는지: 넘는 요청은 블록 확인(ack)도 없이 버려지고 접속은 남는다. 죽은 플레이어의 요청도 버린다(Paper).
package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import java.nio.file.Path;
import java.util.Properties;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.entity.EntityIdAllocator;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.domi.furnace.server.net.protocol.play.BlockChangedAck;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@Timeout(60)
class UseLimitPacketTest {

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private NetworkServer server;

    /** 창을 1분으로 넓혀 기계가 느려도 스무 개가 한 창에 든다. */
    private int start(int windowMs) throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        core.world().startTicking();
        Properties p = new Properties();
        p.setProperty("limits.use-window-ms", Integer.toString(windowMs));
        ServerLoginContext login = new ServerLoginContext(false, false, false, true, false, false, true, 20, "t",
                null, null, core.lists(), null, null).core(core).limits(ConnectionLimits.fromProperties(p, m -> { }));
        server = new NetworkServer(0, -1, login, sched, core.world(), new EntityIdAllocator());
        return server.start();
    }

    @AfterEach
    void tearDown() throws Exception {
        if (server != null) server.stop();
        if (core != null) core.plugins().close();
        if (sched != null) sched.close();
        TestServers.drainIoPools();
    }

    private Player online(TestClient c) throws InterruptedException {
        for (int i = 0; i < 1000; i++) {
            Player p = core.playerByUuid(c.uuid);
            if (p != null && p.ownerRegion != null) return p;
            Thread.sleep(10);
        }
        throw new AssertionError("월드에 들어오지 않는다");
    }

    private static void use(TestClient c, int seq) throws Exception {
        c.write(PacketIds.PLAY_SERVERBOUND_USE_ITEM, b -> {
            Types.writeVarInt(b, 0);
            Types.writeVarInt(b, seq);
            b.writeFloat(0F);
            b.writeFloat(0F);
        });
    }

    /** 확인 번호가 {@code want} 에 닿을 때까지 읽고 반 초 더 본 뒤, 받은 가장 큰 번호. */
    private static int lastAck(TestClient c, int want) throws Exception { return lastAck(c, want, 20_000); }

    private static int lastAck(TestClient c, int want, long millis) throws Exception {
        int max = -1;
        long end = System.nanoTime() + millis * 1_000_000L;
        while (System.nanoTime() < end) {
            ByteBuf f = c.poll(500);
            if (f != null && Types.readVarInt(f) == BlockChangedAck.ID) max = Math.max(max, Types.readVarInt(f));
            if (max >= want && end - System.nanoTime() > 500_000_000L) end = System.nanoTime() + 500_000_000L;
        }
        return max;
    }

    @Test
    void requestsBeyondNineAreDroppedWithoutAck() throws Exception {
        int port = start(60_000);
        try (TestClient c = TestClient.join(port, "Alex")) {
            Player p = online(c);
            for (int i = 1; i <= 20; i++) use(c, i);
            assertEquals(9, lastAck(c, 9));
            assertTrue(!p.isDisconnected(), "버릴 뿐 끊지 않는다");
        }
    }

    @Test
    void zeroIsVanilla() throws Exception {
        int port = start(0);
        try (TestClient c = TestClient.join(port, "Alex")) {
            online(c);
            for (int i = 1; i <= 20; i++) use(c, i);
            assertEquals(20, lastAck(c, 20));
        }
    }

    @Test
    void deadPlayersRequestsAreDropped() throws Exception {
        int port = start(0);
        try (TestClient c = TestClient.join(port, "Alex")) {
            Player p = online(c);
            use(c, 1);
            assertEquals(1, lastAck(c, 1));
            p.vitals().setHealthValue(0F);
            use(c, 2);
            assertEquals(-1, lastAck(c, 2, 2_000), "죽은 동안은 확인도 없다");
        }
    }
}
