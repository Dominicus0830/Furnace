package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.Map;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** World#setSpawnLocation 이 스폰을 바꾸면 Bukkit SpawnChangeEvent(이전 위치 포함)가 한 번, 같은 자리면 부르지 않는다(Paper ServerLevel.setDefaultSpawnPos). */
class SpawnChangeEventTest {

    @TempDir
    Path tmp;

    @Test
    void changingWorldSpawnFiresEveryTimeWithPreviousLocation() throws Exception {
        RecorderPlugin.reset();
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.20'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            server.join("Dana");
            server.tick(2);
            var before = server.overworld().spawnLocation();
            RecorderPlugin.SEEN.clear();
            assertTrue(server.overworld().setSpawnLocation(123, 70, -45, 0f));
            assertTrue(server.overworld().setSpawnLocation(123, 70, -45, 0f));   // 1.20.1 은 같은 자리여도 다시 부른다
            var seen = RecorderPlugin.SEEN.stream().filter(e -> e instanceof org.bukkit.event.world.SpawnChangeEvent)
                    .map(e -> (org.bukkit.event.world.SpawnChangeEvent) e).toList();
            assertEquals(2, seen.size(), RecorderPlugin.SEEN.toString());
            assertEquals(before.x(), seen.get(0).getPreviousLocation().getX(), 1e-9);
            assertEquals(before.z(), seen.get(0).getPreviousLocation().getZ(), 1e-9);
            assertEquals("world", seen.get(0).getWorld().getName());
        }
    }
}
