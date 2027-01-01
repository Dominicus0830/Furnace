// 한도를 넘은 입력이 접속에서 거절되는지: 틀린 열거값, 너무 큰 책, 초당 바이트, 자동완성·조합법 요청 수. 한도 안의 입력은 그대로 받는다.
package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.entity.EntityIdAllocator;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@Timeout(60)
class InputLimitPacketTest {

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private NetworkServer server;
    private int port;

    private void start(String... keys) throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        core.world().startTicking();
        Properties p = new Properties();
        for (int i = 0; i < keys.length; i += 2) p.setProperty(keys[i], keys[i + 1]);
        ServerLoginContext login = new ServerLoginContext(false, false, false, true, false, false, true, 20, "t",
                null, null, core.lists(), null, null).core(core).limits(ConnectionLimits.fromProperties(p, m -> { }));
        server = new NetworkServer(0, -1, login, sched, core.world(), new EntityIdAllocator());
        port = server.start();
    }

    @AfterEach
    void tearDown() throws Exception {
        if (server != null) server.stop();
        if (core != null) core.plugins().close();
        if (sched != null) sched.close();
        TestServers.drainIoPools();
    }

    private interface Send { void to(TestClient c) throws Exception; }

    /** 보낸 뒤 끊기는가. 안 끊기는 쪽은 1초를 지켜본다. */
    private void check(boolean kicked, Send send) throws Exception {
        try (TestClient c = TestClient.join(port, "Alex")) {
            Player p = null;
            for (int i = 0; i < 1000 && (p == null || p.ownerRegion == null); i++) {
                p = core.playerByUuid(c.uuid);
                Thread.sleep(10);
            }
            assertTrue(p != null && p.ownerRegion != null, "월드에 들어오지 않는다");
            try {
                send.to(c);
            } catch (java.io.IOException closedWhileSending) {
                // 보내는 사이에 끊겼다
            }
            for (int i = 0; i < (kicked ? 1000 : 100) && !p.isDisconnected(); i++) Thread.sleep(10);
            assertEquals(kicked, p.isDisconnected());
        }
    }

    private static Send interact(int action, int hand) {
        return c -> c.write(PacketIds.PLAY_SERVERBOUND_INTERACT, b -> {
            Types.writeVarInt(b, 1_000_000);
            Types.writeVarInt(b, action);
            if (action != 1) Types.writeVarInt(b, hand);
            b.writeBoolean(false);
        });
    }

    private static Send book(List<String> pages) {
        return c -> c.write(PacketIds.PLAY_SERVERBOUND_EDIT_BOOK, b -> {
            Types.writeVarInt(b, 0);
            Types.writeVarInt(b, pages.size());
            for (String s : pages) Types.writeString(b, s);
            b.writeBoolean(false);
        });
    }

    private static Send suggest(int times, String text) {
        return c -> {
            for (int i = 0; i < times; i++) {
                c.write(PacketIds.PLAY_SERVERBOUND_COMMAND_SUGGESTION, b -> {
                    Types.writeVarInt(b, 1);
                    Types.writeString(b, text);
                });
            }
        };
    }

    @Test
    void interactRefusesUnknownActionAndHand() throws Exception {
        start();
        check(false, interact(0, 1));
        check(true, interact(3, 0));
        check(true, interact(0, 2));
    }

    @Test
    void oversizedBooksAreRefused() throws Exception {
        start();
        check(false, book(List.of("hello")));
        check(true, book(List.of("a".repeat(1025))));
    }

    @Test
    void booksCannotBeEditedTwiceWithinASecond() throws Exception {
        start();
        check(true, c -> {
            book(List.of("a")).to(c);
            book(List.of("b")).to(c);
        });
    }

    @Test
    void bytesPerSecondAreLimitedPerConnection() throws Exception {
        start("connection.bytes-per-second", "1000", "connection.bytes-burst", "8388608");
        Send payload = c -> c.write(PacketIds.PLAY_SERVERBOUND_CUSTOM_PAYLOAD, b -> {
            Types.writeString(b, "test:big");
            b.writeBytes(new byte[30_000]);
        });
        check(false, payload);
        check(true, c -> { for (int i = 0; i < 320; i++) payload.to(c); });
    }

    @Test
    void suggestionAndRecipeRequestsAreLimited() throws Exception {
        start("limits.tab-spam", "5", "limits.recipe-spam", "2");
        check(false, suggest(3, "/tell "));
        check(true, suggest(60, "/tell "));
        check(true, suggest(1, "/" + "a".repeat(100)));
        check(true, c -> {
            for (int i = 0; i < 40; i++) {
                c.write(PacketIds.PLAY_SERVERBOUND_PLACE_RECIPE, b -> {
                    b.writeByte(0);
                    Types.writeString(b, "minecraft:stick");
                    b.writeBoolean(false);
                });
            }
        });
    }
}
