package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/**
 * T-141 E4c: 플레이어별·월드별 거리(Paper 1.20.1 RegionizedPlayerChunkLoader·CraftPlayer·CraftWorld). 서버 시야 8, 시뮬레이션 6.
 * Paper 공식: tick = pTick|wTick, load = max(tick+1, pLoad|vd+1), send ≤ load−1, getViewDistance = load−1.
 */
class BukkitViewDistanceTest {

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() { RecorderPlugin.reset(); }

    private FurnaceTestServer start() throws Exception {
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.20'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        return FurnaceTestServer.builder().failFast(false).viewDistance(8).serverProperty("simulation-distance", "6").multiWorld(true).pluginJar(jar).start();
    }

    private static org.domi.furnace.server.entity.Player handle(Player p) {
        return ((org.domi.furnace.server.plugin.PlayerHandle) ((org.bukkit.craftbukkit.entity.CraftPlayer) p).furnaceHandle()).handle();
    }

    /** region 이 그 플레이어를 처음 맡기까지 몇 틱 걸릴 수 있다(접속 직후 청크 준비) — 추적 거리가 그 값이 될 때까지 틱을 돌린다. */
    private static void awaitTracked(FurnaceTestServer server, org.domi.furnace.server.entity.Player h, int want) {
        for (int i = 0; i < 200 && h.trackedViewDistance() != want; i++) server.tick(1);
    }

    private static void move(FurnaceTestServer server, Player p, World to) throws Exception {
        String dimension = ((org.bukkit.craftbukkit.CraftWorld) to).furnaceHandle().dimension();
        var moved = ((org.bukkit.craftbukkit.entity.CraftPlayer) p).furnaceHandle().teleport(new org.domi.furnace.api.world.Location(dimension, 0.5, -60, 0.5, 0f, 0f));
        long deadline = System.nanoTime() + 60_000_000_000L;   // 새 월드의 청크는 벽시계로 만들어진다 — 느린 기계에서 틱 수로 세면 모자란다
        while (!moved.isDone() && System.nanoTime() < deadline) { server.tick(1); Thread.sleep(5); }
        assertTrue(moved.getNow(false), "world change");
        assertEquals(dimension, handle(p).dimension());
    }

    @Test
    void lowerDistancesFollowPaperFormula() throws Exception {
        try (FurnaceTestServer server = start()) {
            var tp = server.join("Dana");
            server.tick(2);
            Player p = Bukkit.getPlayer("Dana");
            var h = handle(p);
            assertEquals(8, p.getSendViewDistance());
            assertEquals(8, p.getViewDistance(), "Paper 1.20.1: 불러오는 거리(9) − 1");
            assertEquals(6, p.getSimulationDistance());

            p.setViewDistance(4);   // load 5, tick 6 → load max(7,5)=7 → 보내기 ≤ 6
            assertEquals(6, p.getViewDistance());
            assertEquals(6, p.getSendViewDistance());
            awaitTracked(server, h, 6);
            assertEquals(6, h.trackedViewDistance(), "region 이 다음 틱에 추적 범위를 다시 잡는다");

            p.setSendViewDistance(3);
            assertEquals(3, p.getSendViewDistance());
            awaitTracked(server, h, 3);
            assertEquals(3, h.trackedViewDistance());

            server.api().setViewDistance(7);   // 서버 값이 바뀌어도 플레이어 값은 남는다
            assertEquals(3, p.getSendViewDistance());
            p.setSendViewDistance(-1);
            assertEquals(6, p.getSendViewDistance());
            assertThrows(IllegalArgumentException.class, () -> p.setViewDistance(-2));
            assertThrows(IllegalArgumentException.class, () -> p.setViewDistance(33));
            p.setViewDistance(-1);   // Paper: 정하지 않음
            assertEquals(7, p.getSendViewDistance(), "모두 풀면 서버 값");
            awaitTracked(server, h, 7);
            assertEquals(7, h.trackedViewDistance());
            assertNull(h.ownDistances());
            tp.close();
        }
    }

