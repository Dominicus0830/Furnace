package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.Map;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 저장 시작점(ServerSave·자동 저장)이 부르는 World.fireWorldSave 가 Bukkit WorldSaveEvent 로 닿는다(Paper ServerLevel.save 맨 앞). */
class WorldSaveEventTest {

    @TempDir
    Path tmp;

    @Test
    void fireWorldSaveReachesBukkitHandler() throws Exception {
        RecorderPlugin.reset();
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            server.join("Dana");
            server.tick(2);
            RecorderPlugin.SEEN.clear();
            server.internals().world().fireWorldSave();
            long n = RecorderPlugin.SEEN.stream().filter(e -> e instanceof org.bukkit.event.world.WorldSaveEvent).count();
            assertEquals(1, n, RecorderPlugin.SEEN.toString());
            assertEquals(1, RecorderPlugin.SEEN.stream().filter(e -> e instanceof org.bukkit.event.world.WorldSaveEvent w && w.getWorld().getName().equals("world")).count());
        }
    }
}
