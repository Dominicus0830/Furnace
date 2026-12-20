package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.nio.file.Path;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 접속 처리기 keep-alive·지연 칸: 서버 연결이 판정에 쓰는 값 그대로 읽고, 쓰면 서버 판정·탭 목록 지연에 든다. */
class ListenerKeepAliveTest {

    @TempDir
    Path tmp;

    private FurnaceTestServer start() throws Exception {
        Path jar = org.domi.furnace.compat.paper.fixtures.JarCompiler.jar(tmp.resolve("ka.jar"), "name: Ka\nversion: '1'\nmain: ka.P\napi-version: '1.21'\n",
                java.util.Map.of("ka.P", "package ka; public final class P extends org.bukkit.plugin.java.JavaPlugin {}"), java.util.Set.of());
        return FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
    }

    private static long millis() { return System.nanoTime() / 1_000_000L; }

    @Test
    void writingKeepAliveTimeMakesTheServerSendAndTheClientAnswerClearsPending() throws Exception {
        try (FurnaceTestServer server = start()) {
            server.join("Ka");
            server.tick(2);
            ServerCommonPacketListenerImpl l = ((CraftPlayer) Bukkit.getPlayer("Ka")).getHandle().connection;
            long before = NmsServerFields.keepAliveChallenge(l);
            // 15초 전에 보냈다고 쓰면(Paper 플러그인이 keepAliveTime 을 당기는 것) 서버가 바로 새 것을 보낸다
            NmsServerFields.keepAliveTime(l, millis() - 15_000L);
            long until = System.nanoTime() + 5_000_000_000L;
            while (NmsServerFields.keepAliveChallenge(l) == before && System.nanoTime() < until) { server.tick(); Thread.sleep(10); }
            long challenge = NmsServerFields.keepAliveChallenge(l);
            assertNotEquals(before, challenge, "새 keep-alive 를 보냈다");
            assertEquals(NmsServerFields.keepAliveTime(l), challenge, "도전값 = 보낸 시각(Paper 와 같은 단위)");
            // 시험 클라이언트가 되돌려 주면 기다림이 풀린다
            while (NmsServerFields.keepAlivePending(l) && System.nanoTime() < until) { server.tick(); Thread.sleep(10); }
            assertFalse(NmsServerFields.keepAlivePending(l));
        }
    }

    @Test
    void latencyIsThePlayersPingAndWritingItChangesThePing() throws Exception {
        try (FurnaceTestServer server = start()) {
            server.join("Lat");
            server.tick(2);
            var player = Bukkit.getPlayer("Lat");
            ServerCommonPacketListenerImpl l = ((CraftPlayer) player).getHandle().connection;
            assertEquals(player.getPing(), NmsServerFields.listenerLatency(l));
            NmsServerFields.listenerLatency(l, 123);
            assertEquals(123, player.getPing());
            assertEquals(123, l.latency());
        }
    }
}