    @Test
    void raisingAndSimulationAreForOnePlayer() throws Exception {
        try (FurnaceTestServer server = start()) {
            var tp = server.join("Dana");
            server.join("Evan");
            server.tick(2);
            Player p = Bukkit.getPlayer("Dana"), other = Bukkit.getPlayer("Evan");
            p.setViewDistance(20);
            assertEquals(20, p.getSendViewDistance());
            assertEquals(20, p.getViewDistance());
            assertEquals(20, ((Number) tp.awaitPacket(PacketTypes.Clientbound.SET_CHUNK_CACHE_RADIUS, x -> true).get("radius")).intValue());
            awaitTracked(server, handle(p), 20);
            assertEquals(20, handle(p).trackedViewDistance());
            assertEquals(8, other.getViewDistance(), "다른 플레이어는 그대로");
            assertEquals(8, other.getSendViewDistance());
            assertEquals(8, p.getWorld().getViewDistance());

            p.setViewDistance(-1);
            p.setSimulationDistance(2);   // tick 2 → load max(3, 9) = 9 → 보내기 그대로
            assertEquals(8, p.getSendViewDistance());
            assertEquals(2, p.getSimulationDistance());
            assertEquals(2, ((Number) tp.awaitPacket(PacketTypes.Clientbound.SET_SIMULATION_DISTANCE, x -> true).get("simulation_distance")).intValue());
            assertEquals(6, other.getSimulationDistance());
            assertThrows(IllegalArgumentException.class, () -> p.setSimulationDistance(-1), "Paper 1.20.1 은 2~32 만 받는다");
            assertEquals(32, p.getClientViewDistance(), "client_information 을 아직 안 보낸 시험 접속자 — 32(Furnace 기본)");
        }
    }

    @Test
    void worldDistancesAreForOneWorld() throws Exception {
        try (FurnaceTestServer server = start()) {
            World w = Bukkit.getWorlds().get(0), side = Bukkit.createWorld(new org.bukkit.WorldCreator("side"));
            assertEquals(8, w.getViewDistance());
            assertEquals(6, w.getSimulationDistance());
            assertEquals(8, w.getSendViewDistance());
            assertEquals("View distance 1 is out of range of [2, 32]", assertThrows(IllegalArgumentException.class, () -> w.setViewDistance(1)).getMessage());
            assertEquals("Simulation distance 33 is out of range of [2, 32]",
                    assertThrows(IllegalArgumentException.class, () -> w.setSimulationDistance(33)).getMessage());
            server.join("Dana");
            server.tick(2);
            Player p = Bukkit.getPlayer("Dana");
            side.setViewDistance(5);
            side.setSimulationDistance(4);
            assertEquals(5, side.getViewDistance());
            assertEquals(4, side.getSimulationDistance());
            assertEquals(8, w.getViewDistance());
            assertEquals(6, w.getSimulationDistance());
            assertEquals(8, Bukkit.getViewDistance(), "서버 기본값은 그대로");
            assertEquals(6, Bukkit.getSimulationDistance());
            assertEquals(8, p.getSendViewDistance());

            server.awaitPlayersTicking();
            move(server, p, side);
            assertEquals(5, p.getSendViewDistance(), "옮긴 월드의 값");
            assertEquals(4, p.getSimulationDistance());
            p.setViewDistance(9);
            assertEquals(9, p.getSendViewDistance());
            awaitTracked(server, handle(p), 9);
            move(server, p, w);
            assertEquals(9, p.getSendViewDistance(), "플레이어 값은 월드를 옮겨도 남는다");
            assertEquals(6, p.getSimulationDistance());
            p.setViewDistance(-1);
            w.setSendViewDistance(3);
            assertEquals(3, w.getSendViewDistance());
            assertEquals(3, p.getSendViewDistance());
            assertEquals(8, p.getViewDistance(), "불러오는 거리는 그대로");
            w.setSendViewDistance(-1);
            assertEquals(8, p.getSendViewDistance());

            server.api().setViewDistance(7);
            assertEquals(7, side.getViewDistance(), "서버 전체 설정은 모든 월드를 덮는다(Paper PlayerList)");
            assertEquals(7, p.getSendViewDistance());
        }
    }
}
