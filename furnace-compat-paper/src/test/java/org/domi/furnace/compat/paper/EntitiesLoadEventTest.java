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

    /** 스폰 청크·시야와 겹치지 않는 자리. */
    private static final int FAR = 2000;

    @TempDir
    Path tmp;

    @Test
    void loadingAChunkFiresEntitiesLoadEventOnce() throws Exception {
        RecorderPlugin.reset();
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.20'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            // 스폰 둘레 청크는 플러그인이 처리기를 하나씩 등록하는 동안에도 다른 스레드에서 불러와져, 로드 처리기는 걸렸고 엔티티 처리기는 아직인 사이에 온
            // 청크는 엔티티 이벤트를 영영 못 본다. 그래서 등록이 끝난 뒤 스폰에서 먼 청크를 불러 그 청크들만 본다.
            // (server.loadChunk 는 시험용 동기 경로라 이벤트를 부르지 않는다 — 플러그인이 쓰는 비동기 로드로 부른다.)
            var world = org.bukkit.Bukkit.getWorlds().get(0);
            var pending = new java.util.ArrayList<java.util.concurrent.CompletableFuture<?>>();
            for (int x = FAR; x < FAR + 3; x++) for (int z = FAR; z < FAR + 3; z++) pending.add(world.getChunkAtAsync(x, z));
            // 틱 수가 아니라 실제 시간으로 기다린다(느린 러너에서는 틱이 청크 읽기보다 훨씬 빨리 지나간다). 이벤트는 로드가 끝나기 전에 같은 스레드에서 불린다
            long deadline = System.nanoTime() + 240_000_000_000L;
            while (System.nanoTime() < deadline && !pending.stream().allMatch(java.util.concurrent.CompletableFuture::isDone)) {
                server.tick(1);
                Thread.sleep(2);
            }
            for (var f : pending) assertTrue(f.isDone(), "청크가 불러와졌어야 한다");
            var snap = RecorderPlugin.SEEN.stream().filter(e -> e instanceof org.bukkit.event.world.ChunkEvent c && c.getChunk().getX() >= FAR).toList();
            var loads = new java.util.TreeMap<String, Integer>();
            var entities = new java.util.TreeMap<String, Integer>();
            for (var e : snap) {
                if (e instanceof org.bukkit.event.world.ChunkLoadEvent c) loads.merge(c.getChunk().getX() + "," + c.getChunk().getZ(), 1, Integer::sum);
                if (e instanceof org.bukkit.event.world.EntitiesLoadEvent c) entities.merge(c.getChunk().getX() + "," + c.getChunk().getZ(), 1, Integer::sum);
            }
            assertEquals(9, loads.size(), "불러온 청크마다 ChunkLoadEvent: " + loads);
            for (int n : loads.values()) assertEquals(1, n, "청크마다 한 번: " + loads);
            assertEquals(loads, entities, "청크마다 EntitiesLoadEvent 가 한 번 온다(비어 있어도)");
            var populated = new java.util.TreeMap<String, Integer>();
            var created = new java.util.TreeSet<String>();
            for (var e : snap) {
                if (e instanceof org.bukkit.event.world.ChunkPopulateEvent c) populated.merge(c.getChunk().getX() + "," + c.getChunk().getZ(), 1, Integer::sum);
                if (e instanceof org.bukkit.event.world.ChunkLoadEvent c && c.isNewChunk()) created.add(c.getChunk().getX() + "," + c.getChunk().getZ());
            }
            assertEquals(created, populated.keySet(), "새 청크마다 ChunkPopulateEvent");
            for (int n : populated.values()) assertEquals(1, n);
        }
    }
}
