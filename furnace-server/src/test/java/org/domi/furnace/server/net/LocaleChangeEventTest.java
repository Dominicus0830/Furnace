// 접속 중 언어 바꿈(client_information) PlayerLocaleChangeEvent(Paper): 새 값을 적용하기 전에, 언어가 실제로 바뀔 때만 불린다.
package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.domi.furnace.api.event.player.PlayerLocaleChangeEvent;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.entity.EntityIdAllocator;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocaleChangeEventTest {

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private NetworkServer server;
    private int port;
    private final FurnacePlugin plugin = new FurnacePlugin() {};

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        core.world().startTicking();
        org.domi.furnace.server.TestPluginContexts.init(plugin, core.plugins(), "loc", tmp);
        plugin.setEnabled(true);
        ServerLoginContext login = new ServerLoginContext(false, false, false, true, false, false, true, 20, "t",
                null, null, core.lists(), null, null).core(core);
        server = new NetworkServer(0, -1, login, sched, core.world(), new EntityIdAllocator());
        port = server.start();
    }

    @AfterEach
    void tearDown() throws Exception {
        core.plugins().eventsImpl().unregisterAll(plugin);
        if (server != null) server.stop();
        core.plugins().close();
        sched.close();
        TestServers.drainIoPools();
    }

    private static void info(TestClient c, String locale) throws Exception { info(c, locale, 1); }

    private static void info(TestClient c, String locale, int mainArm) throws Exception {
        c.write(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_CLIENT_INFORMATION, b -> {
            Types.writeString(b, locale);
            b.writeByte(8);
            Types.writeVarInt(b, 0);
            b.writeBoolean(true);
            b.writeByte(0x7F);
            Types.writeVarInt(b, mainArm);
            b.writeBoolean(false);
            b.writeBoolean(true);
            Types.writeVarInt(b, 0);   // 입자 설정
        });
    }

    @Test
    void firesBeforeApplyingAndOnlyWhenTheLanguageChanges() throws Exception {
        List<String> seen = new CopyOnWriteArrayList<>();
        core.plugins().eventsImpl().subscribe(plugin, PlayerLocaleChangeEvent.class,
                e -> seen.add(e.locale() + "<-" + e.player().locale()));
        try (TestClient c = TestClient.join(port, "Lang")) {
            Player p = null;
            for (int i = 0; i < 1500 && (p = core.playerByName("Lang")) == null; i++) Thread.sleep(20);
            assertNotNull(p);
            info(c, "ko_kr");
            for (int i = 0; i < 500 && !"ko_kr".equals(p.locale()); i++) Thread.sleep(20);
            assertEquals("ko_kr", p.locale());
            assertEquals(1, seen.stream().filter(s -> s.startsWith("ko_kr")).count(), seen.toString());
            assertTrue(seen.get(seen.size() - 1).startsWith("ko_kr<-"), "처리기가 보는 옛 값: " + seen);
            assertFalse(seen.get(seen.size() - 1).endsWith("ko_kr"), "새 값이 아직 적용되기 전: " + seen);
            int n = seen.size();
            info(c, "ko_kr");
            Thread.sleep(300);
            assertEquals(n, seen.size(), "같은 언어면 안 불린다");
        }
    }

    /** Paper updateOptions: 설정 이벤트는 올 때마다, 손 이벤트는 바뀐 때만, 둘 다 새 값을 적용하기 전에. */
    @Test
    void optionsFireEveryTimeAndMainHandOnlyWhenItChanges() throws Exception {
        List<String> seen = new CopyOnWriteArrayList<>();
        try (TestClient c = TestClient.join(port, "Hand")) {
            Player p = null;
            for (int i = 0; i < 1500 && (p = core.playerByName("Hand")) == null; i++) Thread.sleep(20);
            assertNotNull(p);
            Thread.sleep(300);   // 접속하며 보낸 설정이 지나가게
            final Player who = p;
            core.plugins().eventsImpl().subscribe(plugin, org.domi.furnace.api.event.player.PlayerClientOptionsChangeEvent.class,
                    e -> seen.add("options " + e.locale() + " " + e.rightHanded() + " " + e.viewDistance() + " " + e.chatVisibility() + " " + e.skinParts() + " " + e.allowsListing()));
            core.plugins().eventsImpl().subscribe(plugin, org.domi.furnace.api.event.player.PlayerChangedMainHandEvent.class,
                    e -> seen.add("hand " + e.rightHanded() + " was " + who.mainArm()));
            info(c, "ko_kr", 1);
            info(c, "ko_kr", 0);
            info(c, "ko_kr", 0);
            for (int i = 0; i < 500 && seen.size() < 4; i++) Thread.sleep(20);
            assertEquals(List.of("options ko_kr true 8 0 127 true", "options ko_kr false 8 0 127 true", "hand false was 1", "options ko_kr false 8 0 127 true"), seen);
            for (int i = 0; i < 100 && p.mainArm() != 0; i++) Thread.sleep(20);
            assertEquals(0, p.mainArm());
        }
    }
}
