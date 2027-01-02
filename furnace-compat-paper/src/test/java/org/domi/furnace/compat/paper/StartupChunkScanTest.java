package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.Map;
import java.util.TreeSet;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.domi.furnace.compat.paper.fixtures.ChunkScanProbe;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 스폰 청크는 플러그인을 켜기 전에 다 올라온다(Paper): 켜질 때 훑고 그 뒤로 이벤트를 듣는 플러그인이 놓치거나 두 번 보는 청크가 없다. */
class StartupChunkScanTest {

    @TempDir
    Path tmp;

    @Test
    void scanThenListenSeesEveryChunkOnce() throws Exception {
        ChunkScanProbe.SCANNED.clear();
        ChunkScanProbe.HEARD.clear();
        Path jar = Jars.bukkit(tmp.resolve("scan.jar"), """
                name: ChunkScan
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.ChunkScanProbe
                api-version: '1.20'
                """, Map.of("config.yml", "a: 1\n"), ChunkScanProbe.class);
        try (FurnaceTestServer server = FurnaceTestServer.builder().pluginJar(jar).start()) {
            assertEquals(7 * 7, ChunkScanProbe.SCANNED.size(), "켜질 때 미리 올린 청크(시험 서버 반경 1 + 이웃 2겹)가 다 보인다");
            server.await(server.overworld().loadChunkAsync(500, 500, true));   // 켜진 뒤 올라오는 청크는 이벤트로 온다
            server.tick(5);
            var missed = new TreeSet<String>();
            for (Chunk c : Bukkit.getWorlds().get(0).getLoadedChunks()) missed.add(ChunkScanProbe.key(c));
            assertTrue(missed.contains("500,500"));
            missed.removeAll(ChunkScanProbe.SCANNED);
            missed.removeAll(ChunkScanProbe.HEARD);
            assertEquals(new TreeSet<String>(), missed, "훑지도 듣지도 못한 청크");
            var twice = new TreeSet<>(ChunkScanProbe.HEARD);
            twice.retainAll(ChunkScanProbe.SCANNED);
            assertEquals(new TreeSet<String>(), twice, "훑고 또 들은 청크");
        }
    }
}
