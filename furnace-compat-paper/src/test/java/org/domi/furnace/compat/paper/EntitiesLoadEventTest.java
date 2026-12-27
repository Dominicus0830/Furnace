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
            // 스폰 청크(23x23)는 플러그인이 켜지는 동안에도 비동기로 올라온다 — 다 올라왔는지는 기계 빠르기에 달렸고, 처리기를 하나씩 다는 사이에 올라온
            // 청크는 이벤트를 하나만 남긴다. 그래서 다 켜진 뒤 스폰에서 먼 청크를 운영과 같은 비동기 경로로 올려 그 청크들만 본다
            // (server.loadChunk 의 동기 경로는 이벤트를 내지 않는다).
            var far = new java.util.TreeSet<String>();
            for (int dx = 0; dx < 5; dx++) {
                for (int dz = 0; dz < 5; dz++) {
                    far.add((FAR + dx) + "," + (FAR + dz));
                    server.await(server.overworld().loadChunkAsync(FAR + dx, FAR + dz, true));
                }
            }
            // 엔티티 이벤트는 청크가 올라온 뒤에 올 수 있다. 다 온 뒤에도 조금 더 돌려 두 번 오지 않는지 본다
            long deadline = System.nanoTime() + 60_000_000_000L;
            while (System.nanoTime() < deadline && !count(org.bukkit.event.world.EntitiesLoadEvent.class).keySet().containsAll(far)) {
                server.tick(1);
                Thread.sleep(2);
            }
            server.tick(20);
            var once = new java.util.TreeMap<String, Integer>();
            for (String c : far) once.put(c, 1);
            assertEquals(once, count(org.bukkit.event.world.ChunkLoadEvent.class), "청크마다 ChunkLoadEvent 한 번");
            assertEquals(once, count(org.bukkit.event.world.EntitiesLoadEvent.class), "청크마다 EntitiesLoadEvent 한 번(비어 있어도)");
            for (var e : RecorderPlugin.SEEN) {
                if (e instanceof org.bukkit.event.world.ChunkLoadEvent c && c.getChunk().getX() >= FAR) assertTrue(c.isNewChunk(), "새로 만든 청크");
            }
            assertEquals(once, count(org.bukkit.event.world.ChunkPopulateEvent.class), "새 청크마다 ChunkPopulateEvent 한 번");
        }
    }

    /** 먼 청크(FAR 쪽)가 그 이벤트를 받은 횟수. */
    private static java.util.TreeMap<String, Integer> count(Class<? extends org.bukkit.event.world.ChunkEvent> type) {
        var out = new java.util.TreeMap<String, Integer>();
        for (var e : RecorderPlugin.SEEN) {
            if (type.isInstance(e) && type.cast(e).getChunk().getX() >= FAR) {
                out.merge(type.cast(e).getChunk().getX() + "," + type.cast(e).getChunk().getZ(), 1, Integer::sum);
            }
        }
        return out;
    }
}
