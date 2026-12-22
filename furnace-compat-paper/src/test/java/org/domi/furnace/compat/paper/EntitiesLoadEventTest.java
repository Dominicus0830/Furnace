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
            // 접속 위치(무작위)의 둘레가 이미 시작 때 불러와져 있으면 새로 불러올 청크가 없을 수 있다 — 멀리 있는 청크를 하나 직접 불러 늘 이벤트가 나게 한다
            server.loadChunk(2000, 2000);
            // 접속한 플레이어 둘레 청크가 비동기로 불러와진다 — 불러온 청크가 나오고 한동안 더 안 늘 때까지
            // 틱 수가 아니라 실제 시간으로 기다린다(느린 러너에서는 틱이 청크 읽기보다 훨씬 빨리 지나가 400틱이 금방 끝난다):
            // 불러온 청크 수가 0.5초 동안 안 늘고 로드를 본 청크마다 엔티티 이벤트가 올 때까지(둘은 다른 스레드에서 와 어느 쪽이 앞설 수 있다), 최대 240초(과부하 러너에서 청크가 60초 안에 안 뜬 적이 있다).
            int last = -1;
            long stableSince = System.nanoTime(), deadline = System.nanoTime() + 240_000_000_000L;
            while (System.nanoTime() < deadline) {
                server.tick(1);
                Thread.sleep(2);
                int now = (int) RecorderPlugin.SEEN.stream().filter(e -> e instanceof org.bukkit.event.world.ChunkLoadEvent).count();
                // 플러그인이 켜지기 직전에 불러온 스폰 둘레 청크는 로드 이벤트는 놓치고 엔티티·생성 이벤트만 온다 — 로드를 본 청크만 센다
                var loaded = new java.util.HashSet<String>();
                var withEntities = new java.util.HashSet<String>();
                for (var e : RecorderPlugin.SEEN) {
                    if (e instanceof org.bukkit.event.world.ChunkLoadEvent c) loaded.add(c.getChunk().getX() + "," + c.getChunk().getZ());
                    if (e instanceof org.bukkit.event.world.EntitiesLoadEvent c) withEntities.add(c.getChunk().getX() + "," + c.getChunk().getZ());
                }
                if (now != last || now == 0 || !withEntities.containsAll(loaded)) { stableSince = System.nanoTime(); last = now; }
                else if (System.nanoTime() - stableSince > 500_000_000L) break;
            }
            var snap = java.util.List.copyOf(RecorderPlugin.SEEN);   // 한 번에 찍은 사본(청크 로드는 계속 이어질 수 있다)
            var loads = new java.util.TreeMap<String, Integer>();
            var entities = new java.util.TreeMap<String, Integer>();
            for (var e : snap) {
                if (e instanceof org.bukkit.event.world.ChunkLoadEvent c) loads.merge(c.getChunk().getX() + "," + c.getChunk().getZ(), 1, Integer::sum);
                if (e instanceof org.bukkit.event.world.EntitiesLoadEvent c) entities.merge(c.getChunk().getX() + "," + c.getChunk().getZ(), 1, Integer::sum);
            }
            assertFalse(loads.isEmpty(), "청크가 불러와졌어야 한다");
            // 두 이벤트는 다른 스레드에서 와 사본을 찍는 순간 엔티티 이벤트가 먼저 보이는 청크가 있을 수 있다 — 불러온 청크마다 엔티티 이벤트가 온 것만 본다
            assertTrue(entities.keySet().containsAll(loads.keySet()), "청크마다 EntitiesLoadEvent 가 온다(비어 있어도): " + loads.keySet() + " / " + entities.keySet());
            var populated = new java.util.TreeMap<String, Integer>();
            var created = new java.util.TreeSet<String>();
            for (var e : snap) {
                if (e instanceof org.bukkit.event.world.ChunkPopulateEvent c) populated.merge(c.getChunk().getX() + "," + c.getChunk().getZ(), 1, Integer::sum);
                if (e instanceof org.bukkit.event.world.ChunkLoadEvent c && c.isNewChunk()) created.add(c.getChunk().getX() + "," + c.getChunk().getZ());
            }
            populated.keySet().retainAll(loads.keySet());   // 로드 이벤트를 놓친 청크(위)는 새 청크인지 알 수 없다
            assertEquals(created, populated.keySet(), "새 청크마다 ChunkPopulateEvent");
            for (int n : populated.values()) assertEquals(1, n);
            for (int n : entities.values()) assertEquals(1, n, "청크마다 한 번: " + entities);
        }
    }
}
