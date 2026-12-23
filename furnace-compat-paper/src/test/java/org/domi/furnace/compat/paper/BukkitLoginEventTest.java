// Bukkit PlayerLoginEvent 가 Paper 처럼 로그인 단계에서 불리는지: 처음 값이 접속 검사 결과이고, 그때의 Player 가 접속한 뒤에도 같은 객체이며, 같은 UUID 로 접속해
// 있는 사람의 객체를 밀어내지 않는다.
package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BukkitLoginEventTest {

    @TempDir Path tmp;

    public static final class Watch implements Listener {
        final List<Player> players = new CopyOnWriteArrayList<>();
        final List<String> log = new CopyOnWriteArrayList<>();
        final List<Boolean> nms = new CopyOnWriteArrayList<>();

        @EventHandler public void login(PlayerLoginEvent e) {
            players.add(e.getPlayer());
            nms.add(((org.bukkit.craftbukkit.entity.CraftPlayer) e.getPlayer()).getHandle().connection == null);
            log.add("login:" + e.getResult() + ":" + (Bukkit.getPlayer(e.getPlayer().getUniqueId()) == null));
            if (e.getResult() == PlayerLoginEvent.Result.KICK_WHITELIST) e.allow();
        }

        @EventHandler public void join(PlayerJoinEvent e) {
            nms.add(((org.bukkit.craftbukkit.entity.CraftPlayer) e.getPlayer()).getHandle().connection == null);
            players.add(e.getPlayer());
            log.add("join");
        }

        @EventHandler public void quit(PlayerQuitEvent e) { players.add(e.getPlayer()); log.add("quit"); }
    }

    private FurnaceTestServer start() throws Exception {
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        return FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
    }

    @Test
    void theLoginPlayerIsTheOneThatJoinsAndTheOldSessionKeepsItsOwn() throws Exception {
        try (FurnaceTestServer server = start()) {
            Watch w = new Watch();
            Bukkit.getPluginManager().registerEvents(w, Bukkit.getPluginManager().getPlugin("Recorder"));
            server.join("Dana");
            server.tick(2);
            assertSame(w.players.get(0), Bukkit.getPlayer("Dana"));
            server.join("Dana");
            server.tick(2);
            assertEquals(List.of("login:ALLOWED:true", "join", "quit", "login:ALLOWED:true", "join"), w.log);
            assertEquals(List.of(true, false, true, false), w.nms, "Paper: ServerPlayer#connection 은 월드에 들어갈 때 생긴다");
            assertSame(w.players.get(0), w.players.get(1));
            assertSame(w.players.get(0), w.players.get(2), "퇴장 이벤트는 옛 접속의 객체로");
            assertNotSame(w.players.get(0), w.players.get(3));
            assertSame(w.players.get(3), w.players.get(4));
            assertSame(w.players.get(3), Bukkit.getPlayer("Dana"));
        }
    }

    @Test
    void theFirstResultIsTheServersOwnCheckAndCanBeLifted() throws Exception {
        try (FurnaceTestServer server = start()) {
            Watch w = new Watch();
            Bukkit.getPluginManager().registerEvents(w, Bukkit.getPluginManager().getPlugin("Recorder"));
            Bukkit.setWhitelist(true);
            server.join("Dana");
            server.tick(2);
            assertEquals(List.of("login:KICK_WHITELIST:true", "join"), w.log);
        }
    }

    @Test
    void aPlayerFirstSeenAtLoginIsReleasedAfterQuit() throws Exception {
        try (FurnaceTestServer server = start()) {
            Watch w = new Watch();
            Bukkit.getPluginManager().registerEvents(w, Bukkit.getPluginManager().getPlugin("Recorder"));
            var dana = server.join("Dana");
            server.tick(2);
            var handle = dana.player();
            dana.close();
            server.tick(5);
            assertEquals(0, Compat.playerCacheSize(), "로그인 단계에서 만든 객체도 나가면 표가 놓는다");
            assertSame(w.players.get(0), Compat.player(handle), "들고 있는 동안은 같은 객체다");
        }
    }
}
