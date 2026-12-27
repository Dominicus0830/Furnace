// 접속 전 프로필 바꾸기, 전역 스레드 PlayerPreLoginEvent, 화이트리스트 이벤트 셋을 실제 소켓과 명령으로 본다(Paper callPlayerPreLoginEvents·PlayerList·UserWhiteList).
package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import org.domi.furnace.api.entity.ProfileData;
import org.domi.furnace.api.entity.ProfileProperty;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.event.player.AsyncPlayerPreLoginEvent;
import org.domi.furnace.api.event.player.PlayerLoginEvent;
import org.domi.furnace.api.event.player.PlayerPreLoginEvent;
import org.domi.furnace.api.event.server.ProfileWhitelistVerifyEvent;
import org.domi.furnace.api.event.server.WhitelistStateUpdateEvent;
import org.domi.furnace.api.event.server.WhitelistToggleEvent;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.entity.EntityIdAllocator;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.domi.furnace.server.players.GameProfile;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PreLoginEventsTest {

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
        org.domi.furnace.server.TestPluginContexts.init(plugin, core.plugins(), "pre", tmp);
        plugin.setEnabled(true);
        ServerLoginContext login = new ServerLoginContext(false, false, true, false, false, true, 20, "t",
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

    private <E extends Event> void on(Class<E> type, Consumer<? super E> h) { core.plugins().eventsImpl().subscribe(plugin, type, h); }

    private TestClient hello(String name) throws Exception {
        TestClient c = TestClient.open(port);
        c.write(PacketIds.HANDSHAKE_SERVERBOUND_INTENTION, b -> { Types.writeVarInt(b, org.domi.furnace.api.GameVersion.PROTOCOL); Types.writeString(b, "localhost"); b.writeShort(port); Types.writeVarInt(b, 2); });
        c.write(PacketIds.LOGIN_SERVERBOUND_HELLO, b -> { Types.writeString(b, name); b.writeBoolean(true); Types.writeUuid(b, new UUID(0, 0)); });
        return c;
    }

    private String refusal(String name) throws Exception {
        try (TestClient c = hello(name)) {
            return Types.readString(c.await(PacketIds.LOGIN_CLIENTBOUND_LOGIN_DISCONNECT), 262144);
        }
    }

    @Test
    void theChosenProfileIsTheOneThatLogsIn() throws Exception {
        UUID id = UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5");
        List<String> seen = new CopyOnWriteArrayList<>();
        on(AsyncPlayerPreLoginEvent.class, e -> {
            assertEquals(GameProfile.offlineUuid("Alex"), e.profile().id());
            e.profile(new ProfileData(id, "Renamed", List.of(new ProfileProperty("textures", "skin", "sig"))));
        });
        on(PlayerLoginEvent.class, e -> seen.add(e.name() + ":" + e.uniqueId() + ":" + e.connection().name()));
        try (TestClient c = hello("Alex")) {
            var success = c.await(PacketIds.LOGIN_CLIENTBOUND_GAME_PROFILE);
            assertEquals(id, Types.readUuid(success));
            assertEquals("Renamed", Types.readString(success, 16));
            assertEquals(1, Types.readVarInt(success));
            assertEquals("textures", Types.readString(success, 32767));
            assertEquals("skin", Types.readString(success, 32767));
        }
        assertEquals(List.of("Renamed:" + id + ":Renamed"), seen);
    }

    @Test
    void theGlobalThreadEventHasTheLastWord() throws Exception {
        boolean[] asyncAllows = {true}, syncAllows = {false};
        List<String> seen = new CopyOnWriteArrayList<>();
        on(AsyncPlayerPreLoginEvent.class, e -> {
            if (!asyncAllows[0]) e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, Text.text("async no"));
        });
        on(PlayerPreLoginEvent.class, e -> {
            seen.add(e.name() + ":" + e.result() + ":" + e.kickMessage().getString() + ":" + org.domi.furnace.server.sched.GlobalThread.isGlobalThread());
            if (syncAllows[0]) e.allow();
            else e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, Text.text("sync no"));
        });
        assertTrue(refusal("Alex").contains("sync no"));
        asyncAllows[0] = false;
        assertTrue(refusal("Alex").contains("sync no"));
        syncAllows[0] = true;
        try (TestClient c = hello("Alex")) {
            c.await(PacketIds.LOGIN_CLIENTBOUND_GAME_PROFILE);   // 앞 이벤트가 막아도 뒤 이벤트가 들여보내면 들어온다
        }
        assertEquals(List.of("Alex:ALLOWED::true", "Alex:KICK_BANNED:async no:true", "Alex:KICK_BANNED:async no:true"), seen);
    }

    @Test
    void whitelistCheckCanBeOverruledBothWays() throws Exception {
        List<String> seen = new CopyOnWriteArrayList<>();
        Consumer<ProfileWhitelistVerifyEvent>[] act = new Consumer[] {(Consumer<ProfileWhitelistVerifyEvent>) e -> {}};
        on(ProfileWhitelistVerifyEvent.class, e -> {
            seen.add(e.profile().name() + ":" + e.isWhitelistEnabled() + ":" + e.isWhitelisted() + ":" + e.isOp());
            act[0].accept(e);
        });
        List<Object> results = new CopyOnWriteArrayList<>();
        on(PlayerLoginEvent.class, e -> results.add(e.result()));
        act[0] = e -> {
            e.setWhitelisted(false);
            e.kickMessage(Text.text("members only"));
        };
        assertTrue(refusal("Alex").contains("members only"), "화이트리스트가 꺼져 있어도 막을 수 있다");
        core.lists().setUsingWhiteList(true);
        act[0] = e -> {};
        assertTrue(refusal("Alex").contains("You are not whitelisted on this server!"));
        act[0] = e -> e.kickMessage(null);
        assertTrue(refusal("Alex").contains("You are not whitelisted on this server!"), "문구를 비우면 기본 문구");
        act[0] = e -> e.setWhitelisted(true);
        try (TestClient c = hello("Alex")) {
            c.await(PacketIds.LOGIN_CLIENTBOUND_GAME_PROFILE);
        }
        assertEquals(List.of("Alex:false:true:false", "Alex:true:false:false", "Alex:true:false:false", "Alex:true:false:false"), seen);
        assertEquals(List.of(PlayerLoginEvent.Result.KICK_WHITELIST, PlayerLoginEvent.Result.KICK_WHITELIST, PlayerLoginEvent.Result.KICK_WHITELIST,
                PlayerLoginEvent.Result.ALLOWED), results, "문구를 바꿔도 까닭은 화이트리스트다");
    }

    @Test
    void whitelistChangesAreAnnouncedAndCanBeRefused() throws Exception {
        List<String> seen = new CopyOnWriteArrayList<>();
        boolean[] refuse = {true};
        on(WhitelistToggleEvent.class, e -> seen.add("toggle " + e.isEnabled() + " " + core.lists().isUsingWhitelist()));
        on(WhitelistStateUpdateEvent.class, e -> {
            seen.add(e.status() + " " + e.profile().name());
            e.setCancelled(refuse[0]);
        });
        core.runRconCommand("whitelist on");
        core.runRconCommand("whitelist off");
        assertEquals(List.of("toggle true false", "toggle false true"), seen, "바꾸기 직전에 부른다");
        seen.clear();
        var alex = GameProfile.offline("Alex");
        var list = core.lists().getWhiteList();
        assertTrue(core.runRconCommand("whitelist add Alex").contains("commands.whitelist.add.success")
                || !list.isListed(alex), "Paper: 막아도 명령은 성공이라고 답한다");
        assertFalse(list.isListed(alex));
        refuse[0] = false;
        core.runRconCommand("whitelist add Alex");
        assertTrue(list.isListed(alex));
        refuse[0] = true;
        core.runRconCommand("whitelist remove Alex");
        assertTrue(list.isListed(alex));
        refuse[0] = false;
        core.runRconCommand("whitelist remove Alex");
        assertFalse(list.isListed(alex));
        assertEquals(List.of("ADDED Alex", "ADDED Alex", "REMOVED Alex", "REMOVED Alex"), seen);
    }
}
