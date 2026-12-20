package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.Map;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 청크가 불러와지면 Paper 처럼(엔티티가 없어도) EntitiesLoadEvent 가 그 청크로 한 번 온다. */
class EntitiesLoadEventTest {

    @TempDir
    Path tmp;

    @Test
    void loadingAChunkFiresEntitiesLoadEventOnce() throws Exception {
        RecorderPlugin.reset();
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            server.join("Dana");
            // 접속한 플레이어 둘레 청크가 비동기로 불러와진다 — 불러온 청크가 나오고 한동안 더 안 늘 때까지
            int last = -1, still = 0;
            // SEEN 에는 접속 이벤트 같은 다른 것도 들어오므로 청크 불러옴 이벤트만 센다(안 그러면 청크가 오기 전에 멈춘 것으로 본다)
            for (int i = 0; i < 400 && still < 20; i++) {
                server.tick(1);
                if (RecorderPlugin.SEEN.isEmpty()) Thread.sleep(2);
                int now = (int) RecorderPlugin.SEEN.stream().filter(e -> e instanceof org.bukkit.event.world.ChunkLoadEvent).count();
                // 마지막 청크의 엔티티는 디스크를 기다려 늦게 올 수 있다 — 청크마다 엔티티 이벤트가 따라올 때까지는 안정으로 보지 않는다(느린 러너)
                long ents = RecorderPlugin.SEEN.stream().filter(e -> e instanceof org.bukkit.event.world.EntitiesLoadEvent).count();
                still = now == last && now > 0 && ents >= now ? still + 1 : 0;
                last = now;
            }
            var snap = java.util.List.copyOf(RecorderPlugin.SEEN);   // 한 번에 찍은 사본(청크 로드는 계속 이어질 수 있다)
            var loads = new java.util.TreeMap<String, Integer>();
            var entities = new java.util.TreeMap<String, Integer>();
            for (var e : snap) {
                if (e instanceof org.bukkit.event.world.ChunkLoadEvent c) loads.merge(c.getChunk().getX() + "," + c.getChunk().getZ(), 1, Integer::sum);
                if (e instanceof org.bukkit.event.world.EntitiesLoadEvent c) entities.merge(c.getChunk().getX() + "," + c.getChunk().getZ(), 1, Integer::sum);
            }
            assertFalse(loads.isEmpty(), "청크가 불러와졌어야 한다");
            assertEquals(loads.keySet(), entities.keySet(), "청크마다 EntitiesLoadEvent 가 온다(비어 있어도)");
            var populated = new java.util.TreeMap<String, Integer>();
            var created = new java.util.TreeSet<String>();
            for (var e : snap) {
                if (e instanceof org.bukkit.event.world.ChunkPopulateEvent c) populated.merge(c.getChunk().getX() + "," + c.getChunk().getZ(), 1, Integer::sum);
                if (e instanceof org.bukkit.event.world.ChunkLoadEvent c && c.isNewChunk()) created.add(c.getChunk().getX() + "," + c.getChunk().getZ());
            }
            assertEquals(created, populated.keySet(), "새 청크마다 ChunkPopulateEvent");
            for (int n : populated.values()) assertEquals(1, n);
            for (int n : entities.values()) assertEquals(1, n, "청크마다 한 번: " + entities);
        }
    }
}
