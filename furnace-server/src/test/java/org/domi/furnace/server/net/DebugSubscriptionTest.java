// 디버그 구독(1.21.10 debug/*): 구독한 OP 에게만 블록·엔티티·사건 값이 간다.
package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BooleanSupplier;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.debug.DebugKind;
import org.domi.furnace.server.entity.EntityIdAllocator;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DebugSubscriptionTest {
    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private NetworkServer server;
    private int port;

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        core.world().startTicking();
        ServerLoginContext login = new ServerLoginContext(false, false, false, true, false, false, true, 20, "A Furnace",
                null, null, core.lists(), null, null).core(core);
        server = new NetworkServer(0, -1, login, sched, core.world(), new EntityIdAllocator());
        port = server.start();
    }

    @AfterEach
    void tearDown() throws Exception {
        if (server != null) server.stop();
        core.plugins().close();
        sched.close();
        TestServers.drainIoPools();
    }

    private void run(String command) {
        core.commands().performPrefixedCommandAsync(CommandSource.console(core), command).join();
    }

    private static void subscribe(TestClient c, DebugKind... kinds) throws Exception {
        c.write(PacketIds.PLAY_SERVERBOUND_DEBUG_SUBSCRIPTION_REQUEST, b -> {
            Types.writeVarInt(b, kinds.length);
            for (DebugKind k : kinds) Types.writeVarInt(b, k.ordinal());
        });
    }

    private static void await(BooleanSupplier done, String what) throws InterruptedException {
        for (int i = 0; i < 1500 && !done.getAsBoolean(); i++) Thread.sleep(20);
        assertTrue(done.getAsBoolean(), what);
    }

    /** 패킷을 읽어 가며 원하는 종류가 모두 올 때까지 기다린다. 열쇠는 "패킷 번호:구독 번호". */
    private static Set<String> collect(TestClient c, Set<String> want) throws Exception {
        Set<String> got = new HashSet<>();
        long until = System.nanoTime() + 10_000_000_000L;   // keep-alive 에 답하지 않으므로 15초 전에 끝낸다
        while (!got.containsAll(want) && System.nanoTime() < until) {
            ByteBuf f = c.read();
            int id = Types.readVarInt(f);
            if (id == PacketIds.PLAY_CLIENTBOUND_DEBUG_BLOCK_VALUE) {
                f.readLong();
                got.add("block:" + DebugKind.values()[Types.readVarInt(f)]);
            } else if (id == PacketIds.PLAY_CLIENTBOUND_DEBUG_ENTITY_VALUE) {
                Types.readVarInt(f);
                got.add("entity:" + DebugKind.values()[Types.readVarInt(f)]);
            } else if (id == PacketIds.PLAY_CLIENTBOUND_DEBUG_EVENT) {
                got.add("event:" + DebugKind.values()[Types.readVarInt(f)]);
            }
        }
        return got;
    }

    @Test
    void subscribedOpGetsValuesAndEvents_othersGetNothing() throws Exception {
        try (TestClient c = TestClient.join(port, "DebugOp"); TestClient n = TestClient.join(port, "DebugNo")) {
            await(() -> core.playerByName("DebugOp") != null && core.playerByName("DebugNo") != null, "접속");
            Player op = core.playerByName("DebugOp");
            core.lists().op(ServerCore.profileOf(op), 4);
            DebugKind[] kinds = {DebugKind.POIS, DebugKind.BEE_HIVES, DebugKind.NEIGHBOR_UPDATES, DebugKind.GAME_EVENTS,
                    DebugKind.GOAL_SELECTORS, DebugKind.GAME_EVENT_LISTENERS};
            subscribe(c, kinds);
            subscribe(n, kinds);
            await(() -> core.debugSubscribers().size() == 2, "요청 두 개");
            core.debugSubscribers().tick(50_000_000L, 1L);   // 시험 서버는 전역 박동을 손으로 돈다
            assertTrue(core.debugSubscribers().wants(DebugKind.POIS));

            int x = (int) Math.floor(op.x()), y = (int) Math.floor(op.y()), z = (int) Math.floor(op.z());
            run("setblock " + (x + 3) + " " + y + " " + z + " minecraft:lectern");
            run("setblock " + (x + 3) + " " + y + " " + (z + 2) + " minecraft:bee_nest");
            run("summon minecraft:zombie " + (x + 2) + " " + y + " " + (z + 2));

            Set<String> want = Set.of("block:POIS", "block:BEE_HIVES", "entity:GOAL_SELECTORS");
            Set<String> got = collect(c, want);
            assertTrue(got.containsAll(want), "받은 것: " + got);

            // 사건은 청크를 받은 사람에게만 가고 다시 보내지 않는다 — 위에서 값이 온 뒤(청크 수신 뒤)에 일으킨다.
            run("setblock " + (x + 3) + " " + y + " " + (z + 4) + " minecraft:sculk_sensor");
            run("setblock " + (x + 3) + " " + y + " " + (z + 5) + " minecraft:stone");
            want = Set.of("block:GAME_EVENT_LISTENERS", "event:NEIGHBOR_UPDATES", "event:GAME_EVENTS");
            got = collect(c, want);
            assertTrue(got.containsAll(want), "받은 것: " + got);

            n.socketTimeout(1500);
            assertThrows(java.net.SocketTimeoutException.class, () -> {
                while (true) {
                    int id = Types.readVarInt(n.read());
                    assertTrue(id != PacketIds.PLAY_CLIENTBOUND_DEBUG_BLOCK_VALUE && id != PacketIds.PLAY_CLIENTBOUND_DEBUG_ENTITY_VALUE
                            && id != PacketIds.PLAY_CLIENTBOUND_DEBUG_EVENT && id != PacketIds.PLAY_CLIENTBOUND_DEBUG_CHUNK_VALUE, "OP 가 아닌데 왔다: " + id);
                }
            });

            // 빈 집합을 보내면 아무것도 켜지지 않는다.
            subscribe(c);
            subscribe(n);
            await(() -> core.debugSubscribers().size() == 0, "구독 해제");
            core.debugSubscribers().tick(50_000_000L, 2L);
            assertEquals(0, core.debugSubscribers().enabled());
        }
    }
}
