package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
import io.papermc.paper.event.packet.PlayerChunkUnloadEvent;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Paper 처럼 청크를 새로 받을 때마다 PlayerChunkLoadEvent, 시야에서 벗어나거나 나갈 때 받았던 청크마다 PlayerChunkUnloadEvent 가 온다. */
class PlayerChunkEventsTest {

    @TempDir
    Path tmp;

    private static Map<String, Integer> count(Class<? extends org.bukkit.event.world.ChunkEvent> type) {
        Map<String, Integer> out = new HashMap<>();
        for (var e : List.copyOf(RecorderPlugin.SEEN)) {
            if (type.isInstance(e)) out.merge(((org.bukkit.event.world.ChunkEvent) e).getChunk().getX() + "," + ((org.bukkit.event.world.ChunkEvent) e).getChunk().getZ(), 1, Integer::sum);
        }
        return out;
    }

    /** 받은 청크 수가 0.5초 동안 안 늘 때까지(최대 120초). */
    private static void settle(FurnaceTestServer server) throws Exception {
        int last = -1;
        long since = System.nanoTime(), deadline = since + 120_000_000_000L;
        while (System.nanoTime() < deadline) {
            server.tick(1);
            Thread.sleep(2);
            int now = 0;   // 틱 이벤트도 적히므로 청크 이벤트만 센다
            for (var e : List.copyOf(RecorderPlugin.SEEN)) if (e instanceof PlayerChunkLoadEvent || e instanceof PlayerChunkUnloadEvent) now++;
            if (now != last) { last = now; since = System.nanoTime(); }
            else if (System.nanoTime() - since > 500_000_000L) return;
        }
        fail("청크 전송이 끝나지 않는다");
    }

    @Test
    void eachReceivedChunkIsToldOnceAndForgottenOnce() throws Exception {
        RecorderPlugin.reset();
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            var tp = server.join("Dana");
            settle(server);
            Map<String, Integer> loads = count(PlayerChunkLoadEvent.class);
            assertTrue(loads.size() > 20, "시야의 청크마다 온다: " + loads.size());
            for (var e : loads.entrySet()) assertEquals(1, e.getValue(), "한 번씩: " + e);
            var at = tp.player().location();
            assertTrue(loads.containsKey(((int) Math.floor(at.x()) >> 4) + "," + ((int) Math.floor(at.z()) >> 4)), "선 청크도 받는다");
            assertTrue(count(PlayerChunkUnloadEvent.class).isEmpty(), "아직 잊은 청크가 없다");
            for (var e : List.copyOf(RecorderPlugin.SEEN)) {
                if (e instanceof PlayerChunkLoadEvent l) {
                    assertEquals("Dana", l.getPlayer().getName());
                    assertEquals("world", l.getWorld().getName());
                }
            }

            RecorderPlugin.SEEN.clear();
            server.await(tp.player().teleport(new org.domi.furnace.api.world.Location(at.world(), at.x() + 1600, at.y(), at.z())));
            settle(server);
            assertEquals(loads, count(PlayerChunkUnloadEvent.class), "멀리 가면 받았던 청크를 모두 한 번씩 잊는다");
            Map<String, Integer> next = count(PlayerChunkLoadEvent.class);
            Set<String> both = new HashSet<>(next.keySet());
            both.retainAll(loads.keySet());
            assertTrue(next.size() > 20 && both.isEmpty(), "새 자리의 청크를 받는다");

            RecorderPlugin.SEEN.clear();
            tp.close();
            settle(server);
            assertEquals(next, count(PlayerChunkUnloadEvent.class), "나가면 받았던 청크마다 한 번(Paper RegionizedPlayerChunkLoader.remove)");
        }
    }
}
